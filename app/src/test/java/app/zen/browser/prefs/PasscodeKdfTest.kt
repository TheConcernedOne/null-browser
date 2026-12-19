/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.prefs

import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Audit S1: PBKDF2 hashes, with the old single-SHA-256 hashes still accepted and flagged for upgrade. */
class PasscodeKdfTest {
    private fun legacyHash(passcode: String): String {
        val salt = ByteArray(16) { (it * 7 + 1).toByte() }
        val digest = MessageDigest.getInstance("SHA-256").digest(salt + passcode.toByteArray(Charsets.UTF_8))
        fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it.toInt() and 0xff) }
        return "${hex(salt)}:${hex(digest)}"
    }

    @Test fun legacyHashesStillUnlockAndAreFlaggedForUpgrade() {
        val stored = legacyHash("old word")
        assertTrue(passcodeMatches("old word", stored))
        assertTrue(passcodeMatches("  old word ", stored))
        assertFalse(passcodeMatches("new word", stored))
        assertTrue(passcodeNeedsUpgrade(stored))
    }

    @Test fun upgradedHashKeepsTheSamePasscodeAndNeedsNoFurtherUpgrade() {
        val upgraded = hashPasscode("old word")
        assertTrue(passcodeMatches("old word", upgraded))
        assertFalse(passcodeMatches("new word", upgraded))
        assertFalse(passcodeNeedsUpgrade(upgraded))
    }

    @Test fun fewerRoundsThanNowAreFlaggedAndStillVerify() {
        val weak = hashPasscode("word", iterations = 1_000)
        assertTrue(weak.startsWith("pbkdf2-sha256$1000$"))
        assertTrue(passcodeMatches("word", weak))
        assertTrue(passcodeNeedsUpgrade(weak))
    }

    @Test fun tamperedIterationCountDoesNotMatch() {
        val stored = hashPasscode("word", iterations = 1_000)
        assertFalse(passcodeMatches("word", stored.replace("$1000$", "$1001$")))
    }

    @Test fun malformedPbkdf2ValuesNeverMatchOrUpgrade() {
        val salt = "00".repeat(16)
        val hash = "00".repeat(32)
        listOf("", "pbkdf2-sha256", "pbkdf2-sha256$100000$$salt", "pbkdf2-sha256$0$$salt$$hash", "pbkdf2-sha256\$x\$$salt\$$hash",
            "pbkdf2-sha256$100000$00$$hash", "pbkdf2-sha256$100000$$salt$00", "other$100000$$salt$$hash",
            "pbkdf2-sha256$100000$$salt$$hash\$extra", "unreadable").forEach { stored -> // "unreadable": the stand-in for an unreadable settings file
            assertFalse(stored, passcodeMatches("word", stored))
            assertFalse(stored, passcodeMatches("", stored))
            assertFalse(stored, passcodeNeedsUpgrade(stored))
        }
    }

    @Test fun minimumLengthStaysFour() {
        assertTrue(isValidPasscode("1234"))
        assertFalse(isValidPasscode("123"))
        assertEquals(100_000, PASSCODE_ITERATIONS)
    }
}
