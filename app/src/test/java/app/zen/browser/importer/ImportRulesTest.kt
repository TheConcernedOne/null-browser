/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.importer

import org.junit.Assert.*
import org.junit.Test

class ImportRulesTest {
    @Test fun onlyValidHttpAndHttpsUrlsAreImported() {
        listOf("http://example.com/path?q=1#part", "HTTPS://EXAMPLE.com:443/", "https://example.com:8443/", "http://[::1]/").forEach {
            assertTrue(it, isImportableUrl(it))
        }
        listOf("", "example.com", "https://", "https://example.com:99999/", "https://user:password@example.com/", "https://bad host/",
            "place:folder=1", "javascript:alert(1)", "about:blank", "file:///tmp/a", "moz-extension://id/page", "ftp://example.com/").forEach {
            assertFalse(it, isImportableUrl(it))
        }
    }

    @Test fun duplicateKeyUsesNormalizedOriginsUsernameRealmAndFormAction() {
        val key = LoginImportKey.of("HTTPS://EXAMPLE.com:443/path", "alice", null, "https://EXAMPLE.com/form")
        assertEquals(key, LoginImportKey.of("https://example.com", "alice", "", "https://example.com:443/other"))
        assertNotEquals(key, LoginImportKey.of("http://example.com", "alice", null, "https://example.com"))
        assertNotEquals(key, LoginImportKey.of("https://example.com:8443", "alice", null, "https://example.com"))
        assertNotEquals(key, LoginImportKey.of("https://example.com", "Alice", null, "https://example.com"))
        assertNotEquals(key, LoginImportKey.of("https://example.com", "alice", "Restricted", "https://example.com"))
        assertNotEquals(key, LoginImportKey.of("https://example.com", "alice", null, "https://other.example.com"))
        assertNotEquals(LoginImportKey.of("https://example.com", "alice", null, ""), LoginImportKey.of("https://example.com", "alice", null, null))
        assertNull(LoginImportKey.of("about:blank", "alice", null, null))
        assertNull(LoginImportKey.of("https://example.com", "alice", null, "javascript:bad"))
    }
}
