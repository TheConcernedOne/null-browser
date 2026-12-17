/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The config file GeckoView reads at start-up must turn off pdf.js GPU canvases (BUG-014). */
class GeckoPrefsTest {

    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun writesConfigThatDisablesPdfJsHardwareCanvases() {
        val path = GeckoPrefs.writeConfig(tmp.root)
        val text = File(path).readText()
        assertTrue(text.startsWith("prefs:\n"))
        assertTrue(text.contains("  pdfjs.enableHWA: false\n"))
    }

    @Test
    fun writesConfigThatTurnsOffFission() {
        val text = File(GeckoPrefs.writeConfig(tmp.root)).readText()
        assertTrue(text.contains("  fission.autostart: false\n"))
    }

    @Test
    fun loginCandidatesAreFilteredByExactOriginWithoutDisablingCapture() {
        val text = File(GeckoPrefs.writeConfig(tmp.root)).readText()
        assertTrue(text.contains("  signon.rememberSignons: true\n"))
        assertTrue(text.contains("  signon.schemeUpgrades: false\n"))
        assertTrue(text.contains("  signon.includeOtherSubdomainsInLookup: false\n"))
    }

    @Test
    fun overwritesAnOlderConfig() {
        File(tmp.root, "geckoview-config.yaml").writeText("prefs:\n  something.else: true\n")
        val path = GeckoPrefs.writeConfig(tmp.root)
        assertEquals(GeckoPrefs.CONFIG_YAML, File(path).readText())
    }
}
