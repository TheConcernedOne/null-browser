/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.importer

import org.junit.Assert.*
import org.junit.Test

class FirefoxLoginsCsvTest {
    private val header = "\"url\",\"username\",\"password\",\"httpRealm\",\"formActionOrigin\",\"guid\",\"timeCreated\",\"timeLastUsed\",\"timePasswordChanged\"\r\n"

    @Test fun quotedCommasDoubledQuotesNewlinesAndFirefoxTimes() {
        val csv = "\uFEFF" + header + "\"HTTPS://Example.com:443/path\",\"ali,ce\",\"first\r\n\"\"quoted\"\",last\",\"\",\"https://EXAMPLE.com/submit\",\"{guid}\",123,456,789\r\n"
        val parsed = FirefoxLoginsCsv.parse(csv.reader())
        assertEquals(0, parsed.invalid)
        val row = parsed.rows.single()
        assertEquals("https://example.com", row.origin)
        assertEquals("ali,ce", row.username)
        assertEquals("first\r\n\"quoted\",last", row.password)
        assertEquals("https://example.com", row.formActionOrigin)
        assertNull(row.httpRealm)
        assertEquals(123L, row.timeCreated)
        assertEquals(456L, row.timeLastUsed)
        assertEquals(789L, row.timePasswordChanged)
    }

    @Test fun missingOptionalColumnsAndEmptyUsernameAreAllowed() {
        val parsed = FirefoxLoginsCsv.parse("url,username,password\nhttps://example.com,,secret".reader(), now = 99)
        val row = parsed.rows.single()
        assertEquals("", row.username)
        assertNull(row.formActionOrigin)
        assertNull(row.httpRealm)
        assertEquals(99L, row.timeCreated)
        assertEquals(0L, row.timeLastUsed)
        assertEquals(99L, row.timePasswordChanged)
    }

    @Test fun httpAuthEmptyActionBecomesNullButFormWildcardStaysEmpty() {
        val parsed = FirefoxLoginsCsv.parse((header +
            "https://example.com,a,secret,Restricted,,g,1,2,3\n" +
            "https://example.com,b,secret,,,g,1,2,3\n").reader())
        assertEquals("Restricted", parsed.rows[0].httpRealm)
        assertNull(parsed.rows[0].formActionOrigin)
        assertEquals("", parsed.rows[1].formActionOrigin)
    }

    @Test fun invalidUrlsActionsDatesPasswordsAndColumnCountsAreSkipped() {
        val parsed = FirefoxLoginsCsv.parse((header +
            "javascript:alert(1),a,secret,,,g,1,2,3\n" +
            "https://example.com,a,secret,,file:///bad,g,1,2,3\n" +
            "https://example.com,a,secret,,,g,broken,2,3\n" +
            "https://example.com,a,,,,g,1,2,3\n" +
            "https://example.com,a\n" +
            "https://example.com,a,secret,,,g,1,2,3\n").reader())
        assertEquals(5, parsed.invalid)
        assertEquals(1, parsed.rows.size)
    }

    @Test fun wrongEmptyAndMalformedFilesFailWithoutReturningPartialRows() {
        listOf("", "name,value\na,b", "url,username,username,password", "url,username,password\nhttps://example.com,a,ok\nhttps://example.com,b,\"unfinished",
            "url,username,password\nhttps://example.com,a,\"secret\"trailing").forEach { csv ->
            assertThrows(ImportFileException::class.java) { FirefoxLoginsCsv.parse(csv.reader()) }
        }
    }
}
