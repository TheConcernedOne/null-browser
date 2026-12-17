/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AddressInputTest {
    private fun resolve(raw: String) = resolveAddressInput(raw, SearchEngine.DUCKDUCKGO, null)

    @Test
    fun trimsInputAndIgnoresBlankText() {
        assertNull(resolve("   "))
        assertNull(resolve("\t\n"))
        assertEquals("https://example.com", resolve("  example.com  "))
        assertEquals("https://duckduckgo.com/?q=zen+browser", resolve(" zen browser "))
    }

    @Test
    fun addsHttpsToBareDomainsAndPreservesTheRestOfTheAddress() {
        assertEquals("https://example.com", resolve("example.com"))
        assertEquals("https://Example.COM/path?q=1", resolve("Example.COM/path?q=1"))
        assertEquals("https://a.b-c.org:8443?q=1", resolve("a.b-c.org:8443?q=1"))
        assertEquals("https://example.com#section", resolve("example.com#section"))
    }

    @Test
    fun preservesExplicitWebAddressesWithAHost() {
        assertEquals("https://example.com", resolve("https://example.com"))
        assertEquals("http://example.com/x", resolve("http://example.com/x"))
        assertEquals("HtTpS://intranet/path", resolve("HtTpS://intranet/path"))
    }

    @Test
    fun extensionDashboardIsNavigationAndNeverASearch() {
        listOf("moz-extension://uuid/dashboard.html", "MOZ-EXTENSION://uuid/dashboard.html#settings").forEach { url ->
            assertEquals(url, resolve(url))
            assertEquals(AddressIntent.Navigate(url), classifyAddressInput(url, SearchEngine.DUCKDUCKGO, null))
        }
    }

    @Test
    fun searchesWebAddressesWithMissingHostsOrWhitespace() {
        assertEquals("https://duckduckgo.com/?q=https%3A%2F%2F", resolve("https://"))
        assertEquals("https://duckduckgo.com/?q=http%3A%2F%2F%2Fx", resolve("http:///x"))
        assertEquals("https://duckduckgo.com/?q=https%3A%2F%2Fx%2Fa+b", resolve("https://x/a b"))
    }

    @Test
    fun acceptsLocalhostAndIpv4WithOptionalPorts() {
        assertEquals("https://localhost:8080", resolve("localhost:8080"))
        assertEquals("https://LOCALHOST/x", resolve("LOCALHOST/x"))
        assertEquals("https://192.168.1.1", resolve("192.168.1.1"))
        assertEquals("https://0.0.0.255:80/x", resolve("0.0.0.255:80/x"))
    }

    @Test
    fun searchesWordsAndEncodesSpecialCharacters() {
        assertEquals("https://duckduckgo.com/?q=zen+browser", resolve("zen browser"))
        assertEquals("https://duckduckgo.com/?q=kotlin", resolve("kotlin"))
        assertEquals("https://duckduckgo.com/?q=c%2B%2B+%26+go", resolve("c++ & go"))
    }

    @Test
    fun searchesInvalidHostsAndBareUnicodeDomains() {
        for (input in listOf("a.b", "999.1.1.1", "256.0.0.1", "a..com", "-a.com", "a-.com", "a_b.com", "a.c2")) {
            assertEquals("https://duckduckgo.com/?q=$input", resolve(input))
        }
        assertEquals("https://duckduckgo.com/?q=example.com%3Aport", resolve("example.com:port"))
        assertEquals("https://duckduckgo.com/?q=b%C3%BCcher.de", resolve("bücher.de"))
    }

    @Test
    fun searchesUnsupportedSchemes() {
        assertEquals("https://duckduckgo.com/?q=file%3A%2F%2F%2Fetc%2Fhosts", resolve("file:///etc/hosts"))
        assertEquals("https://duckduckgo.com/?q=javascript%3Aalert%281%29", resolve("javascript:alert(1)"))
    }

    @Test
    fun usesTheSelectedBuiltInEngine() {
        assertEquals("https://www.google.com/search?q=kotlin", resolveAddressInput("kotlin", SearchEngine.GOOGLE, null))
        assertEquals(
            "https://www.startpage.com/do/search?query=zen+browser",
            resolveAddressInput("zen browser", SearchEngine.STARTPAGE, null)
        )
        assertEquals(
            "https://search.brave.com/search?q=kotlin",
            resolveAddressInput("kotlin", SearchEngine.BRAVE, "https://example.com/?q=%s")
        )
    }

    @Test
    fun trimsCustomTemplateAndReplacesEveryPlaceholder() {
        val template = "  HTTPS://example.com/search?q=%s&again=%s  "
        assertTrue(isValidCustomTemplate(template))
        assertEquals(
            "HTTPS://example.com/search?q=c%2B%2B&again=c%2B%2B",
            resolveAddressInput("c++", SearchEngine.CUSTOM, template)
        )
    }

    @Test
    fun rejectsInvalidTemplatesAndFallsBackToDuckDuckGo() {
        val invalid = listOf("http://x?q=%s", "https://x?q=", "https://?q=%s", "https:///%s", "https://#%s")
        for (template in invalid) {
            assertFalse(isValidCustomTemplate(template))
            assertEquals("https://duckduckgo.com/?q=zen", searchUrl("zen", SearchEngine.CUSTOM, template))
        }
        assertEquals("https://duckduckgo.com/?q=zen", searchUrl("zen", SearchEngine.CUSTOM, null))
    }

    @Test
    fun readsEnginePreferencesAndDefaultsToDuckDuckGo() {
        for (engine in SearchEngine.entries) {
            assertEquals(engine, SearchEngine.fromPref(engine.prefValue))
        }
        assertEquals(SearchEngine.DUCKDUCKGO, SearchEngine.fromPref("nope"))
        assertEquals(SearchEngine.DUCKDUCKGO, SearchEngine.fromPref(null))
    }

    @Test
    fun classifiesWhatGoWillDo() {
        val ddg = SearchEngine.DUCKDUCKGO
        assertEquals(AddressIntent.Empty, classifyAddressInput("  ", ddg, null))
        assertEquals(AddressIntent.Navigate("https://example.com"), classifyAddressInput("example.com", ddg, null))
        assertEquals(AddressIntent.Navigate("https://example.com"), classifyAddressInput("https://example.com", ddg, null))
        assertEquals(AddressIntent.Search("zen browser", ddg, false), classifyAddressInput(" zen browser ", ddg, null))
        assertEquals(AddressIntent.Search("kotlin", SearchEngine.GOOGLE, false), classifyAddressInput("kotlin", SearchEngine.GOOGLE, null))
    }

    @Test
    fun invalidCustomTemplateIsReportedAsDuckDuckGoFallback() {
        assertEquals(
            AddressIntent.Search("kotlin", SearchEngine.DUCKDUCKGO, true),
            classifyAddressInput("kotlin", SearchEngine.CUSTOM, "http://x?q=%s")
        )
        assertEquals(
            AddressIntent.Search("kotlin", SearchEngine.CUSTOM, false),
            classifyAddressInput("kotlin", SearchEngine.CUSTOM, "https://x.org/s?q=%s")
        )
    }

    @Test
    fun customTemplateThatLooksLikeAnAddressIsStillReportedAsSearch() {
        // Template "https://%s" turns "kotlin" into "https://kotlin"; the hint must still say SEARCH.
        assertEquals(
            AddressIntent.Search("kotlin", SearchEngine.CUSTOM, false),
            classifyAddressInput("kotlin", SearchEngine.CUSTOM, "https://%s")
        )
        assertEquals("https://kotlin", resolveAddressInput("kotlin", SearchEngine.CUSTOM, "https://%s"))
    }
}
