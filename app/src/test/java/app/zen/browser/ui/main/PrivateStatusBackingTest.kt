/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import androidx.compose.ui.graphics.luminance
import app.zen.browser.ui.theme.ZenPrivateColorScheme
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivateStatusBackingTest {
    /** Private status bar icons are light, so a private tab always has a plum strip over whatever lies under the bar. */
    @Test fun privateTabKeepsPlumBehindTheStatusBar() {
        val src = File("src/main/java/app/zen/browser/ui/main/MainActivity.kt").readText()
        assertTrue(src.contains("if (isPrivate) Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(barStrip))"))
        // White icons need a dark ground: 4.5:1 against white means luminance at most about 0.18.
        assertTrue(ZenPrivateColorScheme.background.luminance() <= 0.18f)
    }
}
