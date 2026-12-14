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
    fun overwritesAnOlderConfig() {
        File(tmp.root, "geckoview-config.yaml").writeText("prefs:\n  something.else: true\n")
        val path = GeckoPrefs.writeConfig(tmp.root)
        assertEquals(GeckoPrefs.CONFIG_YAML, File(path).readText())
    }
}
