/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.passwords

import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordGeneratorTest {
    private val format = Regex("[A-HJ-NP-Za-km-np-z2-9]{4}(-[A-HJ-NP-Za-km-np-z2-9]{4}){3}")
    private val seeded = Random(42)

    @Test fun formatIsFourGroupsOfFourWithNoLookAlikes() = repeat(2_000) {
        val password = PasswordGenerator.generate(seeded)
        assertEquals(19, password.length)
        assertTrue(password, format.matches(password))
        assertTrue(password.none { it in "IlOo01" })
    }

    @Test fun everyPasswordHasUpperLowerAndDigit() = repeat(5_000) {
        val password = PasswordGenerator.generate(seeded)
        assertTrue(password, password.any { it.isUpperCase() })
        assertTrue(password, password.any { it.isLowerCase() })
        assertTrue(password, password.any { it.isDigit() })
    }

    @Test fun charactersAreSpreadAcrossTheWholeAlphabet() {
        val counts = HashMap<Char, Int>()
        repeat(4_000) { PasswordGenerator.generate(seeded).filter { it != '-' }.forEach { c -> counts.merge(c, 1, Int::plus) } }
        assertEquals(56, counts.size)
        // 64,000 draws over 56 symbols: about 1,143 each; a modulo bias or a skewed class would leave this range.
        assertTrue(counts.toString(), counts.values.all { it in 950..1_350 })
    }

    @Test fun twoPasswordsDiffer() = assertNotEquals(PasswordGenerator.generate(), PasswordGenerator.generate())

    @Test fun talkBackReadsEveryCharacterAndHyphensAsDash() =
        assertEquals("a B 2 c dash d E 3 f", PasswordGenerator.speakable("aB2c-dE3f"))
}
