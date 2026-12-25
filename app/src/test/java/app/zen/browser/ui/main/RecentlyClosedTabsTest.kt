/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.model.RecentlyClosedTab
import app.zen.browser.model.Tab
import org.junit.Assert.*
import org.junit.Test

class RecentlyClosedTabsTest {
    private fun tab(id: Int, private: Boolean = false) =
        Tab(id = "$id", url = "https://example.com/$id", lastAccessed = id.toLong(), isIncognito = private)

    private fun row(id: String, url: String, state: String?) = RecentlyClosedTab(
        id = id, parentId = null, title = "", url = url, userAgent = null, sortOrder = 0, lastAccessed = 0, createdAt = 0,
        closedAt = 0, sessionState = state,
    )

    @Test fun privateAndLockedTabsAreNeverWrittenDown() {
        val closing = listOf(tab(1), tab(2, private = true), tab(3), tab(4))
        val kept = tabsToRemember(closing) { it.id == "3" }
        assertEquals(listOf("1", "4"), kept.map { it.id })
    }

    @Test fun picturesGoOnlyForTabsThatLeftBothTheListAndUndo() {
        val gone = closedPicturesToDelete(
            before = setOf("a", "b", "c"), previousUndo = setOf("d", "e"),
            after = setOf("a", "c", "e", "f"), undo = setOf("f", "g"),
        )
        assertEquals(setOf("b", "d"), gone)
    }

    @Test fun deletingAnAddressDropsTheRowsAtItAndOnlyTheHistoryOfRowsThatPassedThrough() {
        val rows = listOf(
            row("at", "https://a.example/x", "{\"entries\":[{\"url\":\"https:\\/\\/a.example\\/x\"}]}"),
            row("through", "https://b.example/", "{\"entries\":[{\"url\":\"https:\\/\\/a.example\\/x\"},{\"url\":\"https://b.example/\"}]}"),
            row("plain", "https://c.example/", "{\"entries\":[{\"url\":\"https://c.example/\"}]}"),
            row("none", "https://d.example/", null),
        )
        val (drop, strip) = rowsForgetting(rows, "https://a.example/x")
        assertEquals(setOf("at"), drop)
        assertEquals(setOf("through"), strip)
    }

    @Test fun historyJsonMayEscapeSlashes() {
        assertTrue(stateMentions("{\"url\":\"https:\\/\\/a.example\\/x\"}", "https://a.example/x"))
        assertTrue(stateMentions("{\"url\":\"https://a.example/x\"}", "https://a.example/x"))
        assertFalse(stateMentions("{\"url\":\"https://a.example/xy\"}", "https://a.example/z"))
    }

    @Test fun implicitNewTabCountsOnceAndSavedBlankTabsCountNormally() {
        assertEquals(1, visibleTabCount(emptyList()))
        assertEquals(1, visibleTabCount(listOf(Tab())))
        assertEquals(3, visibleTabCount(listOf(Tab(), tab(1), Tab())))
    }
}
