/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import java.io.File

/**
 * Gecko preferences that GeckoView has no setter for. GeckoView reads them at start-up from the config file
 * named by `GeckoRuntimeSettings.Builder.configFilePath`, in release builds too.
 */
internal object GeckoPrefs {
    /**
     * pdf.js page canvases drawn on the GPU are lost while the app is in the background and pdf.js never redraws
     * them, so a PDF stays black after the user returns (BUG-014). Drawn on the CPU they survive.
     */
    /**
     * `fission.autostart: false` (user's choice, DECISIONS 2026-12-17): all sites share content processes instead of one
     * process per site. A new-tab search then needs at most one process start instead of two: 0.3-1.0 s instead of ~1.0 s
     * on the Xiaomi (BUG-023). Trade-off: no site isolation between pages in the same content process.
     */
    // Keep capture enabled even with Save passwords off: our prompt delegate enforces that preference,
    // while existing logins must still fill. Gecko filters eTLD+1 candidates by exact scheme/host/port.
    const val CONFIG_YAML = "prefs:\n  pdfjs.enableHWA: false\n  fission.autostart: false\n" +
        "  signon.rememberSignons: true\n  signon.schemeUpgrades: false\n" +
        "  signon.includeOtherSubdomainsInLookup: false\n"

    /** Writes the config file into [dir] and returns its path. */
    fun writeConfig(dir: File): String =
        File(dir, "geckoview-config.yaml").apply { writeText(CONFIG_YAML) }.absolutePath
}
