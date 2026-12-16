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
