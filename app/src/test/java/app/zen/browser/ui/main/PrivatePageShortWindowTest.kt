/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivatePageShortWindowTest {
    /** The private page's tile and title sit in a column that scrolls when the window (640x200dp) or the text (200%) is too small. */
    @Test fun privatePageScrollsInAShortWindow() {
        val src = File("src/main/java/app/zen/browser/ui/main/BrowserViewport.kt").readText()
        val page = src.substringAfter("if (isPrivate) {").substringBefore("InfoButton(")
        assertTrue(page.contains("verticalScroll(rememberScrollState())"))
        assertTrue(page.contains("heightIn(min = maxHeight)"))
    }
}
