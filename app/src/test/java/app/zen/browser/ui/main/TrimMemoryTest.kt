/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import android.content.ComponentCallbacks2
import org.junit.Assert.assertEquals
import org.junit.Test

@Suppress("DEPRECATION")
class TrimMemoryTest {
    private val nothing = TrimResponse(dropThumbnails = false, closeSessions = false)
    private val picturesOnly = TrimResponse(dropThumbnails = true, closeSessions = false)
    private val everything = TrimResponse(dropThumbnails = true, closeSessions = true)

    @Test
    fun runningModerate_changesNothing() {
        assertEquals(nothing, trimResponse(ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE))
    }

    @Test
    fun runningLowAndCritical_dropPicturesAndCloseHiddenPages() {
        assertEquals(everything, trimResponse(ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW))
        assertEquals(everything, trimResponse(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL))
    }

    @Test
    fun uiHidden_dropsPicturesButKeepsPages() {
        assertEquals(picturesOnly, trimResponse(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN))
    }

    @Test
    fun betweenUiHiddenAndBackground_stillKeepsPages() {
        assertEquals(picturesOnly, trimResponse(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN + 1))
        assertEquals(picturesOnly, trimResponse(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND - 1))
    }

    @Test
    fun backgroundAndAbove_closeHiddenPages() {
        assertEquals(everything, trimResponse(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND))
        assertEquals(everything, trimResponse(ComponentCallbacks2.TRIM_MEMORY_MODERATE))
        assertEquals(everything, trimResponse(ComponentCallbacks2.TRIM_MEMORY_COMPLETE))
    }

    @Test
    fun unknownLowLevels_changeNothing() {
        assertEquals(nothing, trimResponse(0))
        assertEquals(nothing, trimResponse(ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW - 1))
    }
}
