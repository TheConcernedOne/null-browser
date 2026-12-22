/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.updates

import app.zen.browser.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Every place that names the release must match `releaseTag`. Unit tests run with `app/` as the working directory. */
class ReleaseVersionTest {
    private val tag = BuildConfig.RELEASE_TAG

    private fun assertContains(path: String, expected: String) =
        assertTrue("$path must contain \"$expected\"", File("../$path").readText().contains(expected))

    @Test fun installInstructionsNameThisApk() {
        assertContains("README.md", "pocket-zen-$tag.apk")
        assertContains("website/index.html", "pocket-zen-$tag.apk")
        assertContains("docs/release-notes-template.md", "pocket-zen-<vX.Y.Z>.apk")
    }

    @Test fun websiteNamesNoOtherVersion() {
        val found = Regex("""\bv\d+\.\d+\.\d+""").findAll(File("../website/index.html").readText()).map { it.value }.toSet()
        assertEquals(setOf(tag), found)
    }

    @Test fun releaseChipShowsThisVersion() {
        assertContains("README.md", "Latest release: $tag")
        for (theme in listOf("dark", "light")) {
            assertContains("docs/readme/chip-release-$theme.svg", "aria-label=\"Latest release: $tag\"")
            assertContains("docs/readme/chip-release-$theme.svg", ">$tag</tspan>")
        }
    }

    @Test fun privacyNoticeCoversThisVersion() = assertContains("PRIVACY.md", "version ${tag.removePrefix("v")} ")

    @Test fun bundledPrivacyNoticeMatchesTheRepository() =
        assertEquals(File("../PRIVACY.md").readText(), File("src/main/assets/legal/PRIVACY.md").readText())

    @Test fun stateNamesThisVersion() = assertContains("orchestration/STATE.md", "releaseTag = \"$tag\"")
}
