/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.prefs

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Minimum length is a product decision (audit S1): kept at 4, so a short digits-only passcode is weak whatever the hash.
 * The hash only has to resist someone who has read the settings file.
 */
fun isValidPasscode(p: String): Boolean = p.trim().length >= 4

/** PBKDF2-HMAC-SHA256 rounds for new hashes. Stored with each hash, so it can be raised later (upgrade on next unlock). */
const val PASSCODE_ITERATIONS = 100_000
private const val PBKDF2_PREFIX = "pbkdf2-sha256"
private const val SALT_BYTES = 16
private const val HASH_BYTES = 32

/** New format: `pbkdf2-sha256$<iterations>$<salt hex>$<hash hex>`, random salt per hash. */
fun hashPasscode(passcode: String, iterations: Int = PASSCODE_ITERATIONS): String {
    val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
    val hash = pbkdf2(salt, passcode.trim(), iterations)
    return listOf(PBKDF2_PREFIX, iterations, salt.passcodeHex(), hash.passcodeHex()).joinToString("$")
}

/** Accepts the new format and the legacy `<salt hex>:<sha-256 hex>` one (one SHA-256 pass, pre-0.7). */
fun passcodeMatches(input: String, stored: String): Boolean {
    val pbkdf2 = parsePbkdf2(stored)
    if (pbkdf2 != null) {
        return MessageDigest.isEqual(pbkdf2.hash, pbkdf2(pbkdf2.salt, input.trim(), pbkdf2.iterations))
    }
    val parts = stored.split(':')
    if (parts.size != 2) return false
    val salt = decodePasscodeHex(parts[0], SALT_BYTES) ?: return false
    val expected = decodePasscodeHex(parts[1], HASH_BYTES) ?: return false
    return MessageDigest.isEqual(expected, legacyDigest(salt, input.trim()))
}

/** True for a legacy hash or one with fewer rounds than now: re-hash it after the next successful unlock. */
fun passcodeNeedsUpgrade(stored: String): Boolean {
    val pbkdf2 = parsePbkdf2(stored)
    return if (pbkdf2 != null) pbkdf2.iterations < PASSCODE_ITERATIONS else stored.split(':').size == 2
}

private class Pbkdf2Hash(val iterations: Int, val salt: ByteArray, val hash: ByteArray)

private fun parsePbkdf2(stored: String): Pbkdf2Hash? {
    val parts = stored.split('$')
    if (parts.size != 4 || parts[0] != PBKDF2_PREFIX) return null
    val iterations = parts[1].toIntOrNull()?.takeIf { it in 1..10_000_000 } ?: return null
    val salt = decodePasscodeHex(parts[2], SALT_BYTES) ?: return null
    val hash = decodePasscodeHex(parts[3], HASH_BYTES) ?: return null
    return Pbkdf2Hash(iterations, salt, hash)
}

private fun pbkdf2(salt: ByteArray, passcode: String, iterations: Int): ByteArray =
    SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        .generateSecret(PBEKeySpec(passcode.toCharArray(), salt, iterations, HASH_BYTES * 8)).encoded

private fun legacyDigest(salt: ByteArray, passcode: String): ByteArray =
    MessageDigest.getInstance("SHA-256").run {
        update(salt)
        digest(passcode.toByteArray(Charsets.UTF_8))
    }

private fun ByteArray.passcodeHex(): String = joinToString("") { "%02x".format(it.toInt() and 0xff) }

private fun decodePasscodeHex(value: String, bytes: Int): ByteArray? {
    if (value.length != bytes * 2 || !value.matches(Regex("[0-9a-fA-F]+"))) return null
    return ByteArray(bytes) { index -> value.substring(index * 2, index * 2 + 2).toInt(16).toByte() }
}
