/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.prefs

enum class OpenLinksInApps(val pref: String, val label: String) {
    ASK("ask", "Ask"), ALWAYS("always", "Always"), NEVER("never", "Never");

    companion object {
        fun fromPref(value: String) = entries.firstOrNull { it.pref == value } ?: ASK
    }
}

enum class CloseInactiveTabs(val pref: String, val label: String, val ageMillis: Long?) {
    NEVER("never", "Never", null),
    DAY("day", "After 1 day", 86_400_000L),
    WEEK("week", "After 1 week", 7 * 86_400_000L),
    MONTH("month", "After 1 month", 30 * 86_400_000L);

    companion object {
        fun fromPref(value: String) = entries.firstOrNull { it.pref == value } ?: NEVER
    }
}
