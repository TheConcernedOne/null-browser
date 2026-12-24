/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.prefs

/** Settings > Appearance > Toolbar. */
enum class ToolbarMode(val pref: String) {
    ALWAYS("always"), SCROLL("scroll"), COMPACT("compact");

    companion object {
        fun fromPref(value: String?) = entries.firstOrNull { it.pref == value } ?: SCROLL
    }
}

/** Compact hides the bars; TalkBack users always keep them (the stored choice is not changed). */
fun effectiveToolbarMode(mode: ToolbarMode, touchExploration: Boolean): ToolbarMode =
    if (mode == ToolbarMode.COMPACT && touchExploration) ToolbarMode.ALWAYS else mode

/**
 * The mode that keeps an existing user's behaviour, or null to write nothing (a fresh install gets the default).
 * [hide] and [full] are the old switches, null when never stored (their old default was on).
 */
fun decideToolbarMode(onboardingDone: Boolean, hide: Boolean?, full: Boolean?): ToolbarMode? = when {
    !onboardingDone && hide == null && full == null -> null
    full != false -> ToolbarMode.COMPACT
    hide != false -> ToolbarMode.SCROLL
    else -> ToolbarMode.ALWAYS
}

/** Runs once, before the first frame. The old keys stay in storage so a downgrade keeps working. */
suspend fun migrateToolbarMode(prefs: PreferencesRepository) {
    if (prefs.get(PrefKeys.TOOLBAR_MODE_MIGRATED, false)) return
    // The store has no "is set" call: two reads with opposite defaults differ only when the key is absent.
    suspend fun stored(key: String): Boolean? =
        prefs.get(key, true).let { if (it == prefs.get(key, false)) it else null }
    val alreadyChosen = prefs.get(PrefKeys.TOOLBAR_MODE, "").isNotEmpty()
    if (!alreadyChosen) {
        decideToolbarMode(
            prefs.get(PrefKeys.ONBOARDING_DONE, false),
            stored(PrefKeys.HIDE_TOOLBAR_WHILE_SCROLLING),
            stored(PrefKeys.FULLSCREEN_BROWSING),
        )?.let { prefs.update(PrefKeys.TOOLBAR_MODE, it.pref) }
    }
    prefs.update(PrefKeys.TOOLBAR_MODE_MIGRATED, true)
}
