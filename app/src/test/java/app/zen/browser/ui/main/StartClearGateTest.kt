/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** Source checks: neither class can be built in a JVM test. */
class StartClearGateTest {
    private fun source(name: String) = File("src/main/java/app/zen/browser/ui/main/$name").readText()

    /** BUG-049: while Clear on exit still deletes, no path may put a tab on screen, because that loads its page. */
    @Test fun noTabIsShownBeforeTheStartClearIsOver() {
        val model = source("MainViewModel.kt")
        val showTab = model.substringAfter("private fun showTab(tab: Tab?) {").trimStart()
        assertTrue(showTab.startsWith("if (tab != null && !tabsReady) return"))
        val restore = model.substringAfter("suspend fun selectMostRecentTab").substringBefore("showTab(")
        assertTrue(restore.contains("tabsReady = true"))
    }

    /** BUG-049: a screen that is only covered can still be read by TalkBack and used with a keyboard. */
    @Test fun theBrowserIsNotDrawnUnderTheOverlay() =
        assertTrue(source("MainActivity.kt").contains("if (!clearing) BrowserScreen(viewModel, pictureInPicture)"))

    /** The flag protects the frame a stopped window still holds, so it may only change while the window draws. */
    @Test fun screenshotsStayBlockedWhileTheAppIsStopped() {
        val activity = source("MainActivity.kt")
        assertTrue(activity.substringBefore("clearFlags(WindowManager.LayoutParams.FLAG_SECURE)")
            .substringAfterLast("lifecycleScope.launch").contains("repeatOnLifecycle(Lifecycle.State.STARTED)"))
    }
}
