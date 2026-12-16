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
    const val CONFIG_YAML = "prefs:\n  pdfjs.enableHWA: false\n"

    /** Writes the config file into [dir] and returns its path. */
    fun writeConfig(dir: File): String =
        File(dir, "geckoview-config.yaml").apply { writeText(CONFIG_YAML) }.absolutePath
}
