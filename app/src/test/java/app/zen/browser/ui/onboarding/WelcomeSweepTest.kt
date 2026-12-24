/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.onboarding

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class WelcomeSweepTest {
    /** The sweep over the main button is a rectangle; without a clip it lit the corners and shadow outside the button. */
    @Test fun lightSweepOverTheMainButtonIsClippedToItsShape() {
        val src = File("src/main/java/app/zen/browser/ui/onboarding/WelcomeContent.kt").readText()
        assertTrue(src.contains("0.12f, clipTo = RoundedCornerShape(ZenRadius.l)"))
        assertTrue(src.contains("clipPath(clip, block = sweep)"))
    }
}
