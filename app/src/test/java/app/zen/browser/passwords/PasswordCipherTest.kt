/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.passwords

import java.util.Base64
import javax.crypto.KeyGenerator
import org.junit.Assert.*
import org.junit.Test

class PasswordCipherTest {
    private fun generateKey() = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test fun roundTripHandlesUnicodeAndEmptyPasswordsWithFreshIvs() {
        val key = generateKey()
        val cipher = PasswordCipher { key }
        listOf("", "SuperSecretPassword!", "päss🔑\nword").forEach { password ->
            val encrypted = cipher.encrypt(password, "row-binding")
            assertEquals(password, cipher.decrypt(encrypted, "row-binding"))
            assertNotEquals(encrypted, cipher.encrypt(password, "row-binding"))
            assertTrue(Base64.getDecoder().decode(encrypted).size >= 28)
        }
    }

    @Test fun replacedKeyWrongRowTamperingAndMalformedDataAreUnavailable() {
        val key = generateKey()
        val cipher = PasswordCipher { key }
        val encrypted = cipher.encrypt("secret", "origin-and-guid")
        assertNull(PasswordCipher { generateKey() }.decrypt(encrypted, "origin-and-guid"))
        assertNull(cipher.decrypt(encrypted, "different-row"))
        val bytes = Base64.getDecoder().decode(encrypted).also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
        assertNull(cipher.decrypt(Base64.getEncoder().encodeToString(bytes), "origin-and-guid"))
        assertNull(cipher.decrypt("not base64!", "origin-and-guid"))
        assertNull(cipher.decrypt("", "origin-and-guid"))
        assertNull(PasswordCipher { error("Keystore unavailable") }.decrypt(encrypted, "origin-and-guid"))
    }
}
