/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.passwords

import org.junit.Assert.*
import org.junit.Test

class LoginOriginsTest {
    @Test fun canonicalOriginsIgnorePathsCaseAndDefaultPorts() {
        assertEquals("https://example.com", loginOrigin("HTTPS://EXAMPLE.COM:443/login?q=1#part"))
        assertTrue(loginOriginsMatch("http://example.com:80/login", "http://example.com/other"))
        assertTrue(loginOriginsMatch("https://[::1]:8443/login", "https://[::1]:8443/"))
    }

    @Test fun originMatchingRequiresSchemeHostAndPort() {
        assertFalse(loginOriginsMatch("http://example.com", "https://example.com"))
        assertFalse(loginOriginsMatch("https://example.com", "https://example.com:8443"))
        assertFalse(loginOriginsMatch("https://example.com", "https://sub.example.com"))
        assertFalse(loginOriginsMatch("https://example.com", "https://example.com.evil.test"))
        assertFalse(loginOriginsMatch(null, null))
    }

    @Test fun rejectsNonWebOriginsCredentialsAndMalformedUrls() {
        listOf("file:///page", "about:blank", "javascript:alert(1)", "https://user:pass@example.com", "example.com", "https://example.com:99999").forEach {
            assertNull(it, loginOrigin(it))
        }
    }

    @Test fun geckoBaseDomainFetchGetsCandidatesButOriginFetchStaysExact() {
        assertTrue(loginMatchesFetch("https://accounts.example.com:8443", "example.com"))
        assertTrue(loginMatchesFetch("https://example.com", "EXAMPLE.COM"))
        assertFalse(loginMatchesFetch("https://example.com.evil.test", "example.com"))
        assertFalse(loginMatchesFetch("https://notexample.com", "example.com"))
        assertFalse(loginMatchesFetch("https://accounts.example.com", "https://example.com"))
        assertFalse(loginMatchesFetch("http://example.com", "https://example.com"))
        assertTrue(loginMatchesFetch("https://[::1]:8443", "::1"))
        assertFalse(loginMatchesFetch("https://example.com", ""))
    }
}
