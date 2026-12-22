/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LetterDiscTest {
    /** Yellow discs were 4.2:1 in the dark theme. */
    @Test fun theLetterReadsOnEveryHue() {
        for (dark in listOf(true, false)) for (hue in 0 until 360) {
            val (low, high) = listOf(discColor(hue, dark).luminance(), discLetterColor(dark).luminance()).sorted()
            val contrast = (high + 0.05f) / (low + 0.05f)
            assertTrue("hue $hue dark=$dark is $contrast:1", contrast >= 4.5f)
        }
    }

    @Test fun oneSiteKeepsOneDiscOnEveryPageAndSubdomain() {
        val disc = siteAvatar("https://en.wikipedia.org/wiki/Moth", "Moth")
        assertEquals("W", disc.letter)
        assertEquals(disc, siteAvatar("https://m.wikipedia.org/", "Wikipedia"))
    }
}
