/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlanceLogicTest {
    @Test fun normalTabRecordsHistoryPrivateDoesNot() {
        assertTrue(glanceRecordsHistory(isPrivate = false))
        assertFalse(glanceRecordsHistory(isPrivate = true))
    }

    @Test fun glanceSessionCountsAgainstTheLiveBudget() {
        assertEquals(0, sessionsOverBudget(tabSessions = 5, glanceOpen = false, max = 5))
        assertEquals(1, sessionsOverBudget(tabSessions = 5, glanceOpen = true, max = 5))
        assertEquals(1, sessionsOverBudget(tabSessions = 2, glanceOpen = true, max = 2))
    }

    @Test fun backStepsBackThenCloses() {
        assertFalse(glanceBackClosesCard(canGoBack = true))
        assertTrue(glanceBackClosesCard(canGoBack = false))
    }

    @Test fun glanceBackWinsOverEveryOtherLayer() {
        assertEquals(BackAction.GLANCE, resolveBackAction(true, true, true, true, editingEssentials = true, glanceOpen = true))
        assertEquals(BackAction.PAGE_BACK, resolveBackAction(false, false, false, true, glanceOpen = false))
    }

    @Test fun onlyWebLinksOpenInTheCard() {
        assertTrue(glanceCanOpen("https://example.org/a"))
        assertTrue(glanceCanOpen("http://example.org"))
        assertFalse(glanceCanOpen("intent://x"))
        assertFalse(glanceCanOpen("file:///sdcard/a.html"))
        assertFalse(glanceCanOpen("javascript:alert(1)"))
    }

    @Test fun errorDocumentStartKeepsTheFailedState() {
        assertTrue(glanceFailedAfterPageStart(true, app.zen.browser.gecko.ERROR_PAGE_PREFIX + "x"))
        assertFalse(glanceFailedAfterPageStart(true, "https://example.org"))
        assertFalse(glanceFailedAfterPageStart(false, app.zen.browser.gecko.ERROR_PAGE_PREFIX + "x"))
    }

    @Test fun roomOnlyCountsSessionsThatCannotBeSuspended() {
        assertTrue(glanceHasRoom(liveSessions = 2, suspendable = 1, max = 2))
        assertFalse(glanceHasRoom(liveSessions = 2, suspendable = 0, max = 2))
        assertTrue(glanceHasRoom(liveSessions = 5, suspendable = 4, max = 5))
    }

    @Test fun downloadClosesTheCardOnlyBeforeAPageShowed() {
        assertTrue(glanceClosesAfterDownload(hasShownPage = false))
        assertFalse(glanceClosesAfterDownload(hasShownPage = true))
    }

    @Test fun openInTabKeepsThePageOnlyWhenTheCardShowsOne() {
        val shown = GlanceState("https://a.example/", false, hasShownPage = true)
        assertTrue(glanceCanAdopt(shown, crashed = false))
        assertFalse(glanceCanAdopt(shown.copy(hasShownPage = false), crashed = false))
        assertFalse(glanceCanAdopt(shown.copy(failed = true), crashed = false))
        assertFalse(glanceCanAdopt(shown, crashed = true))
    }

    /** BUG-062: the page's process can die, or its private set change, while the new tab is being stored. */
    @Test fun theTabTakesOverOnlyALivePageFromItsOwnCookieJar() {
        assertTrue(glanceStillAdoptable(null, null, alive = true))
        assertTrue(glanceStillAdoptable("jar", "jar", alive = true))
        assertFalse(glanceStillAdoptable(null, null, alive = false))
        assertFalse(glanceStillAdoptable(null, "jar", alive = true))
    }

    @Test fun promptsWaitWhileTheCardIsOpenAndAreKept() {
        val queue = listOf("a", "b")
        assertEquals(null, promptToShow(true, queue))
        assertEquals("a", promptToShow(false, queue))
        assertEquals(null, promptToShow(false, emptyList<String>()))
    }
}
