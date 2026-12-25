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

/**
 * The one way to store a passcode ([hash], or `""` to turn it off). The first one leaves private tabs ordinary: "Lock all
 * private tabs" is on by default only for people who had a passcode before that switch existed. It is written first, so a
 * passcode never exists with the wrong value.
 */
suspend fun PreferencesRepository.savePasscode(hash: String) {
    if (hash.isNotEmpty() && getOrNull(PrefKeys.PRIVATE_TABS_PASSCODE, "") == "") updateOrThrow(PrefKeys.LOCK_ALL_PRIVATE_TABS, false)
    updateOrThrow(PrefKeys.PRIVATE_TABS_PASSCODE, hash)
}
