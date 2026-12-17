/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import org.junit.Assert.*
import org.junit.Test

class MediaSuspensionTest {
    @Test fun playingTabsSurviveBudgetAndMemoryPressureWhileLruOrderIsPreserved() {
        assertEquals(listOf("old", "recent"), suspendableSessionIds(
            listOf("music", "old", "video", "recent", "selected"), "selected", emptySet(), setOf("music", "video")))
    }

    @Test fun privateMediaIsProtectedAlongsideThePrivateCookieKeeper() {
        assertEquals(listOf("normal"), suspendableSessionIds(
            listOf("private-music", "normal", "private-keeper", "selected"), "selected",
            setOf("private-music", "private-keeper"), setOf("private-music")))
    }

    @Test fun pausingMakesTheHiddenTabEligibleAgain() {
        assertEquals(listOf("music"), suspendableSessionIds(listOf("music", "selected"), "selected", emptySet(), emptySet()))
        assertTrue(suspendableSessionIds(listOf("music"), null, emptySet(), setOf("music")).isEmpty())
    }
}
