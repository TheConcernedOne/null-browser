/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The legal pages shown in the app are copies of repo files. Gradle runs unit tests with the module directory (`app/`)
 * as the working directory. To fix a failure, copy the root file over its asset copy.
 */
class LegalAssetsTest {
    private fun text(path: String) = File(path).readText().replace("\r\n", "\n")

    private fun assertCopy(root: String, asset: String) =
        assertEquals("app/src/main/assets/legal/$asset must equal $root (copy it over)", text("../$root"), text("src/main/assets/legal/$asset"))

    @Test fun noticeAssetEqualsRootFile() = assertCopy("NOTICE.md", "NOTICE.md")
    @Test fun privacyAssetEqualsRootFile() = assertCopy("PRIVACY.md", "PRIVACY.md")
    @Test fun mplTextEqualsLicenseFile() = assertCopy("LICENSE", "MPL-2.0.txt")

    @Test fun apacheTextIsTheFullLicense() {
        val apache = text("src/main/assets/legal/Apache-2.0.txt")
        assertTrue(apache.contains("TERMS AND CONDITIONS FOR USE, REPRODUCTION, AND DISTRIBUTION"))
        assertTrue(apache.contains("END OF TERMS AND CONDITIONS"))
    }

    @Test fun oflTextIsTheFullLicense() {
        val ofl = text("src/main/assets/legal/OFL-1.1.txt")
        assertTrue(ofl.contains("SIL OPEN FONT LICENSE Version 1.1"))
        assertTrue(ofl.contains("DEFINITIONS"))
        assertTrue(ofl.lines().none { it.endsWith(" ") })
    }

    /** Adding a library to build.gradle.kts without a NOTICE.md row fails here. */
    @Test fun everyShippedLibraryHasANoticeRow() {
        val notice = text("../NOTICE.md")
        val keyword = mapOf(
            "androidx.compose" to "Compose", "androidx" to "AndroidX", "com.google.dagger" to "Dagger",
            "org.jetbrains.kotlinx" to "kotlinx", "com.squareup.okhttp3" to "OkHttp", "com.google.code.gson" to "Gson",
            "io.coil-kt" to "Coil", "org.mozilla.geckoview" to "GeckoView", "com.google.android.material" to "Material Components",
        )
        val special = mapOf("runtime-rxjava3" to "RxJava", "kotlinx-coroutines-play-services" to "Play services")
        val coords = Regex("""^\s*implementation\("([^":]+):([^":]+)""", RegexOption.MULTILINE).findAll(text("build.gradle.kts")).map { it.groupValues }.toList()
        assertTrue("no dependencies found: the pattern needs updating", coords.size > 20)
        for ((_, group, artifact) in coords) {
            val needed = special[artifact] ?: keyword.entries.filter { group == it.key || group.startsWith(it.key + ".") }
                .maxByOrNull { it.key.length }?.value
            assertTrue("$group:$artifact has no keyword mapping in LegalAssetsTest", needed != null)
            assertTrue("NOTICE.md has no row mentioning \"$needed\" (needed for $group:$artifact)", notice.contains(needed!!))
        }
    }
}
