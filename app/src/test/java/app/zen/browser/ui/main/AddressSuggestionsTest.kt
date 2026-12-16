/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.model.HistoryEntry
import app.zen.browser.model.Tab
import org.junit.Assert.*
import org.junit.Test

class AddressSuggestionsTest {
    @Test fun hostPrefixOutranksTitleThenVisitsThenRecency() {
        val history = listOf(
            HistoryEntry("https://other.com/", "Git guide", 900, 500),
            HistoryEntry("https://gitlab.com/", lastVisitedAt = 400, visitCount = 2),
            HistoryEntry("https://github.com/", lastVisitedAt = 300, visitCount = 10),
            HistoryEntry("https://git.example/", lastVisitedAt = 500, visitCount = 2),
        )
        val result = addressSuggestions("git", emptyList(), history, false)
        assertEquals(listOf("https://github.com/", "https://git.example/", "https://gitlab.com/", "https://other.com/"), result.rows.map { it.url })
        assertEquals("github.com", result.completionHost)
    }

    @Test fun tabsMatchTitleOrUrlAndExcludeTheirHistoryDuplicates() {
        val tabs = listOf(Tab(id = "one", url = "https://github.com/", title = "Code"),
            Tab(id = "two", url = "https://other.com/", title = "GIT guide"))
        val result = addressSuggestions("git", tabs, listOf(HistoryEntry("https://github.com/", lastVisitedAt = 1)), false)
        assertEquals(listOf("one", "two"), result.rows.map { it.tabId })
    }

    @Test fun privateTabsAreVisibleOnlyFromPrivateMode() {
        val tabs = listOf(Tab(id = "normal", url = "https://github.com/"),
            Tab(id = "private", url = "https://gitlab.com/", isIncognito = true))
        val history = listOf(HistoryEntry("https://git.example/", lastVisitedAt = 1))
        assertEquals(listOf("normal", null), addressSuggestions("git", tabs, history, false).rows.map { it.tabId })
        assertEquals(listOf("normal", "private", null), addressSuggestions("git", tabs, history, true).rows.map { it.tabId })
    }

    @Test fun suggestionsAreLimitedAndMatchingIsLiteral() {
        val history = (1..10).map { HistoryEntry("https://git$it.com/", lastVisitedAt = it.toLong()) }
        assertEquals(6, addressSuggestions("GIT", emptyList(), history, false).rows.size)
        assertTrue(addressSuggestions("%", emptyList(), history, false).rows.isEmpty())
        assertTrue(addressSuggestions(" ", emptyList(), history, false).rows.isEmpty())
    }

    @Test fun completesOnlyHostPrefixesAtEndOfInputAndPreservesTypedCase() {
        assertEquals("github.com", inlineHostCompletion("git", "github.com", false, 3))
        assertEquals("GIThub.com", inlineHostCompletion("GIT", "github.com", false, 3))
        assertEquals("github.com", inlineHostCompletion("git", displayHost("https://www.github.com/path"), false, 3))
        assertNull(inlineHostCompletion("hub", "github.com", false, 3))
        assertNull(inlineHostCompletion("git", "github.com", true, 3))
        assertNull(inlineHostCompletion("git", "github.com", false, 1))
        assertNull(inlineHostCompletion("git/", "github.com", false, 4))
        assertNull(inlineHostCompletion("github.com", "github.com", false, 10))
    }

    @Test fun deletingCompletionDoesNotImmediatelyRestoreIt() {
        assertTrue(addressEditIsDeletion(10, 7, 3)) // backspace over selected hub.com
        assertTrue(addressEditIsDeletion(3, 0, 2))
        assertFalse(addressEditIsDeletion(10, 7, 4)) // type h over the completion
        assertFalse(addressEditIsDeletion(25, 25, 1)) // replace the initial selected URL
        assertNull(inlineHostCompletion("git", "github.com", addressEditIsDeletion(10, 7, 3), 3))
    }

    @Test
    fun suggestionUrlsKeepThePath() {
        assertEquals("example.com/a/b", suggestionDisplayUrl("https://www.example.com/a/b/"))
        assertEquals("example.com", suggestionDisplayUrl("https://example.com/"))
    }
}
