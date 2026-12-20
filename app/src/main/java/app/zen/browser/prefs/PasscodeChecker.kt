/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.prefs

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Runs the slow passcode check (PBKDF2) off the caller's thread and remembers the answer for the last text, so the
 * suggestions (after a short typing pause) and the Go that follows share one KDF run. [matches] suspends until the
 * answer is known; callers must not treat the typed text as ordinary input before it returns.
 */
class PasscodeChecker(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val verify: (input: String, stored: String) -> Boolean = ::passcodeMatches,
) {
    private class Check(val stored: String, val input: String, val matches: Boolean)
    @Volatile private var last: Check? = null

    suspend fun matches(input: String, stored: String): Boolean {
        if (!isValidPasscode(input)) return false // too short to be the passcode: skip the KDF
        last?.takeIf { it.stored == stored && it.input == input }?.let { return it.matches }
        // Cache inside the worker so a caller that gives up (new keystroke) still leaves the answer for the next one.
        return withContext(dispatcher) { verify(input, stored).also { last = Check(stored, input, it) } }
    }
}
