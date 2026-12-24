/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.privacy

import app.zen.browser.ui.settings.SettingsViewModel.ClearTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClearOnExitTest {
    @Test fun neverChosenMeansTheDefault() {
        assertEquals(DEFAULT_EXIT_CLEAR, clearTargetsFor(null))
        assertEquals(DEFAULT_EXIT_CLEAR, clearTargetsFor(emptySet()))
        assertEquals(setOf(ExitClearItem.HISTORY, ExitClearItem.SITE_DATA, ExitClearItem.CACHE), DEFAULT_EXIT_CLEAR)
    }

    /** The key acceptance rule: a hand-edited or restored setting cannot make Zen delete passwords or bookmarks. */
    @Test fun passwordsBookmarksAndUnknownEntriesAreDropped() {
        val items = clearTargetsFor(setOf("history", "passwords", "bookmarks", "logins", "PASSWORDS", "everything", ""))
        assertEquals(setOf(ExitClearItem.HISTORY), items)
        assertTrue(clearTargetsFor(setOf("passwords", "bookmarks")).isEmpty())
    }

    @Test fun noChoiceCanReachPasswords() {
        // Every possible selection, including all of them at once.
        ExitClearItem.entries.forEach { item ->
            assertFalse(ClearTarget.PASSWORDS in exitClearTargets(setOf(item)))
            assertFalse(ClearTarget.PERMISSIONS in exitClearTargets(setOf(item)))
        }
        val all = exitClearTargets(ExitClearItem.entries.toSet())
        assertEquals(setOf(ClearTarget.HISTORY, ClearTarget.SITE_DATA, ClearTarget.CACHE), all)
    }

    @Test fun openTabsIsNotASharedTarget() {
        assertTrue(exitClearTargets(setOf(ExitClearItem.OPEN_TABS)).isEmpty())
        assertFalse(ClearTarget.OPEN_TABS in exitClearTargets(ExitClearItem.entries.toSet()))
    }

    @Test fun enablingWithNothingUsableFallsBackToTheDefault() {
        assertEquals(DEFAULT_EXIT_CLEAR, itemsToEnable(clearTargetsFor(setOf("passwords", "bookmarks"))))
        assertEquals(setOf(ExitClearItem.CACHE), itemsToEnable(setOf(ExitClearItem.CACHE)))
    }

    @Test fun startClearNeedsTheFeaturePendingAndTheFirstBrowserOfTheProcess() {
        assertTrue(shouldClearOnStart(enabled = true, pending = true, firstInProcess = true))
        assertFalse(shouldClearOnStart(false, true, true))
        assertFalse(shouldClearOnStart(true, false, true))
        // Android recreated the browser in the same process: the flag is this run's own, so nothing is cleared.
        assertFalse(shouldClearOnStart(true, true, false))
    }

    @Test fun flagsAreTheUnionOfTheChosenTargets() {
        val flags = app.zen.browser.ui.settings.browsingDataFlags(exitClearTargets(DEFAULT_EXIT_CLEAR))
        assertEquals(
            ClearTarget.SITE_DATA.flags or ClearTarget.CACHE.flags, flags,
        )
    }
}
