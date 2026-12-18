/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import androidx.lifecycle.LiveData
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.prefs.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings

enum class TrackingProtection(val pref: String, val label: String, val summary: String) {
    STANDARD("standard", "Standard", "Blocks known trackers with few site breakages."),
    STRICT("strict", "Strict", "Also blocks tracking content and fingerprinters. Some sites may break.");

    companion object {
        val DEFAULT = STRICT
        fun fromPref(value: String?) = entries.firstOrNull { it.pref == value } ?: DEFAULT
    }
}

enum class CookiePolicy(val pref: String, val label: String, val summary: String) {
    BLOCK_THIRD_PARTY(
        "block_third_party", "Block all third-party cookies",
        "Most private. Sign-in that relies on another site may fail."
    ),
    ISOLATE(
        "isolate", "Isolate third-party cookies",
        "Each site gets its own cookie jar, so trackers can't follow you across sites."
    );

    companion object {
        /** Matches what the app shipped with before cookie settings existed. */
        val DEFAULT = BLOCK_THIRD_PARTY
        fun fromPref(value: String?) = entries.firstOrNull { it.pref == value } ?: DEFAULT
    }
}

/** Everything the engine needs from preferences, read in one place so start-up and live updates agree. */
data class EngineConfig(
    val tracking: TrackingProtection = TrackingProtection.DEFAULT,
    val cookies: CookiePolicy = CookiePolicy.DEFAULT,
    val httpsOnly: Boolean = false,
    val globalPrivacyControl: Boolean = false,
    val fontFollowSystem: Boolean = true,
    val fontScalePercent: Int = 100,
    val forceZoom: Boolean = false,
    val remoteDebugging: Boolean = false,
    val autofillLogins: Boolean = true,
    val offerTranslation: Boolean = true,
    val theme: String = "dark",
) {
    val cookieBehavior: Int
        get() = when (cookies) {
            CookiePolicy.BLOCK_THIRD_PARTY -> ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY
            CookiePolicy.ISOLATE -> ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
        }

    val antiTracking: Int
        get() = when (tracking) {
            TrackingProtection.STANDARD -> ContentBlocking.AntiTracking.DEFAULT
            TrackingProtection.STRICT -> ContentBlocking.AntiTracking.STRICT
        }

    val etpLevel: Int
        get() = when (tracking) {
            TrackingProtection.STANDARD -> ContentBlocking.EtpLevel.DEFAULT
            TrackingProtection.STRICT -> ContentBlocking.EtpLevel.STRICT
        }

    val insecureConnections: Int
        get() = if (httpsOnly) GeckoRuntimeSettings.HTTPS_ONLY else GeckoRuntimeSettings.ALLOW_ALL

    val fontSizeFactor: Float
        get() = fontScalePercent.coerceIn(MIN_FONT_PERCENT, MAX_FONT_PERCENT) / 100f

    val colorScheme: Int
        get() = when (theme) {
            "light" -> GeckoRuntimeSettings.COLOR_SCHEME_LIGHT
            "dark" -> GeckoRuntimeSettings.COLOR_SCHEME_DARK
            else -> GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM
        }

    fun contentBlocking(): ContentBlocking.Settings = ContentBlocking.Settings.Builder()
        .antiTracking(antiTracking)
        .enhancedTrackingProtectionLevel(etpLevel)
        .cookieBehavior(cookieBehavior)
        .cookieBehaviorPrivateMode(cookieBehavior)
        .build()

    /** Start-up settings; the same values are re-applied live by [applyTo]. */
    fun runtimeSettings(configFilePath: String? = null): GeckoRuntimeSettings = GeckoRuntimeSettings.Builder()
        .apply { if (configFilePath != null) configFilePath(configFilePath) }
        .contentBlocking(contentBlocking())
        .preferredColorScheme(colorScheme)
        .allowInsecureConnections(insecureConnections)
        .globalPrivacyControlEnabled(globalPrivacyControl)
        .automaticFontSizeAdjustment(fontFollowSystem)
        .apply { if (!fontFollowSystem) fontSizeFactor(fontSizeFactor) }
        .forceUserScalableEnabled(forceZoom)
        .remoteDebuggingEnabled(remoteDebugging)
        .loginAutofillEnabled(autofillLogins)
        .translationsOfferPopup(offerTranslation)
        .build()

    fun applyTo(runtime: GeckoRuntime) {
        val settings = runtime.settings
        settings.contentBlocking
            .setAntiTracking(antiTracking)
            .setEnhancedTrackingProtectionLevel(etpLevel)
            .setCookieBehavior(cookieBehavior)
            .setCookieBehaviorPrivateMode(cookieBehavior)
        settings.setPreferredColorScheme(colorScheme)
        settings.setAllowInsecureConnections(insecureConnections)
        settings.setGlobalPrivacyControl(globalPrivacyControl)
        settings.setAutomaticFontSizeAdjustment(fontFollowSystem)
        if (!fontFollowSystem) settings.setFontSizeFactor(fontSizeFactor)
        settings.setForceUserScalableEnabled(forceZoom)
        settings.setRemoteDebuggingEnabled(remoteDebugging)
        settings.setLoginAutofillEnabled(autofillLogins)
        settings.setTranslationsOfferPopup(offerTranslation)
    }

    companion object {
        const val MIN_FONT_PERCENT = 50
        const val MAX_FONT_PERCENT = 200

        suspend fun load(prefs: PreferencesRepository) = EngineConfig(
            tracking = TrackingProtection.fromPref(prefs.get(PrefKeys.TRACKING_PROTECTION, TrackingProtection.DEFAULT.pref)),
            cookies = CookiePolicy.fromPref(prefs.get(PrefKeys.COOKIE_POLICY, CookiePolicy.DEFAULT.pref)),
            httpsOnly = prefs.get(PrefKeys.HTTPS_ONLY, false),
            globalPrivacyControl = prefs.get(PrefKeys.GLOBAL_PRIVACY_CONTROL, false),
            fontFollowSystem = prefs.get(PrefKeys.FONT_FOLLOW_SYSTEM, true),
            fontScalePercent = prefs.get(PrefKeys.FONT_SCALE_PERCENT, 100),
            forceZoom = prefs.get(PrefKeys.FORCE_ZOOM, false),
            remoteDebugging = prefs.get(PrefKeys.REMOTE_DEBUGGING, false),
            autofillLogins = prefs.get(PrefKeys.AUTOFILL_LOGINS, true),
            offerTranslation = prefs.get(PrefKeys.OFFER_TRANSLATION, true),
            theme = prefs.get(PrefKeys.THEME, "dark"),
        )
    }
}

