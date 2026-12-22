/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteAction
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import app.zen.browser.R
import app.zen.browser.ZenBrowserApp
import app.zen.browser.ui.main.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Framework media session supplies notification, headset, and lock-screen transport controls. */
class MediaPlaybackService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val playback get() = (application as ZenBrowserApp).mediaPlayback
    private val notifications get() = getSystemService(NotificationManager::class.java)
    private lateinit var mediaSession: MediaSession
    private var foreground = false
    private var pauseTimeout: Job? = null
    private var timeoutTab: String? = null
    private var releasedTab: String? = null
    private var lastState: MediaPlaybackState? = null
    private var stoppingForNoMedia = false

    override fun onCreate() {
        super.onCreate()
        notifications.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.media_channel), NotificationManager.IMPORTANCE_LOW).apply {
            setSound(null, null)
            setShowBadge(false)
        })
        playback.serviceCreated()
        mediaSession = MediaSession(this, "Pocket Zen media").apply {
            setCallback(object : MediaSession.Callback() {
                private fun send(command: MediaCommand, seconds: Double = 0.0) {
                    playback.current.value?.let { playback.command(it.tabId, command, seconds) }
                }
                override fun onPlay() = send(MediaCommand.PLAY)
                override fun onPause() = send(MediaCommand.PAUSE)
                override fun onStop() = send(MediaCommand.STOP)
                override fun onSkipToPrevious() = send(MediaCommand.PREVIOUS)
                override fun onSkipToNext() = send(MediaCommand.NEXT)
                override fun onSeekTo(pos: Long) = send(MediaCommand.SEEK, pos / 1000.0)
            }, Handler(Looper.getMainLooper()))
        }
        // Fulfil startForegroundService even if the tab closed between requesting and creating us.
        promote(notification(playback.current.value))
        scope.launch {
            combine(playback.current, playback.background) { state, background -> state to background }
                .collect { (state, background) -> render(state, background) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        playback.serviceCreated()
        stoppingForNoMedia = false
        val command = intent?.getStringExtra(EXTRA_COMMAND)?.let { value -> MediaCommand.entries.firstOrNull { it.name == value } }
        val tabId = intent?.getStringExtra(EXTRA_TAB_ID)
        if (command != null && tabId != null) playback.command(tabId, command)
        render(playback.current.value, playback.background.value)
        return START_NOT_STICKY
    }

    private fun render(state: MediaPlaybackState?, background: Boolean) {
        if (state == null) {
            stoppingForNoMedia = true
            playback.serviceStopping()
            pauseTimeout?.cancel()
            mediaSession.isActive = false
            stopForeground(STOP_FOREGROUND_REMOVE)
            notifications.cancel(NOTIFICATION_ID)
            foreground = false
            stopSelf()
            return
        }
        val content = mediaNotificationContent(state)
        mediaSession.setMetadata(MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, content.title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, content.artist)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, content.album)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, milliseconds(state.durationSeconds))
            .build())
        var actions = PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_STOP
        if (state.previous) actions = actions or PlaybackState.ACTION_SKIP_TO_PREVIOUS
        if (state.next) actions = actions or PlaybackState.ACTION_SKIP_TO_NEXT
        if (state.seekable) actions = actions or PlaybackState.ACTION_SEEK_TO
        val previous = lastState
        if (previous == null || previous.tabId != state.tabId || previous.playing != state.playing ||
            previous.positionSeconds != state.positionSeconds || previous.playbackRate != state.playbackRate ||
            previous.previous != state.previous || previous.next != state.next || previous.seekable != state.seekable) {
            mediaSession.setPlaybackState(PlaybackState.Builder().setActions(actions)
                .setState(if (state.playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    milliseconds(state.positionSeconds), if (state.playing) state.playbackRate.takeIf { it.isFinite() }?.toFloat() ?: 1f else 0f,
                    SystemClock.elapsedRealtime()).build())
        }
        lastState = state
        mediaSession.setSessionActivity(openTabIntent(this, state.tabId))
        mediaSession.isActive = true

        if (state.playing || !background) {
            pauseTimeout?.cancel()
            pauseTimeout = null
            timeoutTab = null
            releasedTab = null
        } else if (timeoutTab != state.tabId && releasedTab != state.tabId) {
            pauseTimeout?.cancel()
            timeoutTab = state.tabId
            pauseTimeout = scope.launch {
                delay(PAUSED_BACKGROUND_TIMEOUT_MS)
                if (playback.current.value?.let { it.tabId == state.tabId && !it.playing } == true && playback.background.value) {
                    releasedTab = state.tabId
                    stopForeground(STOP_FOREGROUND_DETACH)
                    foreground = false
                    notifications.notify(NOTIFICATION_ID, notification(playback.current.value))
                }
            }
        }
        val notification = notification(state)
        if (!foreground && (state.playing || !background)) promote(notification)
        else notifications.notify(NOTIFICATION_ID, notification)
    }

    private fun promote(notification: Notification) {
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            else startForeground(NOTIFICATION_ID, notification)
            foreground = true
        } catch (error: IllegalStateException) {
            Log.w("ZenMedia", "Android did not allow foreground playback", error)
            playback.current.value?.let { playback.command(it.tabId, MediaCommand.PAUSE) }
            stopSelf()
        } catch (error: SecurityException) {
            Log.w("ZenMedia", "Android denied foreground playback", error)
            playback.current.value?.let { playback.command(it.tabId, MediaCommand.PAUSE) }
            stopSelf()
        }
    }

    private fun notification(state: MediaPlaybackState?): Notification {
        val content = state?.let(::mediaNotificationContent)
        val builder = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_media_notification)
            .setContentTitle(content?.title ?: getString(R.string.media_channel))
            .setContentText(content?.artist)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setOngoing(state?.playing == true)
            .setVisibility(if (state?.private == true) Notification.VISIBILITY_PRIVATE else Notification.VISIBILITY_PUBLIC)
        val compact = mutableListOf<Int>()
        if (state != null) {
            builder.setContentIntent(openTabIntent(this, state.tabId))
                .setDeleteIntent(commandIntent(this, state.tabId, MediaCommand.STOP))
            if (state.previous) {
                compact.add(compact.size)
                builder.addAction(action(state, MediaCommand.PREVIOUS, android.R.drawable.ic_media_previous, R.string.media_previous))
            }
            compact.add(compact.size)
            builder.addAction(action(state, if (state.playing) MediaCommand.PAUSE else MediaCommand.PLAY,
                if (state.playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (state.playing) R.string.media_pause else R.string.media_play))
            if (state.next) {
                compact.add(compact.size)
                builder.addAction(action(state, MediaCommand.NEXT, android.R.drawable.ic_media_next, R.string.media_next))
            }
            builder.addAction(action(state, MediaCommand.STOP, R.drawable.ic_media_stop, R.string.media_stop))
        }
        if (state?.private == true) {
            builder.setPublicVersion(Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_media_notification)
                .setContentTitle("Private tab").setVisibility(Notification.VISIBILITY_PUBLIC).build())
        }
        return builder.setStyle(Notification.MediaStyle().setMediaSession(mediaSession.sessionToken)
            .setShowActionsInCompactView(*compact.toIntArray())).build()
    }

    private fun action(state: MediaPlaybackState, command: MediaCommand, icon: Int, label: Int) =
        Notification.Action.Builder(Icon.createWithResource(this, icon), getString(label), commandIntent(this, state.tabId, command)).build()

    override fun onDestroy() {
        scope.cancel()
        mediaSession.isActive = false
        mediaSession.release()
        notifications.cancel(NOTIFICATION_ID)
        playback.serviceDestroyed(pausePlayback = !stoppingForNoMedia)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL = "media_playback"
        private const val NOTIFICATION_ID = 2001
        private const val EXTRA_COMMAND = "media_command"
        const val EXTRA_TAB_ID = "media_tab_id"
        const val ACTION_OPEN_TAB = "app.zen.browser.action.OPEN_MEDIA_TAB"
        const val PAUSED_BACKGROUND_TIMEOUT_MS = 5 * 60 * 1000L

        private fun milliseconds(seconds: Double): Long = if (seconds.isFinite()) (seconds.coerceAtLeast(0.0) * 1000).toLong() else 0L

        private fun openTabIntent(context: Context, tabId: String): PendingIntent = PendingIntent.getActivity(context, tabId.hashCode(),
            Intent(context, MainActivity::class.java).setAction(ACTION_OPEN_TAB).putExtra(EXTRA_TAB_ID, tabId)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        private fun commandIntent(context: Context, tabId: String, command: MediaCommand): PendingIntent =
            PendingIntent.getService(context, 31 * tabId.hashCode() + command.ordinal,
                Intent(context, MediaPlaybackService::class.java).setAction("app.zen.browser.media.${command.name}.$tabId")
                    .putExtra(EXTRA_COMMAND, command.name).putExtra(EXTRA_TAB_ID, tabId), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        fun pipAction(context: Context, state: MediaPlaybackState): RemoteAction {
            val label = context.getString(if (state.playing) R.string.media_pause else R.string.media_play)
            return RemoteAction(Icon.createWithResource(context, if (state.playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play),
                label, label, commandIntent(context, state.tabId, if (state.playing) MediaCommand.PAUSE else MediaCommand.PLAY))
        }
    }
}
