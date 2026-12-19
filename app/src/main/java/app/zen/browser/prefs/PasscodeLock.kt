/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.prefs

/**
 * Stand-in for the stored passcode when the settings file could not be read. It is not empty (so the lock counts as on)
 * and not a valid "salt:hash" pair (so [passcodeMatches] never accepts anything): the lock fails closed (audit S2).
 * If the read failed only briefly and no passcode exists, private tabs stay hidden until the next app start.
 */
const val PASSCODE_UNREADABLE = "unreadable"

/** The stored passcode hash, `""` when none is set, or [PASSCODE_UNREADABLE] when the read failed. */
suspend fun PreferencesRepository.readPasscodeFailClosed(): String =
    getOrNull(PrefKeys.PRIVATE_TABS_PASSCODE, "") ?: PASSCODE_UNREADABLE
