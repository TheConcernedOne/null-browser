/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import app.zen.browser.service.MediaCommand
import app.zen.browser.service.MediaPlaybackController
import app.zen.browser.service.MediaPlaybackState
import app.zen.browser.service.MediaPlaybackTarget
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.MediaSession

/** Adapts GeckoView 162's media delegate without retaining an Android Activity. */
class GeckoMediaSession(
    tabId: String,
    privateMode: Boolean,
    private val controller: MediaPlaybackController,
    private val activityChanged: () -> Unit,
) : MediaSession.Delegate, MediaPlaybackTarget {
    override var mediaState = MediaPlaybackState(tabId = tabId, private = privateMode)
        private set
    private var transport: MediaSession? = null
    private var closed = false

    init { controller.register(this) }

    private fun update(state: MediaPlaybackState, prefer: Boolean = false) {
        if (closed) return
        mediaState = state
        controller.update(this, prefer)
        activityChanged()
    }

    fun locationChanged(url: String?) { update(mediaState.copy(url = url)) }

    fun elementFullscreen(fullscreen: Boolean) {
        update(mediaState.copy(fullscreen = fullscreen,
            videoWidth = if (fullscreen) mediaState.videoWidth else 0,
            videoHeight = if (fullscreen) mediaState.videoHeight else 0))
    }

    override fun onActivated(session: GeckoSession, mediaSession: MediaSession) {
        transport = mediaSession
        update(mediaState.copy(active = true))
    }

    override fun onDeactivated(session: GeckoSession, mediaSession: MediaSession) { reset() }

    override fun onMetadata(session: GeckoSession, mediaSession: MediaSession, metadata: MediaSession.Metadata) {
        // Never retain private title/artist/album/artwork in the application media registry.
        update(mediaState.copy(title = metadata.title.takeUnless { mediaState.private },
            artist = metadata.artist.takeUnless { mediaState.private }, album = metadata.album.takeUnless { mediaState.private }))
    }

    override fun onPlay(session: GeckoSession, mediaSession: MediaSession) {
        transport = mediaSession
        update(mediaState.copy(active = true, playing = true), prefer = true)
    }

    override fun onPause(session: GeckoSession, mediaSession: MediaSession) { update(mediaState.copy(playing = false)) }
    override fun onStop(session: GeckoSession, mediaSession: MediaSession) { stopped() }

    override fun onFeatures(session: GeckoSession, mediaSession: MediaSession, features: Long) {
        update(mediaState.copy(previous = features and MediaSession.Feature.PREVIOUS_TRACK != 0L,
            next = features and MediaSession.Feature.NEXT_TRACK != 0L,
            seekable = features and MediaSession.Feature.SEEK_TO != 0L))
    }

    override fun onPositionState(session: GeckoSession, mediaSession: MediaSession, state: MediaSession.PositionState) {
        update(mediaState.copy(positionSeconds = state.position, durationSeconds = state.duration, playbackRate = state.playbackRate))
    }

    override fun onFullscreen(session: GeckoSession, mediaSession: MediaSession, enabled: Boolean, metadata: MediaSession.ElementMetadata?) {
        update(mediaState.copy(fullscreen = enabled, videoWidth = metadata?.width ?: 0, videoHeight = metadata?.height ?: 0))
    }

    override fun command(command: MediaCommand, positionSeconds: Double) {
        val media = transport ?: return
        when (command) {
            MediaCommand.PLAY -> media.play()
            MediaCommand.PAUSE -> media.pause()
            MediaCommand.STOP -> { media.stop(); stopped() }
            MediaCommand.PREVIOUS -> if (mediaState.previous) media.previousTrack()
            MediaCommand.NEXT -> if (mediaState.next) media.nextTrack()
            MediaCommand.SEEK -> if (mediaState.seekable && positionSeconds.isFinite()) media.seekTo(positionSeconds.coerceAtLeast(0.0), false)
        }
    }

    override fun refreshMediaActivity() = activityChanged()

    private fun stopped() { update(mediaState.copy(active = false, playing = false)) }

    fun reset() {
        transport = null
        update(MediaPlaybackState(tabId = mediaState.tabId, private = mediaState.private, url = mediaState.url))
    }

    fun close() {
        transport?.stop()
        closed = true
        transport = null
        controller.remove(this)
    }
}