/** Keeps the runtime in step with preferences after start-up. */
object EngineSettings {
    private val watchedKeys: List<Pair<String, Any>> = listOf(
        PrefKeys.TRACKING_PROTECTION to TrackingProtection.DEFAULT.pref,
        PrefKeys.COOKIE_POLICY to CookiePolicy.DEFAULT.pref,
        PrefKeys.HTTPS_ONLY to false,
        PrefKeys.GLOBAL_PRIVACY_CONTROL to false,
        PrefKeys.FONT_FOLLOW_SYSTEM to true,
        PrefKeys.FONT_SCALE_PERCENT to 100,
        PrefKeys.FORCE_ZOOM to false,
        PrefKeys.REMOTE_DEBUGGING to false,
        PrefKeys.AUTOFILL_LOGINS to true,
        PrefKeys.OFFER_TRANSLATION to true,
        PrefKeys.THEME to "dark",
    )

    /** Call on the main thread once the runtime exists. Observers live as long as the process. */
    fun observe(runtime: GeckoRuntime, prefs: PreferencesRepository, scope: CoroutineScope) {
        watchedKeys.forEach { (key, default) ->
            val live: LiveData<Any> = prefs.observe(key, default)
            live.observeForever { scope.launch { EngineConfig.load(prefs).applyTo(runtime) } }
        }
    }
}
