/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import org.junit.Assert.assertEquals
import org.junit.Test

/** Pixels here are dp at density 1: the sheet is 344 wide on a 360dp phone (8dp sheet padding each side), gap 8, label padding 12. */
class MenuActionColumnsTest {
    private fun columns(available: Int, widestWord: Int) = menuActionColumns(available, widestWord, gapPx = 8, padPx = 12)

    @Test fun fourFitWhenTheLongestWordHasRoomPlusPaddingEachSide() {
        // "Bookmark" is about 55dp at 1x: cell (344 - 24) / 4 = 80 >= 55 + 24
        assertEquals(4, columns(344, 55))
        assertEquals(4, columns(344, 56)) // exactly 80
        assertEquals(2, columns(344, 57)) // one dp short: stack instead of squeezing the padding
    }

    @Test fun largeTextStacksInTwoAndThenOne() {
        assertEquals(2, columns(344, 72)) // 1.3x text: 4 columns cannot keep 12dp each side
        assertEquals(2, columns(344, 144)) // cell 168 >= 144 + 24
        assertEquals(1, columns(344, 145))
        assertEquals(1, columns(304, 200))
    }

    @Test fun narrowScreensStackSooner() {
        assertEquals(2, columns(304, 55)) // 320dp wide phone: (304 - 24) / 4 = 70 < 79
        assertEquals(4, columns(600, 90)) // a tablet sheet keeps four
    }
}
