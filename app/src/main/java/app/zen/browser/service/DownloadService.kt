/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.coroutineContext

/** Stands for the file name in what a private or locked tab's download shows outside that tab. */
internal const val PRIVATE_FILE_LABEL = "1 file"

/** A download Gecko handed over, waiting for the user's OK or for the service. Owns [body] until it is saved or discarded. */
class DownloadOffer(
    val id: Int,
    val fileName: String,
    val mimeType: String,
    val size: Long?,
    val body: InputStream,
    /** From a private or locked tab. Asked each time: the tab's group can be locked while the file still downloads. */
    private val isPrivate: () -> Boolean = { false },
) {
    /** For notifications, messages and the log, which outlive the tab on screen. */
    fun label(name: String = fileName): String = if (isPrivate()) PRIVATE_FILE_LABEL else name

    fun discard() {
        try {
            body.close()
        } catch (_: IOException) {
        }
    }
}

sealed interface DownloadResult {
    val fileName: String

    data class Saved(override val fileName: String, val uri: Uri, val mimeType: String) : DownloadResult
    data class Failed(override val fileName: String) : DownloadResult
}

/** Hands offers to [DownloadService] (same process: the response stream can't go in an Intent) and reports results to the UI. */
object Downloads {
    private val nextId = AtomicInteger(1)
    private val handedOver = ConcurrentHashMap<Int, DownloadOffer>()
    private val _results = MutableSharedFlow<DownloadResult>(extraBufferCapacity = 8)
    val results: SharedFlow<DownloadResult> = _results

    /** MimeTypeMap first, then the built-in table. */
    val mimeLookup = object : MimeLookup {
        override fun extensionFor(mimeType: String) =
            MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) ?: BuiltInMimes.extensionFor(mimeType)

        override fun mimeFor(extension: String) =
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: BuiltInMimes.mimeFor(extension)
    }

    fun newId() = nextId.getAndIncrement()

    fun start(context: Context, offer: DownloadOffer) {
        handedOver[offer.id] = offer
        val intent = Intent(context, DownloadService::class.java).putExtra(DownloadService.EXTRA_ID, offer.id)
        try {
            ContextCompat.startForegroundService(context, intent)
        } catch (error: IllegalStateException) {
            // Not allowed to start a foreground service right now (app in the background).
            Log.w("Downloads", "Could not start the download service", error)
            handedOver.remove(offer.id)?.discard()
            _results.tryEmit(DownloadResult.Failed(offer.label()))
        }
    }

    internal fun take(id: Int): DownloadOffer? = handedOver.remove(id)

    internal fun report(result: DownloadResult) {
        _results.tryEmit(result)
    }

    fun openIntent(uri: Uri, mimeType: String): Intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, mimeType)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
}

/**
 * Saves downloads by streaming the response Gecko already has (cookies, POST results and blob:/data: URLs
 * all work, unlike re-requesting the URL). A `dataSync` foreground service, so a download continues when
 * the user leaves the app. Android 10+: MediaStore Downloads (shows in Files, no storage permission);
 * Android 8–9: the app's own external Downloads folder, opened through the FileProvider (DECISIONS 2026-12-14).
 */
class DownloadService : Service() {

    private class Running(val offer: DownloadOffer) {
        lateinit var job: Job
        @Volatile var bytes = 0L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val main = Handler(Looper.getMainLooper())
    private val running = ConcurrentHashMap<Int, Running>()
    private var lastStartId = 0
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
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        val id = intent?.getIntExtra(EXTRA_ID, -1) ?: -1
        if (intent?.action == ACTION_CANCEL) {
            running[id]?.let { cancel(it) }
            return START_NOT_STICKY
        }
        val offer = Downloads.take(id)
        if (offer != null) running[offer.id] = Running(offer)
        // Always, even with nothing to do: a service started with startForegroundService must call it.
        ServiceCompat.startForeground(
            this, FOREGROUND_ID, foregroundNotification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
        )
        if (offer == null) {
            stopIfIdle()
            return START_NOT_STICKY
        }
        val run = running.getValue(offer.id)
        run.job = scope.launch(start = CoroutineStart.LAZY) { save(run) }
        run.job.invokeOnCompletion { main.post { finished(offer.id) } }
        run.job.start()
        return START_NOT_STICKY
    }

