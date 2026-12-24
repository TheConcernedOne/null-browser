/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.settings

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BringIntoViewTest {
    // Window 1000px tall, bar 100px at the top, 50px inset at the bottom: the free band is 100..950.
    private fun d(offset: Float, size: Float) = bringIntoViewDistance(offset, size, 1000f, 100f, 50f)

    @Test fun rowInsideTheBandStaysPut() = assertEquals(0f, d(200f, 100f))
    @Test fun rowBehindTheBarScrollsDownToItsEdge() = assertEquals(-60f, d(40f, 100f))
    @Test fun rowBelowTheBandScrollsUp() = assertEquals(80f, d(900f, 130f))
    @Test fun rowTallerThanTheBandShowsItsStart() = assertEquals(-20f, d(80f, 900f))

    @Test fun bothPageKindsUseIt() {
        val src = File("src/main/java/app/zen/browser/ui/settings/SettingsActivity.kt").readText()
        assertTrue(src.contains("KeepFocusClear("))
    }
}
