/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.prefs

import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import org.junit.Assert.*
import org.junit.Test

class PrivatePasscodeTest {
    @Test fun hashRoundTripSupportsWordsDigitsAndSymbols() {
        listOf("keyword", "1234", "a!2?", "密碼🔐").forEach { passcode ->
            val stored = hashPasscode(passcode)
            assertTrue(stored.matches(Regex("pbkdf2-sha256\\$100000\\$[0-9a-f]{32}\\$[0-9a-f]{64}")))
            assertTrue(passcodeMatches(passcode, stored))
            assertFalse(passcodeMatches("wrong", stored))
            assertFalse(passcodeMatches(passcode.uppercase() + "!", stored))
        }
    }

    @Test fun hashIsPbkdf2OverTheSaltAndUtf8Passcode() {
        val stored = hashPasscode("café!")
        val parts = stored.split('$')
        val salt = parts[2].chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val expected = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec("café!".toCharArray(), salt, PASSCODE_ITERATIONS, 256)).encoded
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        assertEquals(expected, parts[3])
    }

    @Test fun trimsPasscodeWhenHashingAndMatching() {
        val stored = hashPasscode("  word  ")
        assertTrue(passcodeMatches("word", stored))
        assertTrue(passcodeMatches("\t word \n", stored))
        assertFalse(passcodeMatches("wo rd", stored))
    }

    @Test fun blankAndMalformedStoredValuesNeverMatch() {
        val salt = "00".repeat(16)
        val digest = "00".repeat(32)
        listOf("", " ", "word", ":", "$salt:", ":$digest", "$salt:$digest:extra",
            "00:$digest", "$salt:00", "${"gg".repeat(16)}:$digest", "$salt:${"zz".repeat(32)}",
            " $salt:$digest", "$salt:$digest ").forEach { stored ->
            assertFalse(stored, passcodeMatches("word", stored))
            assertFalse(stored, passcodeMatches("", stored))
        }
    }

    @Test fun samePasscodeGetsDifferentSalts() {
        val first = hashPasscode("word")
        val second = hashPasscode("word")
        assertNotEquals(first.split('$')[2], second.split('$')[2])
        assertNotEquals(first, second)
        assertTrue(passcodeMatches("word", first))
        assertTrue(passcodeMatches("word", second))
    }

    @Test fun unreadablePlaceholderKeepsTheLockOnAndNeverMatches() {
        assertTrue(PASSCODE_UNREADABLE.isNotEmpty())
        listOf("", "unreadable", "1234", "0000").forEach { assertFalse(it, passcodeMatches(it, PASSCODE_UNREADABLE)) }
    }

    @Test fun validatesTrimmedLength() {
        listOf("", "  ", "123", " abc ").forEach { assertFalse(isValidPasscode(it)) }
        listOf("1234", " word ", "a!2?", "longer passcode").forEach { assertTrue(isValidPasscode(it)) }
    }
}
