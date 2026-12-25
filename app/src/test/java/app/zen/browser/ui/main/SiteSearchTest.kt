/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SiteSearchTest {
    @Test fun everyTemplateIsHttpsWithOneQuerySlot() {
        assertTrue(SEARCH_SITES.size in 24..30)
        for (s in SEARCH_SITES) {
            assertTrue(s.name, s.template.startsWith("https://"))
            assertEquals(s.name, 1, Regex("%s").findAll(s.template).count())
            assertTrue(s.name, s.host.isNotBlank() && s.name.isNotBlank())
        }
        assertEquals(SEARCH_SITES.size, SEARCH_SITES.map { it.name.lowercase() }.toSet().size)
    }

    @Test fun threeLettersOfANameOrAliasMatchByPrefix() {
        assertEquals("YouTube", matchSearchSite("you")?.name)
        assertEquals("YouTube", matchSearchSite("YouTube")?.name)
        assertEquals("GitHub", matchSearchSite("git")?.name)
        assertEquals("Google", matchSearchSite("goo")?.name)
        assertEquals("Google Maps", matchSearchSite("maps")?.name)
        assertEquals("Stack Overflow", matchSearchSite("stack")?.name)
        assertEquals("X", matchSearchSite("twitter")?.name)
    }

    /** Every alias works, also the ones shorter than the 3 letters a name needs. */
    @Test fun everyAliasFindsItsSite() {
        for (site in SEARCH_SITES) for (alias in site.aliases) assertEquals(alias, site.name, matchSearchSite(alias.uppercase())?.name)
    }

    @Test fun nothingElseMatches() {
        assertNull(matchSearchSite("yo")) // fewer than 3 letters
        assertNull(matchSearchSite("x"))
        assertNull(matchSearchSite("amazon rainforest")) // a space ends it
        assertNull(matchSearchSite("youtube "))
        assertNull(matchSearchSite("youtubes"))
        assertNull(matchSearchSite("github.com")) // a real address is never offered a site
        assertNull(matchSearchSite("www.github.com"))
        assertNull(matchSearchSite("github.com/zen"))
        assertNull(matchSearchSite(""))
    }

    @Test fun rowIsOfferedOnlyOutsideSiteSearch() {
        assertEquals("Amazon", offeredSiteRow("ama", inSiteSearch = false)?.name)
        assertNull(offeredSiteRow("amazon", inSiteSearch = true))
        assertNull(offeredSiteRow("amazon rainforest", inSiteSearch = false))
    }

    @Test fun siteSuggestionsAreOnlyThatSitesPages() {
        val yt = matchSearchSite("youtube")!!
        assertTrue(belongsToSite("https://www.youtube.com/watch?v=1", yt))
        assertTrue(belongsToSite("https://music.youtube.com/", yt))
        assertFalse(belongsToSite("https://notyoutube.com/", yt))
        assertFalse(belongsToSite("https://example.com/youtube.com", yt))
    }

    @Test fun urlIsEncodedForQueriesAndPaths() {
        val yt = matchSearchSite("youtube")!!
        assertEquals("https://www.youtube.com/results?search_query=cats%20%26%20dogs", siteSearchUrl(yt, " cats & dogs "))
        assertEquals("https://www.youtube.com/results?search_query=%C3%BCber%2Bmix%3Fx%23y", siteSearchUrl(yt, "über+mix?x#y"))
        assertEquals("https://open.spotify.com/search/a%2Fb%20c", siteSearchUrl(matchSearchSite("spotify")!!, "a/b c"))
        assertEquals("https://youtube.com/", siteSearchUrl(yt, "  ")) // blank query: the site itself
    }

    /** A real URL or an ordinary search is never turned into a site search: without choosing the site, Enter behaves as before. */
    @Test fun withoutChoosingTheSiteEnterIsUnchanged() {
        assertEquals("https://github.com", resolveAddressInput("github.com", SearchEngine.DUCKDUCKGO, null))
        assertEquals("https://duckduckgo.com/?q=youtube", resolveAddressInput("youtube", SearchEngine.DUCKDUCKGO, null))
        assertEquals("https://duckduckgo.com/?q=amazon+rainforest", resolveAddressInput("amazon rainforest", SearchEngine.DUCKDUCKGO, null))
    }
}
