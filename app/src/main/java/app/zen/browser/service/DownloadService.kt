/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.zen.browser.ZenBrowserApp
import app.zen.browser.db.DownloadJobDao
import app.zen.browser.db.ZenDatabase
import app.zen.browser.model.DownloadJob
import app.zen.browser.model.DownloadJobState
import app.zen.browser.ui.downloads.DownloadsActivity
import app.zen.browser.ui.main.await
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.GeckoWebExecutor
import org.mozilla.geckoview.WebRequest

/** A download Gecko handed over, waiting for the user's OK or for the service. Owns [body] until it is saved or discarded. */
class DownloadOffer(
    val id: String,
    val fileName: String,
    val mimeType: String,
    val size: Long?,
    val body: InputStream,
    /** From a private tab: never offered or started while private tabs are locked. */
    val isPrivate: Boolean = false,
    /** From a tab of a locked group. */
    val isLocked: Boolean = false,
    /** Where the rest can be asked for; empty for a file made on the phone. */
    val url: String = "",
    /** [downloadValidator] of the answer. */
    val validator: String? = null,
) {
    fun discard() {
        try {
            body.close()
        } catch (_: IOException) {
        }
    }
}

/** A download that runs or can go on. */
data class Download(
    val job: DownloadJob,
    val running: Boolean,
    /** Asks for the rest with the private cookies. */
    val isPrivate: Boolean = false,
    /** From a private tab or a locked group: never stored, and its notification does not say what it is. */
    val secret: Boolean = false,
) {
    /** A blob:, data: or PDF download cannot be asked for again. */
    val canPause: Boolean get() = job.url.startsWith("https://", ignoreCase = true) || job.url.startsWith("http://", ignoreCase = true)
}

sealed interface DownloadResult {
    val fileName: String

    data class Saved(override val fileName: String, val uri: Uri, val mimeType: String) : DownloadResult
    data class Failed(override val fileName: String) : DownloadResult
}

/**
 * Every download that is not finished, and the way to act on it. Hands offers to [DownloadService] (same process: the
 * response stream can't go in an Intent) and reports results to the UI.
 */
object Downloads {
    private val handedOver = ConcurrentHashMap<String, DownloadOffer>()
    private val _results = MutableSharedFlow<DownloadResult>(extraBufferCapacity = 8)
    val results: SharedFlow<DownloadResult> = _results
    private val _active = MutableStateFlow<List<Download>>(emptyList())
    /** Running and stopped downloads, newest first. */
    val active = _active.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    /** First come, first served, so a job's rows are written in the order things happened. */
    private val rows = Mutex()
    private var restoring: Job? = null
    /** Set while the service lives. Main thread. */
    internal var stopRunning: (() -> Unit)? = null

    /** MimeTypeMap first, then the built-in table. */
    val mimeLookup = object : MimeLookup {
        override fun extensionFor(mimeType: String) =
            MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) ?: BuiltInMimes.extensionFor(mimeType)

