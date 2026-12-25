/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.passwords

import java.security.SecureRandom
import java.util.Random

/**
 * The text of a suggested password: 16 characters in four groups of four joined by hyphens (19 in all), from 48 letters
 * (no I, l, O, o) and 8 digits (no 0, 1), about 93 bits. Never logged, never saved in instance state.
 */
object PasswordGenerator {
    private const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val LOWER = "abcdefghijkmnpqrstuvwxyz"
    private const val DIGITS = "23456789"
    private const val ALPHABET = UPPER + LOWER + DIGITS
    private const val GROUPS = 4
    private const val GROUP_SIZE = 4

    private val secure = SecureRandom()

    /**
     * Every character is drawn uniformly (nextInt(bound) has no modulo bias). A draw that lacks an upper-case letter, a
     * lower-case letter or a digit is thrown away whole, so the result stays uniform among those that qualify.
     */
    fun generate(random: Random = secure): String {
        while (true) {
            val chars = CharArray(GROUPS * GROUP_SIZE) { ALPHABET[random.nextInt(ALPHABET.length)] }
            if (chars.any { it in UPPER } && chars.any { it in LOWER } && chars.any { it in DIGITS }) {
                return chars.concatToString().chunked(GROUP_SIZE).joinToString("-")
            }
        }
    }

    /** What TalkBack reads: every character on its own, hyphens as "dash". */
    fun speakable(password: String): String = password.map { if (it == '-') "dash" else it.toString() }.joinToString(" ")
}
