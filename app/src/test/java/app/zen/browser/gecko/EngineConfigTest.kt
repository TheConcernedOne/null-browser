/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import org.junit.Assert.assertEquals
import org.junit.Test
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntimeSettings

/** Settings must reach the engine as the values the UI promises. */
class EngineConfigTest {

    @Test
    fun defaultsKeepShippedBehaviour() {
        val config = EngineConfig()
        assertEquals(ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY, config.cookieBehavior)
        assertEquals(ContentBlocking.AntiTracking.STRICT, config.antiTracking)
        assertEquals(ContentBlocking.EtpLevel.STRICT, config.etpLevel)
        assertEquals(GeckoRuntimeSettings.ALLOW_ALL, config.insecureConnections)
        // Zen is dark unless light colours are turned on in Settings > Appearance > Theme.
        assertEquals(GeckoRuntimeSettings.COLOR_SCHEME_DARK, config.colorScheme)
    }

    @Test
    fun choicesMapToEngineConstants() {
        val config = EngineConfig(
            tracking = TrackingProtection.STANDARD,
            cookies = CookiePolicy.ISOLATE,
            httpsOnly = true,
            theme = "dark",
        )
        assertEquals(ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS, config.cookieBehavior)
        assertEquals(ContentBlocking.AntiTracking.DEFAULT, config.antiTracking)
        assertEquals(ContentBlocking.EtpLevel.DEFAULT, config.etpLevel)
        assertEquals(GeckoRuntimeSettings.HTTPS_ONLY, config.insecureConnections)
        assertEquals(GeckoRuntimeSettings.COLOR_SCHEME_DARK, config.colorScheme)
        assertEquals(GeckoRuntimeSettings.COLOR_SCHEME_LIGHT, EngineConfig(theme = "light").colorScheme)
    }

    @Test
    fun fontScaleIsClamped() {
        assertEquals(0.5f, EngineConfig(fontScalePercent = 10).fontSizeFactor, 0.0001f)
        assertEquals(1.3f, EngineConfig(fontScalePercent = 130).fontSizeFactor, 0.0001f)
        assertEquals(2.0f, EngineConfig(fontScalePercent = 900).fontSizeFactor, 0.0001f)
    }

    @Test
    fun unknownPrefValuesFallBackToDefaults() {
        assertEquals(TrackingProtection.DEFAULT, TrackingProtection.fromPref("bogus"))
        assertEquals(TrackingProtection.DEFAULT, TrackingProtection.fromPref(null))
        assertEquals(CookiePolicy.DEFAULT, CookiePolicy.fromPref("allow_all"))
    }
}
