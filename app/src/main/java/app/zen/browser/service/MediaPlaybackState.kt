/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.service

import java.net.URI
import kotlin.math.roundToInt

/** In-memory engine state. Private metadata is stripped before it reaches Android's media session. */
data class MediaPlaybackState(
    val tabId: String,
    val private: Boolean = false,
    val active: Boolean = false,
    val playing: Boolean = false,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val url: String? = null,
    val previous: Boolean = false,
    val next: Boolean = false,
    val seekable: Boolean = false,
    val positionSeconds: Double = 0.0,
    val durationSeconds: Double = 0.0,
    val playbackRate: Double = 1.0,
    val fullscreen: Boolean = false,
    val videoWidth: Long = 0,
    val videoHeight: Long = 0,
)

/** The state as a private tab reports it. */
fun withoutMetadata(state: MediaPlaybackState): MediaPlaybackState =
    state.copy(private = true, title = null, artist = null, album = null, url = null)

data class MediaNotificationContent(val title: String, val artist: String?, val album: String?)

/** Keep a paused owner, but closing/stopping it must not resurrect an unrelated paused tab. */
fun mediaNotificationOwner(states: List<MediaPlaybackState>, currentTabId: String?): MediaPlaybackState? =
    states.lastOrNull { it.active && it.playing }
        ?: states.firstOrNull { it.active && it.tabId == currentTabId }

fun mediaNotificationContent(state: MediaPlaybackState): MediaNotificationContent {
    if (state.private) return MediaNotificationContent("Private tab", null, null)
    val host = runCatching { URI(state.url.orEmpty()).host }.getOrNull()?.takeIf { it.isNotBlank() }
    return MediaNotificationContent(
        state.title?.takeIf { it.isNotBlank() } ?: host ?: "Pocket Zen media",
        state.artist?.takeIf { it.isNotBlank() } ?: host,
        state.album?.takeIf { it.isNotBlank() },
    )
}

data class VideoAspectRatio(val width: Int, val height: Int)

/** Android accepts ratios in [1 / 2.39, 2.39]. Avoid overflow and invalid/unknown video sizes. */
fun pipAspectRatio(width: Long, height: Long): VideoAspectRatio {
    if (width <= 0 || height <= 0) return VideoAspectRatio(16, 9)
    val ratio = width.toDouble() / height.toDouble()
    if (ratio <= 100.0 / 239.0) return VideoAspectRatio(100, 239)
    if (ratio >= 239.0 / 100.0) return VideoAspectRatio(239, 100)
    return VideoAspectRatio((ratio * 1_000_000).roundToInt().coerceIn(418_411, 2_390_000), 1_000_000)
}

enum class MediaCommand { PLAY, PAUSE, STOP, PREVIOUS, NEXT, SEEK }