        override fun mimeFor(extension: String) =
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: BuiltInMimes.mimeFor(extension)
    }

    fun newId(): String = UUID.randomUUID().toString()

    fun start(context: Context, offer: DownloadOffer) {
        handedOver[offer.id] = offer
        if (!send(context, null, offer.id)) {
            handedOver.remove(offer.id)?.discard()
            _results.tryEmit(DownloadResult.Failed(offer.fileName))
        }
    }

    internal fun take(id: String): DownloadOffer? = handedOver.remove(id)

    fun act(context: Context, action: DownloadAction, id: String) {
        // Needs no service, so it also works where Android refuses to start one.
        if (action == DownloadAction.CANCEL && find(id)?.running == false) discard(context, id)
        else send(context, action, id)
    }

    private fun send(context: Context, action: DownloadAction?, id: String): Boolean = try {
        ContextCompat.startForegroundService(context, DownloadService.intent(context, action, id))
        true
    } catch (error: IllegalStateException) {
        // Not allowed to start a foreground service right now (app in the background).
        Log.w(TAG, "Could not start the download service", error)
        false
    }

    internal fun report(result: DownloadResult) {
        _results.tryEmit(result)
    }

    internal fun find(id: String): Download? = _active.value.firstOrNull { it.job.id == id }

    internal fun show(download: Download) = _active.update { list ->
        (list.filterNot { it.job.id == download.job.id } + download).sortedByDescending { it.job.createdAt }
    }

    /** Runs [block] after every earlier change to the stored jobs. */
    private fun store(context: Context, block: suspend (DownloadJobDao) -> Unit) =
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            rows.withLock {
                try {
                    withContext(Dispatchers.IO) { block(ZenDatabase.getInstance(context).downloadJobDao()) }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Log.w(TAG, "Could not update a stopped download: ${error.javaClass.simpleName}")
                }
            }
        }

    /** Keeps a stopped download, across a restart too unless it is secret. */
    internal fun stopped(context: Context, download: Download) {
        show(download.copy(running = false))
        if (!download.secret) store(context) { it.upsert(download.job) }
    }

    /** It is finished or gone; the file is not touched. */
    internal fun remove(context: Context, id: String) {
        _active.update { list -> list.filterNot { it.job.id == id } }
        store(context) { it.delete(id) }
    }

    /** Drops a stopped download with its partial file. */
    internal fun discard(context: Context, id: String) {
        val download = find(id)?.takeUnless { it.running } ?: return
        DownloadService.cancelNotification(context, id)
        remove(context, id)
        scope.launch { DownloadFiles(context).delete(download.job.destinationUri) }
    }

    /**
     * Once per process, before any download is made: brings back the stopped ones, and clears what a killed process
     * left behind (partial files nobody knows, notifications of private downloads).
     */
    @Synchronized
    fun restore(context: Context): Job = restoring ?: store(context) { dao ->
        val files = DownloadFiles(context)
        val jobs = dao.observeAll().first().mapNotNull { job ->
            val size = files.size(job.destinationUri)
            if (size == null) dao.delete(job.id)
            size?.let { job.copy(bytesDone = minOf(job.bytesDone, it)) }
        }
        jobs.forEach { show(Download(it, running = false)) }
        DownloadService.cancelNotificationsExcept(context, jobs.map { it.id }.toSet())
        files.deleteOrphans(jobs.map { it.destinationUri })
    }.also { restoring = it }

    /** Stops everything that runs and waits until it is stored. For a planned restart of the app. */
    suspend fun pauseAll() {
        withContext(Dispatchers.Main) { stopRunning?.invoke() }
        rows.withLock { }
    }

    /**
     * A stopped download keeps an address, so it goes where history goes: the job, its partial file and its
     * notification. A running one goes on, but nothing of it stays stored.
     */
    suspend fun forget(context: Context, matches: (DownloadJob) -> Boolean) {
        restore(context).join()
        for (download in _active.value.filter { !it.isPrivate && matches(it.job) }) {
            if (download.running) store(context) { it.delete(download.job.id) } else discard(context, download.job.id)
        }
        rows.withLock { }
    }

    fun openIntent(uri: Uri, mimeType: String): Intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, mimeType)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)

    private const val TAG = "Downloads"
}

/**
 * Saves downloads by streaming the response Gecko already has (cookies, POST results and blob:/data: URLs
 * all work, unlike re-requesting the URL); only the rest of a stopped download is asked for again. A `dataSync`
 * foreground service, so a download continues when the user leaves the app. Where the files go: [DownloadFiles].
 */
class DownloadService : Service() {

    /** One stretch of a download, from start or resume to its end or stop. */
    private class Run(@Volatile var download: Download, val body: InputStream?) {
        val signal = StopSignal()
        var task: Job? = null

        init { body?.let(signal::hold) }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val main = Handler(Looper.getMainLooper())
    /** Main thread only. */
    private val runs = LinkedHashMap<String, Run>()
    /** Commands that wait for [Downloads.restore]. */
    private var waiting = 0
    private var lastStartId = 0
    private val files by lazy { DownloadFiles(applicationContext) }
    private lateinit var notifications: NotificationManager