    private suspend fun save(run: Running) {
        val offer = run.offer
        var target: Target? = null
        try {
            val opened = openTarget(offer.fileName, offer.mimeType)
            target = opened
            var lastUpdate = 0L
            offer.body.use { input ->
                opened.output.use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        run.bytes += read
                        val now = System.currentTimeMillis()
                        if (now - lastUpdate > PROGRESS_INTERVAL_MS) {
                            lastUpdate = now
                            main.post { updateForeground() }
                        }
                    }
                }
            }
            coroutineContext.ensureActive()
            val name = offer.label(opened.publish())
            notifyDone(offer.id, name, opened.uri, offer.mimeType)
            Downloads.report(DownloadResult.Saved(name, opened.uri, offer.mimeType))
        } catch (cancelled: CancellationException) {
            target?.abort()
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "Download failed: ${offer.label()}", error)
            target?.abort()
            offer.discard()
            notifyFailed(offer.id, offer.label())
            Downloads.report(DownloadResult.Failed(offer.label()))
        }
    }

    private fun cancel(run: Running) {
        run.job.cancel()
        // A blocking read only returns once the stream is closed.
        run.offer.discard()
    }

    private fun finished(id: Int) {
        running.remove(id)
        if (!stopIfIdle()) updateForeground()
    }

    /** True when nothing is left and the service stopped. */
    private fun stopIfIdle(): Boolean {
        if (running.isNotEmpty()) return false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        // Only if no newer start is queued: that one brings its own download.
        stopSelfResult(lastStartId)
        return true
    }

    private fun updateForeground() {
        if (running.isEmpty()) return
        notifications.notify(FOREGROUND_ID, foregroundNotification())
    }

    private fun foregroundNotification(): Notification {
        val builder = NotificationCompat.Builder(this, CHANNEL_PROGRESS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
        val runs = running.values.toList()
        val single = runs.singleOrNull()
        if (single == null) {
            builder.setContentTitle(if (runs.isEmpty()) "Starting download" else "Downloading ${runs.size} files")
                .setProgress(0, 0, true)
        } else {
            val total = single.offer.size
            builder.setContentTitle(single.offer.label())
                .setContentText(
                    if (total != null && total > 0) "${formatFileSize(single.bytes)} of ${formatFileSize(total)}"
                    else formatFileSize(single.bytes)
                )
                .addAction(0, "Cancel", cancelIntent(single.offer.id))
            if (total != null && total > 0) {
                builder.setProgress(1000, (single.bytes * 1000 / total).toInt().coerceIn(0, 1000), false)
            } else {
                builder.setProgress(0, 0, true)
            }
        }
        return builder.build()
    }

    private fun cancelIntent(id: Int) = PendingIntent.getService(
        this, id,
        Intent(this, DownloadService::class.java).setAction(ACTION_CANCEL).putExtra(EXTRA_ID, id),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun notifyDone(id: Int, name: String, uri: Uri, mimeType: String) {
        if (!notifications.areNotificationsEnabled()) return
        val open = PendingIntent.getActivity(
            this, id, Downloads.openIntent(uri, mimeType),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        notifications.notify(
            DONE_ID_BASE + id,
            NotificationCompat.Builder(this, CHANNEL_DONE)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(name)
                .setContentText("Download complete · Tap to open")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }

    private fun notifyFailed(id: Int, name: String) {
        if (!notifications.areNotificationsEnabled()) return
        notifications.notify(
            DONE_ID_BASE + id,
            NotificationCompat.Builder(this, CHANNEL_DONE)
                .setSmallIcon(android.R.drawable.stat_notify_error)
                .setContentTitle(name)
                .setContentText("Download failed")
                .setAutoCancel(true)
                .build(),
        )
    }

    /** Where a download is written; [publish] makes it visible and returns its final name. */
    private class Target(
        val uri: Uri,
        val output: OutputStream,
        val publish: () -> String,
        val abort: () -> Unit,
    )

    private fun openTarget(fileName: String, mimeType: String): Target =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) openMediaStoreTarget(fileName, mimeType) else openFileTarget(fileName)

    private fun openMediaStoreTarget(fileName: String, mimeType: String): Target {
        val resolver = contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        // MediaStore adds " (1)" itself when the name is taken.
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("MediaStore refused $fileName")
        val output = try {
            resolver.openOutputStream(uri) ?: throw IOException("No output stream for $uri")
        } catch (error: Exception) {
            resolver.delete(uri, null, null)
            throw error
        }
        return Target(
            uri = uri,
            output = output,
            publish = {
                resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                resolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                } ?: fileName
            },
            abort = {
                try {
                    output.close()
                } catch (_: IOException) {
                }
                resolver.delete(uri, null, null)
            },
        )
    }

    private fun openFileTarget(fileName: String): Target {
        val dir = (getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: File(filesDir, "Download")).apply { mkdirs() }
        val file = File(dir, uniqueFileName(fileName) { File(dir, it).exists() })
        val output = FileOutputStream(file)
        return Target(
            uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file),
            output = output,
            publish = { file.name },
            abort = {
                try {
                    output.close()
                } catch (_: IOException) {
                }
                file.delete()
            },
        )
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        // Android 15+ caps dataSync services at 6 hours a day.
        running.values.forEach(::cancel)
        stopSelf()
    }

    override fun onDestroy() {
        running.values.forEach(::cancel)
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val EXTRA_ID = "app.zen.browser.download.ID"
        private const val ACTION_CANCEL = "app.zen.browser.download.CANCEL"
        private const val CHANNEL_PROGRESS = "downloads_progress"
        private const val CHANNEL_DONE = "downloads_done"
        private const val FOREGROUND_ID = 4100
        private const val DONE_ID_BASE = 4200
        private const val PROGRESS_INTERVAL_MS = 500L
        private const val TAG = "DownloadService"
    }
}
