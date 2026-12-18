/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.gecko

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.geckoview.GeckoSession.HistoryDelegate

class HistoryRulesTest {
    private val topLevel = HistoryDelegate.VISIT_TOP_LEVEL

    @Test
    fun readerHistoryAlwaysUsesTheArticleAndAvoidsADuplicateFallbackVisit() {
        val article = "https://example.com/news?language=de#section"
        val reader = readerUrl(article)!!
        assertEquals(article, historyUrl(reader))
        assertTrue(shouldRecordVisit(reader, topLevel))
        assertTrue(needsFallbackVisit(reader, true, null))
        assertFalse(needsFallbackVisit(reader, true, article))
        assertFalse(needsFallbackVisit(article, true, reader))
        assertFalse(shouldRecordVisit(reader, topLevel or HistoryDelegate.VISIT_UNRECOVERABLE_ERROR))
        assertNull(historyUrl("about:reader?url=about%3Aconfig"))
    }

    @Test
    fun topLevelHttpAndHttps_areRecorded() {
        listOf("http://example.com/", "https://example.com/", "HTTPS://example.com/").forEach { url ->
            assertTrue(url, shouldRecordVisit(url, topLevel))
        }
    }

    @Test
    fun nonTopLevelVisits_areExcluded() {
        assertFalse(shouldRecordVisit("https://example.com/", 0))
        assertFalse(shouldRecordVisit("https://example.com/", HistoryDelegate.VISIT_REDIRECT_TEMPORARY))
    }

    @Test
    fun redirectSourcesAndUnrecoverableErrors_areExcluded() {
        listOf(
            HistoryDelegate.VISIT_REDIRECT_SOURCE,
            HistoryDelegate.VISIT_REDIRECT_SOURCE_PERMANENT,
            HistoryDelegate.VISIT_UNRECOVERABLE_ERROR,
        ).forEach { excluded ->
            assertFalse("flag $excluded", shouldRecordVisit("https://example.com/", topLevel or excluded))
        }
    }

    @Test
    fun redirectDestinations_areRecorded() {
        assertTrue(shouldRecordVisit("https://example.com/", topLevel or HistoryDelegate.VISIT_REDIRECT_TEMPORARY))
        assertTrue(shouldRecordVisit("https://example.com/", topLevel or HistoryDelegate.VISIT_REDIRECT_PERMANENT))
    }

    @Test
    fun nonWebAndInternalPages_areExcluded() {
        listOf(
            "about:blank", "about:config", "data:text/html,hello", "blob:https://example.com/id",
            "moz-extension://id/page.html", "resource://page", "file:///page.html", "content://page",
            errorPageDataUri("https://example.com/", LoadFailure.NETWORK),
        ).forEach { url -> assertFalse(url, shouldRecordVisit(url, topLevel)) }
    }

    @Test
    fun extensionDashboardIsExcludedFromVisitsAndFallbackHistory() {
        listOf("moz-extension://uuid/dashboard.html", "MOZ-EXTENSION://uuid/dashboard.html").forEach { url ->
            assertFalse(shouldRecordVisit(url, topLevel))
            assertFalse(needsFallbackVisit(url, true, null))
        }
    }

    @Test
    fun fallbackVisit_recordsLoadedPagesGeckoDidNotReport() {
        // A Cross-Origin-Opener-Policy page: Gecko reported nothing (or an earlier page) for this tab.
        assertTrue(needsFallbackVisit("https://www.iana.org/help/example-domains", true, null))
        assertTrue(needsFallbackVisit("https://www.iana.org/help/example-domains", true, "https://example.com/"))
    }

    @Test
    fun fallbackVisit_skipsReportedFailedAndInternalPages() {
        assertFalse(needsFallbackVisit("https://example.com/", true, "https://example.com/"))
        assertFalse(needsFallbackVisit("https://example.com/", false, null))
        assertFalse(needsFallbackVisit(null, true, null))
        assertFalse(needsFallbackVisit("about:blank", true, null))
        assertFalse(needsFallbackVisit(errorPageDataUri("https://example.com/", LoadFailure.NETWORK), true, null))
    }
}
