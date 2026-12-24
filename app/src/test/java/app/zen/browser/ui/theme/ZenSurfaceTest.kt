/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.theme

import app.zen.browser.ui.main.menuActionColumns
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
            for (ground in chrome.ground + listOf(s.cardTop, s.cardLow, s.raisedTop, s.raisedLow)) check("caption $mode", s.caption, ground)
            for (ground in listOf(s.raisedTop, s.raisedLow, s.sheetTop, s.sheetLow, s.glass.compositeOver(chrome.ground[1]))) {
                check("text $mode", scheme.onSurface, ground)
                check("muted text $mode", scheme.onSurfaceVariant, ground)
            }
            // The worst thing that can scroll under the glass: a white page at night, a black one by day.
            val worst = if (scheme.surface.luminance() < 0.5f) Color.White else Color.Black
            check("text on glass $mode", scheme.onSurface, s.glass.compositeOver(worst))
        }
    }

    private fun ratio(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    /** A checked switch's thumb must stand out from its lit track (3:1) in every accent, day and night. */
    @Test fun checkedSwitchThumbStandsOutFromItsTrack() {
        for (accent in ZenAccent.entries) for (dark in listOf(true, false)) {
            val c = if (dark) accent.dark else accent.light
            for (track in accentFill(c.primary, dark)) for (thumb in switchThumb(true, dark, c.onPrimary))
                assertTrue("$accent dark=$dark ${ratio(thumb, track)}", ratio(thumb, track) >= 3f)
        }
    }

    /** The chosen segment is told apart without a line: readable labels, a visible tile-to-track step and a heavier weight. */
    @Test fun chosenSegmentStandsOutWithoutALine() {
        for ((chrome, scheme) in listOf(ZenDarkChrome to ZenDarkColors, ZenLightChrome to ZenLightColors)) {
            val s = chrome.surfaces
            val track = s.well.compositeOver(chrome.ground[1])
            val tile = listOf(s.raisedTop, s.raisedLow)
            val mode = "light=${chrome.ground[1]}"
            tile.forEach { check("chosen label $mode", scheme.onSurface, it) }
            check("other label $mode", scheme.onSurfaceVariant, track)
            assertTrue("tile vs track $mode ${ratio(s.raisedLow, track)}", ratio(s.raisedLow, track) >= 1.2f)
        }
        assertTrue(segmentWeight(true).weight > segmentWeight(false).weight)
        assertTrue(!File("src/main/java/app/zen/browser/ui/theme/ZenControls.kt").readText().contains("zenRaised(shape).selectionRing("))
    }

    /** Glass content is only recorded while a glass surface draws from it. */
    @Test fun glassSourceRecordsOnlyWhileUsed() {
        val source = File("src/main/java/app/zen/browser/ui/theme/ZenSurface.kt").readText()
        assertTrue(source.substringAfter("fun Modifier.glassSource").substringBefore("fun Modifier.zenGlass").contains("source.users == 0"))
        assertTrue(source.substringAfter("fun Modifier.zenGlass").contains("source.users++"))
    }

    private fun screens(vararg except: String) = File("src/main/java/app/zen/browser/ui").walk()
        .filter { it.extension == "kt" && it.name !in except }

    private fun lines(files: Sequence<File>, pattern: String) = files.flatMap { file ->
        file.readLines().filter { Regex(pattern).containsMatchIn(it) }.map { "${file.name}: ${it.trim()}" }
    }.toList()

    /** Owner rule (2026-12-22): outlines only through selectionRing. The colour picker's swatches come from web pages. */
    @Test fun noScreenDrawsItsOwnOutline() = assertEquals(
        emptyList<String>(),
        lines(screens("ZenControls.kt", "PagePromptUi.kt"), """\.border\(|BorderStroke\(|OutlinedButton\(|OutlinedTextField\("""),
    )

    /** Sheets keep Material's handle slot, which holds the TalkBack actions, and menus share one style. */
    @Test fun sheetsAndMenusUseTheSharedOnes() {
        assertEquals(emptyList<String>(), lines(screens("ZenControls.kt"), """ModalBottomSheet\(|[^a-zA-Z]DropdownMenu\(|[^a-zA-Z]SnackbarHost\("""))
        assertEquals(emptyList<String>(), lines(screens(), """dragHandle = null"""))
    }

    /** What sits on glass must take the touch, or a row scrolled under a bar reacts to it. */
    @Test fun glassAndSheetsTakeTouches() {
        val source = File("src/main/java/app/zen/browser/ui/theme/ZenSurface.kt").readText()
        assertTrue(source.substringAfter("fun Modifier.zenGlass").contains("pointerInput(Unit)"))
        // Prompts such as "Translate this page?" float over a live page.
        assertTrue(source.substringAfter("fun Modifier.zenSheet").substringBefore("fun Modifier.zenWell").contains("pointerInput(Unit)"))
        // The toolbar and the tablet tab strip lie over the page in full-screen browsing.
        val main = File("src/main/java/app/zen/browser/ui/main/MainActivity.kt").readText()
        assertTrue(main.contains("Column(chromeInsets.pointerInput(Unit) {})"))
        assertTrue(main.contains("Modifier.pointerInput(Unit) {}.background(barStrip)"))
    }

    /** Private pages take their colours from the mode theme, and each tray mode records its own glass. */
    @Test fun privateSurfacesStayPrivate() {
        val main = "src/main/java/app/zen/browser/ui/main"
        assertTrue(Regex("""BrowserModeTheme\(isPrivate\) \{ when \{\s+session == null -> NewTabPage""").containsMatchIn(File("$main/MainActivity.kt").readText()))
        assertTrue(File("$main/TabTray.kt").readText().contains("key(privateMode) { rememberGlassSource() }"))
    }

    /** A dark-to-light switch resets the bar icons, so the private override must run again with it. */
    @Test fun barIconsFollowTheAppTheme() = assertTrue(
        File("src/main/java/app/zen/browser/ui/theme/ZenTheme.kt").readText().contains("LaunchedEffect(view, darkIcons, baseChrome)"),
    )

    /** Full-screen browsing paints behind the system bars; private bar icons are light, so that paint must be private too. */
    @Test fun privateStripsBehindTheSystemBarsArePrivate() {
        val source = File("src/main/java/app/zen/browser/ui/main/MainActivity.kt").readText()
        assertEquals(2, Regex("""background\(barStrip\)\.windowInsetsPadding""").findAll(source).count())
        assertTrue(source.contains("if (isPrivate) ZenPrivateColorScheme.background else colors.background"))
        check("private bar icons", Color.White, ZenPrivateColorScheme.background)
    }

    /** In landscape a camera cutout or side navigation bar must not cover the settings header or page. */
    @Test fun settingsKeepClearOfTheSides() = assertEquals(
        2, Regex("""safeDrawing\.only\(WindowInsetsSides\.Horizontal""")
            .findAll(File("src/main/java/app/zen/browser/ui/settings/SettingsActivity.kt").readText()).count(),
    )

    @Test fun menuButtonsGetRoomForTheirNames() {
        assertEquals(4, menuActionColumns(360, 1f))
        assertEquals(2, menuActionColumns(360, 1.3f))
        assertEquals(2, menuActionColumns(300, 1f))
    }

    /** The full-screen switch must say how to get the address bar back. */
    @Test fun fullscreenKeepsItsHelp() = assertTrue(
        File("src/main/java/app/zen/browser/ui/settings/SettingsActivity.kt").readText().contains("R.string.fullscreen_browsing_summary"),
    )

    /** Facts that cost the user something stay on the screen, not behind an (i). */
    @Test fun warningsStayVisible() {
        val ui = "src/main/java/app/zen/browser/ui/settings"
        assertTrue(File("$ui/ImportFirefoxActivity.kt").readText().contains("Text(\"Folders are flattened."))
        assertTrue(File("$ui/SettingsActivity.kt").readText().contains("Note(\"Old tabs close as soon as you choose"))
        assertTrue(!File("src/main/java/app/zen/browser/ui/main/BrowserViewport.kt").readText().contains("cookies are not kept"))
    }
}
