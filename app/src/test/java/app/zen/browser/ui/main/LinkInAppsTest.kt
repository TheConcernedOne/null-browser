/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.prefs.OpenLinksInApps
import org.junit.Assert.*
import org.junit.Test

class LinkInAppsTest {
    @Test fun askIsTheDefaultAndAlwaysBypassesTheDialog() {
        assertEquals(OpenLinksInApps.ASK, OpenLinksInApps.fromPref("unknown"))
        assertEquals(AppLinkDecision.Ask, decideAppLink(OpenLinksInApps.ASK, true, true, null, "tel:123"))
        assertEquals(AppLinkDecision.OpenApp, decideAppLink(OpenLinksInApps.ALWAYS, true, true, null, "tel:123"))
    }

    @Test fun everyModeRequiresATapInTheCurrentTab() {
        OpenLinksInApps.entries.forEach { setting ->
            assertEquals(AppLinkDecision.Ignore, decideAppLink(setting, false, true, "https://example.com", null))
            assertEquals(AppLinkDecision.Ignore, decideAppLink(setting, true, false, "https://example.com", null))
        }
    }

    @Test fun neverPrefersTheBrowserFallbackAndOtherwiseUsesHttpsData() {
        assertEquals(AppLinkDecision.LoadWeb("https://example.com/fallback"),
            decideAppLink(OpenLinksInApps.NEVER, true, true, "https://example.com/fallback", "https://example.com/app"))
        assertEquals(AppLinkDecision.LoadWeb("http://example.com/fallback"),
            decideAppLink(OpenLinksInApps.NEVER, true, true, "http://example.com/fallback", "tel:123"))
        assertEquals(AppLinkDecision.LoadWeb("https://example.com/app"),
            decideAppLink(OpenLinksInApps.NEVER, true, true, null, "https://example.com/app"))
    }

    @Test fun neverRejectsNonWebAndMalformedFallbacks() {
        listOf(null, "javascript:alert(1)", "file:///secret", "content://private/data", "https:///missing-host", "not a URL")
            .forEach { fallback ->
                assertEquals(AppLinkDecision.NoWebPage, decideAppLink(OpenLinksInApps.NEVER, true, true, fallback, "tel:123"))
            }
        assertEquals(AppLinkDecision.NoWebPage, decideAppLink(OpenLinksInApps.NEVER, true, true, null, "http://example.com"))
    }

    @Test fun invalidFallbackCanStillUseTheHttpsDataUrl() {
        assertEquals(AppLinkDecision.LoadWeb("HTTPS://example.com/app"),
            decideAppLink(OpenLinksInApps.NEVER, true, true, "javascript:bad", "HTTPS://example.com/app"))
    }
}