    override fun onCreate() {
        super.onCreate()
        notifications = getSystemService(NotificationManager::class.java)
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL_PROGRESS, "Downloads in progress", NotificationManager.IMPORTANCE_LOW)
        )
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL_DONE, "Finished downloads", NotificationManager.IMPORTANCE_DEFAULT)
        )
        Downloads.stopRunning = ::pauseAll
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        val id = intent?.data?.schemeSpecificPart.orEmpty()
        val action = DownloadAction.entries.firstOrNull { it.name == intent?.action }
        val offer = if (action == null) Downloads.take(id) else null
        try {
            // Always, even with nothing to do: a service started with startForegroundService must call it.
            ServiceCompat.startForeground(
                this, FOREGROUND_ID, foregroundNotification(),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
            )
        } catch (error: IllegalStateException) {
            // Android 15+: the daily time for downloads in the background is used up.
            Log.w(TAG, "Not allowed to run in the foreground", error)
            offer?.discard()
            (offer?.fileName ?: Downloads.find(id)?.job?.fileName)?.let { Downloads.report(DownloadResult.Failed(it)) }
            pauseAll()
            stopSelf()
            return START_NOT_STICKY
        }
        waiting++
        scope.launch(Dispatchers.Main) {
            Downloads.restore(applicationContext).join()
            waiting--
            if (offer != null) begin(offer) else when (action) {
                DownloadAction.PAUSE -> runs[id]?.let(::pause)
                DownloadAction.CANCEL -> runs[id]?.let(::drop) ?: Downloads.discard(applicationContext, id)
                DownloadAction.RESUME, DownloadAction.RETRY -> resume(id)
                null -> Unit
            }
            if (!stopIfIdle()) updateForeground()
        }.invokeOnCompletion { if (it != null) offer?.discard() }
        return START_NOT_STICKY
    }

    private fun begin(offer: DownloadOffer) = launchRun(Run(
        Download(
            DownloadJob(
                id = offer.id, url = offer.url, fileName = offer.fileName, mimeType = offer.mimeType, destinationUri = "",
                totalBytes = offer.size, bytesDone = 0, validator = offer.validator, state = DownloadJobState.PAUSED,
            ),
            running = true, isPrivate = offer.isPrivate, secret = offer.isPrivate || offer.isLocked,
        ),
        offer.body,
    ))

    private fun resume(id: String) {
        val stopped = Downloads.find(id)?.takeUnless { it.running } ?: return
        cancelNotification(this, id)
        launchRun(Run(stopped.copy(running = true), null))
    }

    private fun launchRun(run: Run) {
        val id = run.download.job.id
        runs[id] = run
        Downloads.show(run.download)
        run.task = scope.launch {
            var lastUpdate = 0L
            try {
                val job = transfer(run.download.job, run.body, files, run.signal, { job, offset -> fetch(job, offset, run.download.isPrivate) }) { job ->
                    run.download = run.download.copy(job = job)
                    val now = System.currentTimeMillis()
                    if (now - lastUpdate > PROGRESS_INTERVAL_MS) {
                        lastUpdate = now
                        Downloads.show(run.download)
                        main.post { updateForeground() }
                    }
                }
                val (name, uri) = files.publish(job)
                main.post { finished(run, name, uri) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                // No name and no address: the log is not the place for what was downloaded.
                Log.w(TAG, "Download stopped: ${error.javaClass.simpleName}, ${failureOf(error)}")
                run.signal.stop()
                main.post { failed(run, failureOf(error)) }
            }
        }
    }

    /** Asks Gecko for [job]'s file from [offset], with the cookies the first request had. */
    private suspend fun fetch(job: DownloadJob, offset: Long, isPrivate: Boolean): Reply = withContext(Dispatchers.Main) {
        val request = WebRequest.Builder(job.url).cacheMode(WebRequest.CACHE_MODE_NO_STORE).addHeader("Accept-Encoding", "identity")
        if (offset > 0) request.addHeader("Range", "bytes=$offset-").addHeader("If-Range", job.validator.orEmpty())
        val result = GeckoWebExecutor((application as ZenBrowserApp).geckoRuntime).fetch(
            request.build(), if (isPrivate) GeckoWebExecutor.FETCH_FLAGS_PRIVATE else GeckoWebExecutor.FETCH_FLAGS_NONE,
        )
        val response = try {
            result.await()
        } catch (cancelled: CancellationException) {
            result.accept({ late -> runCatching { late?.body?.close() } }, { }) // an answer that still comes has no reader
            throw cancelled
        }
        Reply(response?.statusCode ?: 0, response?.headers.orEmpty(), response?.body)
    }

    /** Ends [run] now, whatever its thread is waiting for. Null when the file is already complete. */
    private fun stop(run: Run): Download? {
        if (!run.signal.stop()) return null
        run.task?.cancel()
        runs.remove(run.download.job.id)
        return run.download
    }

    private fun pause(run: Run) {
        if (!run.download.canPause) return drop(run)
        val download = stop(run) ?: return
        val stopped = download.copy(running = false, job = download.job.copy(state = DownloadJobState.PAUSED))
        Downloads.stopped(applicationContext, stopped)
        notifyStopped(stopped)
    }

    private fun drop(run: Run) {
        val download = stop(run) ?: return
        Downloads.stopped(applicationContext, download.copy(secret = true)) // not stored: it goes at once
        Downloads.discard(applicationContext, download.job.id)
    }

    private fun pauseAll() = runs.values.toList().forEach(::pause)

    private fun finished(run: Run, name: String, uri: Uri) {
        val job = run.download.job
        runs.remove(job.id)
        Downloads.remove(applicationContext, job.id)
        notifyDone(run.download, name, uri)
        Downloads.report(DownloadResult.Saved(name, uri, job.mimeType))
        if (!stopIfIdle()) updateForeground()
    }

    private fun failed(run: Run, reason: DownloadJobState) {
        val job = run.download.job
        if (runs[job.id] !== run) return // paused or cancelled just before
        runs.remove(job.id)
        val stopped = run.download.copy(running = false, job = job.failed(reason))
        Downloads.stopped(applicationContext, if (stopped.canPause) stopped else stopped.copy(secret = true))
        if (!stopped.canPause) Downloads.discard(applicationContext, job.id)
        notifyStopped(stopped)
        Downloads.report(DownloadResult.Failed(job.fileName))
        if (!stopIfIdle()) updateForeground()
    }

    /** True when nothing is left and the service stopped. */
    private fun stopIfIdle(): Boolean {
        if (runs.isNotEmpty() || waiting > 0) return false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        // Only if no newer start is queued: that one brings its own download.
        stopSelfResult(lastStartId)
        return true
    }

    private fun updateForeground() {
        if (runs.isEmpty()) return
        notifications.notify(FOREGROUND_ID, foregroundNotification())
    }

    private fun foregroundNotification(): Notification {
        val single = runs.values.singleOrNull()
        if (single != null) return statusNotification(single.download).setOngoing(true).setCategory(NotificationCompat.CATEGORY_PROGRESS).build()
        return NotificationCompat.Builder(this, CHANNEL_PROGRESS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(openDownloads())
            .setContentTitle(if (runs.isEmpty()) "Starting download" else "Downloading ${runs.size} files")
            .setProgress(0, 0, true)
            .build()
    }

    /** The same text and buttons as the row in Downloads. */
    private fun statusNotification(download: Download): NotificationCompat.Builder {
        val job = download.job
        val failed = !download.running && job.state != DownloadJobState.PAUSED
        val builder = NotificationCompat.Builder(this, CHANNEL_PROGRESS)
            .setSmallIcon(
                when {
                    download.running -> android.R.drawable.stat_sys_download
                    failed -> android.R.drawable.stat_notify_error
                    else -> android.R.drawable.ic_media_pause
                },
            )
            .setOnlyAlertOnce(true)
            .setContentTitle(notificationTitle(download, job.fileName))
            .setContentText(job.statusText(download.running))
            .setContentIntent(openDownloads())
        if (!failed) builder.setProgress(1000, job.permille ?: 0, download.running && job.permille == null)
        // A dropped download has nothing left to act on.
        if (download.running || download.canPause) for (action in download.actions()) {
            builder.addAction(0, action.label, PendingIntent.getForegroundService(this, 0, intent(this, action, job.id), PendingIntent.FLAG_IMMUTABLE))
        }
        return builder
    }

    private fun notifyStopped(download: Download) {
        if (!notifications.areNotificationsEnabled()) return
        notifications.notify(download.job.id, STOPPED_ID, statusNotification(download).setAutoCancel(!download.canPause).build())
    }

    private fun notifyDone(download: Download, name: String, uri: Uri) {
        if (!notifications.areNotificationsEnabled()) return
        val open = PendingIntent.getActivity(
            this, 0, Downloads.openIntent(uri, download.job.mimeType),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        notifications.notify(
            download.job.id, DONE_ID,
            NotificationCompat.Builder(this, CHANNEL_DONE)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(notificationTitle(download, name))
                .setContentText("Download complete · Tap to open")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }

    private fun openDownloads() = PendingIntent.getActivity(
        this, 0, Intent(this, DownloadsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE,
    )

    override fun onTimeout(startId: Int, fgsType: Int) {
        // Android 15+ caps dataSync services at 6 hours a day.
        pauseAll()
        stopSelf()
    }

    override fun onDestroy() {
        Downloads.stopRunning = null
        pauseAll()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_PROGRESS = "downloads_progress"
        private const val CHANNEL_DONE = "downloads_done"
        private const val FOREGROUND_ID = 4100
        /** Tagged with the download's id. */
        private const val DONE_ID = 4200
        private const val STOPPED_ID = 4201
        private const val PROGRESS_INTERVAL_MS = 500L
        private const val TAG = "DownloadService"

        /** The id is the address, so each download and action gets its own PendingIntent. */
        internal fun intent(context: Context, action: DownloadAction?, id: String): Intent =
            Intent(context, DownloadService::class.java).setAction(action?.name).setData(Uri.fromParts("download", id, null))

        internal fun cancelNotification(context: Context, id: String) =
            context.getSystemService(NotificationManager::class.java).cancel(id, STOPPED_ID)

        internal fun cancelNotificationsExcept(context: Context, ids: Set<String>) {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.activeNotifications.filter { it.id == STOPPED_ID && it.tag !in ids }.forEach { manager.cancel(it.tag, it.id) }
        }
    }
}

/** Notifications show on the lock screen, so a private or locked download does not say what it is there. */
internal fun notificationTitle(download: Download, fileName: String): String = if (download.secret) "Private download" else fileName
