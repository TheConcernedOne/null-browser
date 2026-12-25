/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.model.Bookmark
import app.zen.browser.model.HistoryEntry
import app.zen.browser.model.Tab
import org.junit.Assert.*
import org.junit.Test

class BookmarkSuggestionsTest {
    @Test fun bookmarksRankBetweenOpenTabsAndHistoryAndUrlsAppearOnce() {
        val openUrl = "https://git.open/"
        val savedUrl = "https://git.saved/"
        val result = addressSuggestions(
            "git",
            listOf(Tab(id = "open", url = openUrl), Tab(id = "duplicate", url = openUrl)),
            listOf(HistoryEntry(openUrl, lastVisitedAt = 500), HistoryEntry(savedUrl, lastVisitedAt = 600),
                HistoryEntry("https://git.history/", lastVisitedAt = 700, visitCount = 1000)),
            false,
            bookmarks = listOf(Bookmark(openUrl, "Open bookmark", 1), Bookmark(savedUrl, "Saved", 2)),
        )
        assertEquals(listOf(openUrl, savedUrl, "https://git.history/"), result.rows.map { it.url })
        assertEquals("open", result.rows[0].tabId)
        assertTrue(result.rows[1].isBookmark)
        assertFalse(result.rows[2].isBookmark)
    }

    @Test fun matchesBookmarkTitlesCaseInsensitivelyAndCompletesHosts() {
        val bookmarks = listOf(Bookmark("https://other.example/path", "GIT reference", 100),
            Bookmark("https://github.com/", "Code", 50))
        val result = addressSuggestions(" GIT ", emptyList(), emptyList(), false, bookmarks = bookmarks)
        assertEquals(listOf("https://github.com/", "https://other.example/path"), result.rows.map { it.url })
        assertEquals("github.com", result.completionHosts.first())
        assertTrue(result.rows.all { it.isBookmark && it.tabId == null })
        assertTrue(addressSuggestions("%", emptyList(), emptyList(), false, bookmarks = bookmarks).rows.isEmpty())
        assertTrue(addressSuggestions(" ", emptyList(), emptyList(), false, bookmarks = bookmarks).rows.isEmpty())
    }

    @Test fun explicitPrivateBookmarksAreAvailableWithoutExposingPrivateTabs() {
        val url = "https://git.private/"
        val tab = Tab(id = "private", url = url, isIncognito = true)
        val bookmark = Bookmark(url, "Explicitly saved", 1)
        val normal = addressSuggestions("git", listOf(tab), emptyList(), false, bookmarks = listOf(bookmark)).rows.single()
        assertNull(normal.tabId)
        assertEquals("Explicitly saved", normal.title)
        assertTrue(normal.isBookmark)
        val private = addressSuggestions("git", listOf(tab), emptyList(), true, bookmarks = listOf(bookmark)).rows.single()
        assertEquals("private", private.tabId)
    }

    @Test fun deduplicatesBeforeApplyingTheLimit() {
        val bookmarks = (1..8).map { Bookmark("https://git$it.example/", "Saved $it", it.toLong()) }
        val history = bookmarks.map { HistoryEntry(it.url, lastVisitedAt = it.createdAt) }
        val rows = addressSuggestions("git", emptyList(), history, false, limit = 4, bookmarks = bookmarks).rows
        assertEquals(4, rows.size)
        assertEquals(4, rows.map { it.url }.distinct().size)
        assertTrue(rows.all { it.isBookmark })
    }
}
