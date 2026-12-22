/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.updates

import app.zen.browser.BuildConfig
import org.junit.Assert.*
import org.junit.Test

class ReleasePolicyTest {
    @Test fun versionNameVersionCodeAndReleaseTagShareOneSource() {
        assertEquals(BuildConfig.RELEASE_TAG.removePrefix("v"), BuildConfig.VERSION_NAME)
        assertTrue(BuildConfig.VERSION_CODE > 1)
        assertFalse(isNewerRelease(BuildConfig.RELEASE_TAG, BuildConfig.RELEASE_TAG))
    }

    @Test fun comparesNumericPartsInsteadOfLexicographicOrder() {
        assertTrue(isNewerRelease("v0.6", "v0.5.1"))
        assertTrue(isNewerRelease("0.10", "v0.9"))
        assertTrue(isNewerRelease("v1", "0.99.99"))
        assertTrue(isNewerRelease("v0.5.2", "v0.5.1"))
        assertFalse(isNewerRelease("v0.5.1", "v0.5.1"))
        assertFalse(isNewerRelease("v0.5", "v0.5.1"))
        assertFalse(isNewerRelease("v0.5.0", "0.5"))
        assertFalse(isNewerRelease("0.5", "v0.5.0"))
        assertTrue(isNewerRelease("v99999999999999999999.1", "v1.0"))
    }

    @Test fun malformedTagsCannotProduceAnUpdateNotice() {
        listOf("", "v", "release-2", "v0..6", "v0.6-beta", " v0.6", "-2", "0.6x").forEach {
            assertFalse(it, isNewerRelease(it, "v0.5.1"))
        }
        assertFalse(isNewerRelease("v0.6", "unknown"))
    }

    @Test fun gateCoversDisabledFirstRunFailuresDayBoundaryAndClockRollback() {
        val now = 1_800_000_000_000L
        assertFalse(releaseCheckDue(false, 0, now))
        assertTrue(releaseCheckDue(true, 0, now))
        assertFalse(releaseCheckDue(true, now, now))
        assertFalse(releaseCheckDue(true, now, now + RELEASE_CHECK_INTERVAL_MS - 1))
        assertTrue(releaseCheckDue(true, now, now + RELEASE_CHECK_INTERVAL_MS))
        assertFalse(releaseCheckDue(true, now, now - 1))
        assertFalse(releaseCheckDue(false, now, now + RELEASE_CHECK_INTERVAL_MS))
    }

    @Test fun releaseLinksStayInThisRepositoryOnGitHub() {
        assertTrue(isReleasePage("$RELEASES_PAGE/tag/v0.6"))
        assertTrue(isReleasePage("https://github.com/TheConcernedOne/pocket-zen/releases/tag/v0.7"))
        assertTrue(isReleasePage("https://github.com/TheConcernedOne/zen-android-unofficial/releases/tag/v0.6"))
        assertTrue(isReleasePage("https://github.com/TheConcernedOne/null-browser/releases/tag/v0.6.1"))
        assertFalse(isReleasePage("https://github.com/other/null-browser/releases/tag/v0.6.1"))
        assertFalse(isReleasePage("https://github.com/TheConcernedOne/null-browser-fork/releases/tag/v0.6"))
        assertFalse(isReleasePage("https://github.com/TheConcernedOne/pocket-zen/releases"))
        assertFalse(isReleasePage("https://github.com/TheConcernedOne/pocket-zen-fork/releases/tag/v0.6"))
        assertFalse(isReleasePage("http://github.com/TheConcernedOne/pocket-zen/releases/tag/v0.6"))
        assertFalse(isReleasePage("https://github.com.evil.test/TheConcernedOne/pocket-zen/releases/tag/v0.6"))
        assertFalse(isReleasePage("https://github.com/other/repo/releases/tag/v0.6"))
        assertFalse(isReleasePage("javascript:alert(1)"))
    }
}
