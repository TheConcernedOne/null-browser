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
        assertEquals(listOf("github.com", "git.example", "gitlab.com", "other.com"), result.completionHosts)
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

    /** BUG-065: the filter ran on the finished six rows, so other sites and open tabs left nothing. */
    @Test fun siteSearchFiltersBeforeItLimitsAndRemovesDuplicates() {
        val site = matchSearchSite("youtube")!!
        val page = "https://www.youtube.com/watch?v=1"
        val others = (1..10).map { HistoryEntry("https://cats$it.example/", "Cats", lastVisitedAt = 100, visitCount = 50) }
        val result = addressSuggestions("cats", listOf(Tab(id = "open", url = page, title = "Cats")),
            others + HistoryEntry(page, "Cats", lastVisitedAt = 1), false, site = site)
        assertEquals(listOf(AddressSuggestion(page, "Cats")), result.rows)
    }

    private val hosts = listOf("github.com", "gitlab.com", "xn--bcher-kva.de", "bücher.de", "example.org")

    @Test fun completesOnlyHostPrefixesAndPreservesTypedCase() {
        assertEquals("github.com", inlineHostCompletion("git", hosts))
        assertEquals("GIThub.com", inlineHostCompletion("GIT", hosts))
        assertEquals("github.com", inlineHostCompletion("git", listOf(displayHost("https://www.github.com/path"))))
        assertEquals("gitlab.com", inlineHostCompletion("gitl", hosts)) // the first host that the text starts, not just the first host
        assertNull(inlineHostCompletion("hub", hosts))
        assertNull(inlineHostCompletion("github.com", hosts)) // already complete
        assertNull(inlineHostCompletion("", hosts))
        assertNull(inlineHostCompletion("git", emptyList()))
    }

    @Test fun noCompletionOnceTheTextIsMoreThanABareHost() {
        for (typed in listOf("git/", "https://git", "http://github", "git hub", "git?", "git#", "user@git", "git:80")) {
            assertNull(typed, inlineHostCompletion(typed, hosts))
        }
    }

    @Test fun wwwTypedIsIgnoredForMatching() {
        assertEquals("www.github.com", inlineHostCompletion("www.git", hosts))
        assertEquals("WWW.github.com", inlineHostCompletion("WWW.git", hosts))
        assertNull(inlineHostCompletion("www.", hosts))
    }

    @Test fun internationalAndPunycodeHostsComplete() {
        assertEquals("bücher.de", inlineHostCompletion("bü", hosts))
        assertEquals("BÜcher.de", inlineHostCompletion("BÜ", hosts))
        assertEquals("xn--bcher-kva.de", inlineHostCompletion("xn--b", hosts))
        assertNull(inlineHostCompletion("bu", hosts))
    }

    /** The field's rule for one edit: only a key typed at the end is completed. */
    private fun completedAfterKey(previous: String, selStart: Int, selEnd: Int, next: String, caret: Int, hosts: List<String>): String? =
        if (typedKeyAtEnd(previous, selStart, selEnd, next, caret)) inlineHostCompletion(next, hosts) else null

    /** Replays keys through the same decision the field's edit makes; the caret is at the end, and a completion stays selected. */
    private fun type(keys: String, hosts: List<String>): Pair<String, Int> {
        var text = ""
        var selStart = 0
        for (key in keys) {
            val next = text.substring(0, selStart) + key
            val done = completedAfterKey(text, selStart, text.length, next, next.length, hosts)
            text = done ?: next
            selStart = if (done != null) next.length else text.length
        }
        return text to selStart
    }

    @Test fun fastTypingKeepsEveryKeyAndCompletesTheRest() {
        assertEquals("github.com" to 3, type("git", hosts))
        assertEquals("gitlab.com" to 4, type("gitl", hosts)) // a typed key replaces the selected suffix, then re-completes
        assertEquals("gix" to 3, type("gix", hosts)) // a key that leaves the host drops the completion
        assertEquals("github.com" to 10, type("github.com", hosts)) // typing the whole host over the selected rest
        assertEquals("hello" to 5, type("hello", hosts))
    }

    @Test fun onlyOneTypedCharacterAtTheEndCompletes() {
        // paste of several characters, autocorrect, a space and an edit in the middle never complete
        assertNull(completedAfterKey("", 0, 0, "git", 3, hosts))
        assertNull(completedAfterKey("gith", 4, 4, "github", 6, hosts)) // two characters at once
        assertNull(completedAfterKey("gi", 0, 2, "git", 3, hosts)) // whole text replaced by a longer one
        assertNull(completedAfterKey("gt", 1, 1, "git", 3, hosts)) // inserted in the middle
        assertNull(completedAfterKey("git", 3, 3, "git ", 4, hosts)) // whitespace
        assertNull(completedAfterKey("github.com", 3, 10, "git", 3, hosts)) // backspace over the selected completion
        assertNull(completedAfterKey("git", 3, 3, "gi", 2, hosts)) // plain deletion
        assertEquals("github.com", completedAfterKey("gi", 2, 2, "git", 3, hosts))
        assertEquals("github.com", completedAfterKey("github.com", 1, 10, "gi", 2, hosts)) // type i over the selected completion
        assertEquals("github.com", completedAfterKey("https://x.org/a long page", 0, 25, "g", 1, hosts)) // replaces the selected URL
    }

    @Test fun insertedAtEndRequiresAnAppendWithTheCaretAfterIt() {
        assertEquals("t", insertedAtEnd("gi", 2, 2, "git", 3))
        assertEquals("x", insertedAtEnd("github.com", 3, 10, "gitx", 4))
        assertNull(insertedAtEnd("gi", 2, 2, "git", 2)) // caret not after the text
        assertNull(insertedAtEnd("gi", 1, 1, "gxi", 3)) // inserted before existing text
        assertNull(insertedAtEnd("git", 3, 3, "gi", 2))
    }

    @Test
    fun suggestionUrlsKeepThePath() {
        assertEquals("example.com/a/b", suggestionDisplayUrl("https://www.example.com/a/b/"))
        assertEquals("example.com", suggestionDisplayUrl("https://example.com/"))
    }
}
