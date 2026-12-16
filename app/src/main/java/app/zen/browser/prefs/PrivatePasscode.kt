/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.prefs

import java.security.MessageDigest
import java.security.SecureRandom

fun isValidPasscode(p: String): Boolean = p.trim().length >= 4

fun hashPasscode(passcode: String): String {
    val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
    val hash = passcodeDigest(salt, passcode.trim())
    return "${salt.passcodeHex()}:${hash.passcodeHex()}"
}

fun passcodeMatches(input: String, stored: String): Boolean {
    val parts = stored.split(':')
    if (parts.size != 2) return false
    val salt = decodePasscodeHex(parts[0], 16) ?: return false
    val expected = decodePasscodeHex(parts[1], 32) ?: return false
    return MessageDigest.isEqual(expected, passcodeDigest(salt, input.trim()))
}

private fun passcodeDigest(salt: ByteArray, passcode: String): ByteArray =
    MessageDigest.getInstance("SHA-256").run {
        update(salt)
        digest(passcode.toByteArray(Charsets.UTF_8))
    }

private fun ByteArray.passcodeHex(): String = joinToString("") { "%02x".format(it.toInt() and 0xff) }

private fun decodePasscodeHex(value: String, bytes: Int): ByteArray? {
    if (value.length != bytes * 2 || !value.matches(Regex("[0-9a-fA-F]+"))) return null
    return ByteArray(bytes) { index -> value.substring(index * 2, index * 2 + 2).toInt(16).toByte() }
}
