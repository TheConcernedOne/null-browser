/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.importer

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Audit S3: the PLACES copy stops at a cap instead of filling the storage. */
class CopyCappedTest {
    @Test fun copiesEverythingUpToTheCap() {
        val data = ByteArray(200_000) { it.toByte() }
        val out = ByteArrayOutputStream()
        copyCapped(ByteArrayInputStream(data), out, data.size.toLong())
        assertEquals(data.toList(), out.toByteArray().toList())
    }

    @Test fun oneByteOverTheCapFailsWithAClearMessageAndWritesNoMoreThanTheCap() {
        val out = ByteArrayOutputStream()
        val error = assertThrows(ImportFileException::class.java) {
            copyCapped(ByteArrayInputStream(ByteArray(300_000)), out, 299_999)
        }
        assertTrue(error.message!!, error.message!!.startsWith("This file is too large."))
        assertTrue(out.size() <= 299_999)
    }

    @Test fun theRealCapIsHalfAGigabyteAndNamedInTheMessage() {
        assertEquals(512L * 1024 * 1024, MAX_PLACES_BYTES)
        val error = assertThrows(ImportFileException::class.java) {
            copyCapped(ByteArrayInputStream(ByteArray(10)), ByteArrayOutputStream(), 5)
        }
        assertTrue(error.message!!.contains("MB")) // cap printed in whole MB (0 here), real cap prints 512
    }
}
