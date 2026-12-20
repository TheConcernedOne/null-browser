/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.prefs

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PasscodeCheckerTest {
    @Test fun `answer is not known until the worker dispatcher runs the hash`() = runTest {
        var calls = 0
        val checker = PasscodeChecker(StandardTestDispatcher(testScheduler)) { _, _ -> calls++; true }
        val answer = async(start = CoroutineStart.UNDISPATCHED) { checker.matches("secret", "stored") }
        assertFalse("caller must wait, not hash inline", answer.isCompleted)
        assertEquals(0, calls)
        advanceUntilIdle()
        assertTrue(answer.await())
        assertEquals(1, calls)
    }

    @Test fun `too short input skips the hash`() = runTest {
        var calls = 0
        val checker = PasscodeChecker(StandardTestDispatcher(testScheduler)) { _, _ -> calls++; true }
        assertFalse(checker.matches("abc", "stored"))
        assertFalse(checker.matches("  ab ", "stored"))
        assertEquals(0, calls)
    }

    @Test fun `same text is hashed once, a changed stored hash or text is checked again`() = runTest {
        var calls = 0
        val checker = PasscodeChecker(StandardTestDispatcher(testScheduler)) { input, _ -> calls++; input == "secret" }
        suspend fun ask(input: String, stored: String): Boolean {
            val answer = async { checker.matches(input, stored) }
            advanceUntilIdle()
            return answer.await()
        }
        assertTrue(ask("secret", "a"))
        assertTrue(ask("secret", "a"))
        assertEquals(1, calls)
        assertTrue(ask("secret", "b")) // the stored hash changed
        assertFalse(ask("secrex", "b")) // new text
        assertEquals(3, calls)
    }

    @Test fun `cancelled check leaves no wrong answer cached`() = runTest {
        var calls = 0
        val checker = PasscodeChecker(StandardTestDispatcher(testScheduler)) { input, _ -> calls++; input == "secret" }
        val job = launch(start = CoroutineStart.UNDISPATCHED) { checker.matches("secret", "stored") }
        job.cancel()
        advanceUntilIdle()
        val answer = async { checker.matches("secret", "stored") }
        advanceUntilIdle()
        assertTrue(answer.await())
        assertTrue(calls <= 2)
    }

    @Test fun `default verifier accepts the right passcode and rejects others`() = runTest {
        val stored = hashPasscode("open sesame", iterations = 1000)
        val checker = PasscodeChecker(StandardTestDispatcher(testScheduler))
        val right = async { checker.matches("open sesame", stored) }
        val wrong = async { checker.matches("open sesamf", stored) }
        advanceUntilIdle()
        assertTrue(right.await())
        assertFalse(wrong.await())
    }

    @Test fun `empty stored passcode never matches`() = runTest {
        val checker = PasscodeChecker(StandardTestDispatcher(testScheduler))
        val answer = async { checker.matches("anything", "") }
        advanceUntilIdle()
        assertFalse(answer.await())
    }
}
