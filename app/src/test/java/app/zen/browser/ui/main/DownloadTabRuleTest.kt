/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadTabRuleTest {
    @Test fun initialNavigationToADownloadClosesTheEmptyTab() {
        assertTrue(shouldCloseDownloadTab(openedForUrl = true, canGoBack = false, hasShownPage = false, fromNavigation = true))
    }

    @Test fun pageThatRenderedEarlierIsKeptEvenAfterBackClearsItsHistory() {
        assertFalse(shouldCloseDownloadTab(openedForUrl = true, canGoBack = false, hasShownPage = true, fromNavigation = true))
    }

    @Test fun tabWithNavigationHistoryIsKeptBeforeItsFirstPaint() {
        assertFalse(shouldCloseDownloadTab(openedForUrl = true, canGoBack = true, hasShownPage = false, fromNavigation = true))
    }

    @Test fun restoredTabsAndSecondExplicitNavigationsAreKept() {
        assertFalse(shouldCloseDownloadTab(openedForUrl = false, canGoBack = false, hasShownPage = false, fromNavigation = true))
    }

    @Test fun saveLinkOrImageDoesNotCloseAnUnrenderedTab() {
        assertFalse(shouldCloseDownloadTab(openedForUrl = true, canGoBack = false, hasShownPage = false, fromNavigation = false))
    }
}
