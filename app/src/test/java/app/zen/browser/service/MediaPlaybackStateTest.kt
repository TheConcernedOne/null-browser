/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.service

import org.junit.Assert.*
import org.junit.Test

class MediaPlaybackStateTest {
    @Test fun stoppingOrClosingTheOwnerDoesNotShowAnUnrelatedPausedSession() {
        val paused = MediaPlaybackState("other", active = true)
        assertNull(mediaNotificationOwner(listOf(paused), "closed"))
        assertNull(mediaNotificationOwner(listOf(paused), null))
        assertNull(mediaNotificationOwner(listOf(paused.copy(active = false)), "other"))
    }

    @Test fun latestPlayingTabOwnsControlsAndPauseKeepsItsControls() {
        val first = MediaPlaybackState("first", active = true, playing = true)
        val second = MediaPlaybackState("second", active = true, playing = true)
        assertEquals(second, mediaNotificationOwner(listOf(first, second), "first"))
        val paused = second.copy(playing = false)
        assertEquals(paused, mediaNotificationOwner(listOf(paused), "second"))
        assertEquals(first, mediaNotificationOwner(listOf(first, paused), "second"))
    }

    @Test fun mapsGeckoMetadataAndUsesHostForMissingFields() {
        val state = MediaPlaybackState("tab", title = "Song", artist = "Artist", album = "Album", url = "https://music.example/watch?q=secret")
        assertEquals(MediaNotificationContent("Song", "Artist", "Album"), mediaNotificationContent(state))
        assertEquals(MediaNotificationContent("music.example", "music.example", null),
            mediaNotificationContent(state.copy(title = " ", artist = null, album = "")))
    }

    @Test fun privateMetadataNeverReachesTheNotificationOrFrameworkSession() {
        val state = MediaPlaybackState("private", private = true, title = "Secret title", artist = "Secret artist",
            album = "Secret album", url = "https://secret.example/private")
        assertEquals(MediaNotificationContent("Private tab", null, null), mediaNotificationContent(state))
    }

    @Test fun unknownOrMalformedSitesHaveAGenericFallback() {
        listOf(null, "", "not a URL", "about:blank").forEach { url ->
            assertEquals(MediaNotificationContent("Pocket Zen media", null, null), mediaNotificationContent(MediaPlaybackState("tab", url = url)))
        }
    }

    @Test fun extremeRatiosClampToAndroidLimits() {
        assertEquals(VideoAspectRatio(239, 100), pipAspectRatio(Long.MAX_VALUE, 1))
        assertEquals(VideoAspectRatio(100, 239), pipAspectRatio(1, Long.MAX_VALUE))
        assertEquals(VideoAspectRatio(239, 100), pipAspectRatio(239, 100))
        assertEquals(VideoAspectRatio(100, 239), pipAspectRatio(100, 239))
    }

    @Test fun unknownDimensionsUseWidescreenAndValidDimensionsKeepTheirShape() {
        listOf(0L to 0L, -1L to 1080L, 1920L to 0L).forEach { (width, height) ->
            assertEquals(VideoAspectRatio(16, 9), pipAspectRatio(width, height))
        }
        listOf(1920L to 1080L, 1080L to 1920L, Long.MAX_VALUE to Long.MAX_VALUE).forEach { (width, height) ->
            val ratio = pipAspectRatio(width, height)
            assertEquals(width.toDouble() / height, ratio.width.toDouble() / ratio.height, 0.000001)
        }
    }

    @Test fun nearBoundaryRoundingStaysInsideAndroidLimits() {
        listOf(418_410_043L to 1_000_000_000L, 2_389_999_999L to 1_000_000_000L).forEach { (width, height) ->
            val ratio = pipAspectRatio(width, height).let { it.width.toDouble() / it.height }
            assertTrue(ratio >= 100.0 / 239.0)
            assertTrue(ratio <= 239.0 / 100.0)
        }
    }

    @Test fun aLockedTabReportsAsLittleAsAPrivateOne() {
        val state = MediaPlaybackState("locked", active = true, playing = true, title = "Secret title", artist = "Secret artist",
            album = "Secret album", url = "https://secret.example/watch")
        assertEquals(MediaPlaybackState("locked", active = true, playing = true, private = true), withoutMetadata(state))
        assertEquals(MediaNotificationContent("Private tab", null, null), mediaNotificationContent(withoutMetadata(state)))
    }
}
