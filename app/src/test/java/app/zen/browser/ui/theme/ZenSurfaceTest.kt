/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZenSurfaceTest {
    private fun check(name: String, text: Color, ground: Color) {
        val (hi, lo) = listOf(text.luminance(), ground.luminance()).sortedDescending()
        val contrast = (hi + 0.05f) / (lo + 0.05f)
        assertTrue("$name is $contrast", contrast >= 4.5f)
    }

    @Test fun accentFillsKeepTheirTextReadable() {
        for (accent in ZenAccent.entries) for (dark in listOf(true, false)) {
            val c = if (dark) accent.dark else accent.light
            accentFill(c.primary, dark).forEach { check("$accent dark=$dark", c.onPrimary, it) }
        }
        accentFill(ZenPrivateColorScheme.primary, true).forEach { check("private", ZenPrivateColorScheme.onPrimary, it) }
    }

    @Test fun textStaysReadableOnEverySurface() {
        for ((chrome, scheme) in listOf(ZenDarkChrome to ZenDarkColors, ZenLightChrome to ZenLightColors, ZenPrivateChrome to ZenPrivateColorScheme)) {
            val s = chrome.surfaces
            val mode = "private=${chrome.isPrivate} ground=${chrome.ground[1]}"
            for (ground in chrome.ground + listOf(s.cardTop, s.cardLow)) check("caption $mode", s.caption, ground)
            for (ground in listOf(s.raisedTop, s.raisedLow, s.sheetTop, s.sheetLow, s.glass.compositeOver(chrome.ground[1]))) {
                check("text $mode", scheme.onSurface, ground)
                check("muted text $mode", scheme.onSurfaceVariant, ground)
            }
            // The worst thing that can scroll under the glass: a white page at night, a black one by day.
            val worst = if (scheme.surface.luminance() < 0.5f) Color.White else Color.Black
            check("text on glass $mode", scheme.onSurface, s.glass.compositeOver(worst))
        }
    }

    /** Owner rule (2026-12-22): outlines only through selectionRing. The colour picker's swatches come from web pages. */
    @Test fun noScreenDrawsItsOwnOutline() {
        val offenders = File("src/main/java/app/zen/browser/ui").walk().filter { it.extension == "kt" }
            .filterNot { it.name in setOf("ZenControls.kt", "PagePromptUi.kt") }
            .flatMap { file -> file.readLines().filter { Regex("""\.border\(|BorderStroke\(|OutlinedButton\(""").containsMatchIn(it) }.map { "${file.name}: ${it.trim()}" } }
        assertEquals(emptyList<String>(), offenders.toList())
    }
}
