/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sizes are dp at 1.0x font; label widths scale with the font. "Always" 40, "Hide on scroll" 84, "Compact" 52. */
class SegmentedFitTest {
    private val labels = listOf(40, 84, 52)
    private val pad = SEGMENT_LABEL_PADDING_DP
    private val gap = 4

    /** Tile area: screen minus the screen margin (16 each side) minus the settings row padding (12 each) minus the track padding (4 each). */
    private fun available(screenDp: Int) = screenDp - 2 * 16 - 2 * 12 - 2 * 4

    private fun fit(screenDp: Int, font: Float) =
        segmentWidths(labels.map { (it * font).toInt() }, available(screenDp), gap, pad)

    @Test fun threeLabelsFitOneLineAt360And1x() = assertNotNull(fit(360, 1.0f))
    @Test fun threeLabelsFitOneLineAt320And1x() = assertNotNull(fit(320, 1.0f))
    @Test fun stackAt320And1_3x() = assertNull(fit(320, 1.3f))
    @Test fun stackAt360And2x() = assertNull(fit(360, 2.0f))
    @Test fun stackAt320And2x() = assertNull(fit(320, 2.0f))
    @Test fun stackAt360And1_3x() = assertNull(fit(360, 1.3f))

    @Test fun everyLabelKeepsTwelveEachSideAndTheRowIsFilled() {
        listOf(320 to 1.0f, 360 to 1.0f).forEach { (screen, font) ->
            val widths = fit(screen, font)!!
            val scaled = labels.map { (it * font).toInt() }
            widths.forEachIndexed { i, w -> assertTrue(w - scaled[i] >= 2 * pad) }
            assertEquals(available(screen), widths.sum() + gap * (widths.size - 1))
        }
    }

    @Test fun exactFitIsAFitAndOnePixelOverStacks() {
        val natural = labels.sum() + 2 * pad * labels.size + gap * 2
        assertEquals(labels.map { it + 2 * pad }, segmentWidths(labels, natural, gap, pad))
        assertNull(segmentWidths(labels, natural - 1, gap, pad))
    }

    @Test fun longerLabelGetsWiderSegment() {
        val w = fit(360, 1.0f)!!
        assertTrue(w[1] > w[0] && w[1] > w[2])
    }
}
