/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ZenColourDialTest {
    private val hues = (0 until 72).map { it * 5f }
    private val strengths = (1..8).map { it / 10f }

    private fun ratio(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    private fun check(name: String, text: Color, ground: Color, least: Float = 4.5f) =
        ratio(text, ground).let { assertTrue("$name is $it", it >= least) }

    private fun checkLook(name: String, dots: List<ColourDot>, dark: Boolean) {
        val chrome = (if (dark) ZenDarkChrome else ZenLightChrome).withDial(dots, 0, dark)
        val scheme = (if (dark) ZenDarkColors else ZenLightColors).withDial(dots, dark)
        val s = chrome.surfaces
        assertEquals(chrome.ground[1], scheme.background)
        for (ground in chrome.ground) {
            check("$name ink", scheme.onSurface, ground)
            check("$name ink on background", scheme.onBackground, ground)
            check("$name muted", scheme.onSurfaceVariant, ground)
            check("$name caption", s.caption, ground)
            check("$name error", scheme.error, ground)
            check("$name accent text", scheme.primary, ground)
            val glass = s.glass.compositeOver(ground)
            check("$name ink on glass", scheme.onSurface, glass)
            check("$name muted on glass", scheme.onSurfaceVariant, glass)
            check("$name muted in a well", scheme.onSurfaceVariant, s.well.compositeOver(ground))
        }
        for (surface in listOf(s.cardTop, s.cardLow, s.raisedTop, s.raisedLow, s.sheetTop, s.sheetLow)) {
            check("$name muted on a surface", scheme.onSurfaceVariant, surface)
            check("$name caption on a surface", s.caption, surface)
            check("$name accent on a surface", scheme.primary, surface)
        }
        check("$name accent label", scheme.onPrimary, scheme.primary, if (dark) 7f else 5f)
        check("$name container label", scheme.onPrimaryContainer, scheme.primaryContainer)
        for (fill in accentFill(scheme.primary, dark)) {
            check("$name label on the lit fill", scheme.onPrimary, fill)
            for (thumb in switchThumb(true, dark, scheme.onPrimary)) check("$name switch thumb", thumb, fill, 3f)
        }
    }

    @Test fun everyHueAndStrengthIsReadable() {
        for (dark in listOf(true, false)) for (hue in hues) for (strength in strengths)
            checkLook("dark=$dark hue=$hue strength=$strength", listOf(colourDot(hue, strength)), dark)
    }

    /** Several dots mix, and the accent of the first one also has to be read on the ground of the others. */
    @Test fun mixedDotsAreReadable() {
        for (dark in listOf(true, false)) for (first in hues step 3) for (second in hues step 3) {
            val a = colourDot(first, 0.8f)
            val b = colourDot(second, 0.8f)
            checkLook("dark=$dark $first+$second", listOf(a, b), dark)
            checkLook("dark=$dark $first+$second+$first", listOf(a, b, a), dark)
        }
    }

    private infix fun <T> List<T>.step(n: Int) = filterIndexed { i, _ -> i % n == 0 }

    @Test fun noDotsChangesNothing() {
        assertEquals(ZenDarkChrome, ZenDarkChrome.withDial(emptyList(), 0, dark = true))
        assertSame(ZenLightColors, ZenLightColors.withDial(emptyList(), dark = false))
    }

    @Test fun storedDotsSurviveARoundTripAndBadValuesAreDropped() {
        val dots = listOf(colourDot(210f, 0.55f), colourDot(0f, 0.1f), colourDot(359.7f, 0.8f))
        assertEquals("210:0.55;0:0.1;0:0.8", colourDotsPref(dots))
        assertEquals(listOf(210f, 0f, 0f), parseColourDots(colourDotsPref(dots)).map { it.hue })
        assertEquals(emptyList<ColourDot>(), parseColourDots(null))
        assertEquals(emptyList<ColourDot>(), parseColourDots(""))
        assertEquals(emptyList<ColourDot>(), parseColourDots("peach;1;:;a:b;1:2:3;NaN:0.5;10:Infinity"))
        assertEquals(listOf(ColourDot(350f, 0.8f), ColourDot(5f, 0.1f)), parseColourDots("-10:9; 365 : -1 ;x"))
        assertEquals(MAX_DOTS, parseColourDots("1:.5;2:.5;3:.5;4:.5").size)
    }

    @Test fun theWheelReadsBackWhatItDraws() {
        for (hue in listOf(0f, 45f, 90f, 200f, 355f)) {
            val back = dotAt(dotOffset(colourDot(hue, 0.5f), 86f), 86f)
            assertEquals(hue, back.hue, 0.01f)
            assertEquals(0.5f, back.strength, 0.001f)
        }
        assertEquals(DotStrength.endInclusive, dotAt(Offset(0f, -400f), 86f).strength, 0f)
        assertEquals(DotStrength.start, dotAt(Offset.Zero, 86f).strength, 0f)
        assertTrue("up is hue 0", dotOffset(colourDot(0f, 0.5f), 86f).y < 0)
        assertTrue("clockwise", dotOffset(colourDot(90f, 0.5f), 86f).x > 0)
    }

    @Test fun theNearestDotTakesTheFinger() {
        val dots = listOf(colourDot(90f, 0.5f), colourDot(90f, 0.7f))
        assertEquals(0, nearestDot(dots, Offset(48f, 0f), 86f, reach = 24f))
        assertEquals(1, nearestDot(dots, Offset(56f, 0f), 86f, reach = 24f))
        assertNull(nearestDot(dots, Offset(-60f, 0f), 86f, reach = 24f))
    }

    @Test fun aQuickPickShowsItsOwnHue() {
        assertEquals(24f, ZenAccent.PEACH.dot().hue, 2f)
        assertEquals(113f, ZenAccent.SAGE.dot().hue, 2f)
        assertEquals(343f, ZenAccent.ROSE.dot().hue, 2f)
    }

    /** Private tabs keep their plum: the private chrome and scheme are used as they are, and the preview skips them. */
    @Test fun privateIsNeverTinted() {
        val ui = "src/main/java/app/zen/browser/ui"
        assertTrue(File("$ui/main/ZenFrame.kt").readText().contains("groundPreview?.takeUnless { base.isPrivate }"))
        File(ui).walk().filter { it.extension == "kt" }.forEach {
            assertTrue(it.name, !Regex("""ZenPrivate(Chrome|ColorScheme)\.withDial""").containsMatchIn(it.readText()))
        }
    }
}
