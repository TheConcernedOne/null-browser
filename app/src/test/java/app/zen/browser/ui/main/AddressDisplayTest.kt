/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import app.zen.browser.gecko.readerUrl
import app.zen.browser.gecko.articleUrl

class AddressDisplayTest {
    @Test
    fun readerShowsTheOriginalHostAndEditableArticleUrl() {
        val article = "https://www.Example.com:8443/news?x=1#section"
        val reader = readerUrl(article)!!
        assertEquals("Example.com", displayHost(reader))
        assertEquals(article, articleUrl(reader))
        assertTrue(isSecureUrl(reader))
        assertFalse(isSecureUrl(readerUrl("http://example.com/article")!!))
    }
    @Test
    fun showsOnlyTheWebHost() {
        assertEquals("iana.org", displayHost("https://www.iana.org/domains/example?x=1"))
        assertEquals("localhost", displayHost("http://localhost:8080/a"))
        assertEquals("example.com", displayHost("https://user:pw@www.example.com:8443/x"))
        assertEquals("example.com", displayHost("https://example.com?user=a@other.org"))
        assertEquals("example.com", displayHost("http://example.com#section"))
        assertEquals("[::1]", displayHost("http://[::1]:8080/a"))
    }

    @Test
    fun preservesHostCaseAndOnlyStripsALeadingWww() {
        assertEquals("Example.COM", displayHost("HTTPS://Example.COM"))
        assertEquals("Example.COM", displayHost("https://WWW.Example.COM"))
        assertEquals("sub.www.example.com", displayHost("http://sub.www.example.com"))
    }

    @Test
    fun hidesBlankPagesAndKeepsOtherSchemesIntact() {
        assertEquals("", displayHost(""))
        assertEquals("", displayHost("about:blank"))
        assertEquals("about:config", displayHost("about:config"))
        assertEquals("moz-extension://uuid/dashboard.html", displayHost("moz-extension://uuid/dashboard.html"))
        assertEquals("file:///sdcard/a.html", displayHost("file:///sdcard/a.html"))
        assertEquals("data:text/plain,hello", displayHost("data:text/plain,hello"))
    }

    @Test
    fun recognizesOnlyTheHttpsSchemeIgnoringCase() {
        assertTrue(isSecureUrl("https://example.com"))
        assertTrue(isSecureUrl("HTTPS://x"))
        assertFalse(isSecureUrl("http://example.com"))
        assertFalse(isSecureUrl("about:blank"))
        assertFalse(isSecureUrl("httpsx://example.com"))
        assertFalse(isSecureUrl("http://example.com/https://x"))
        assertFalse(isSecureUrl(""))
    }
}
