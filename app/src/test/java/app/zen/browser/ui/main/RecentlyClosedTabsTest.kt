/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.model.Tab
import org.junit.Assert.*
import org.junit.Test

class RecentlyClosedTabsTest {
    private fun tab(id: Int, private: Boolean = false) =
        Tab(id = "$id", url = "https://example.com/$id", lastAccessed = id.toLong(), isIncognito = private)

    @Test fun newestClosuresComeFirstAndOnlyTenAreKept() {
        var recent = emptyList<Tab>()
        (1..12).forEach { recent = recentlyClosedTabs(recent, listOf(tab(it))) }
        assertEquals((12 downTo 3).map { "$it" }, recent.map { it.id })
    }

    @Test fun batchUsesMostRecentlyAccessedOrderAheadOfOlderClosures() {
        val recent = recentlyClosedTabs(listOf(tab(10)), listOf(tab(1), tab(3), tab(2)))
        assertEquals(listOf("3", "2", "1", "10"), recent.map { it.id })
    }

    @Test fun privateTabsNeverEnterTheListOrEvictNormalTabs() {
        val previous = (10 downTo 1).map { tab(it) }
        assertEquals(previous, recentlyClosedTabs(previous, (11..25).map { tab(it, private = true) }))
        assertTrue(recentlyClosedTabs(emptyList(), listOf(tab(1, private = true))).isEmpty())
    }

    @Test fun closingARestoredTabMovesItToTheFrontWithoutDuplicates() {
        val recent = recentlyClosedTabs(listOf(tab(3), tab(2), tab(1)), listOf(tab(1).copy(title = "Updated")))
        assertEquals(listOf("1", "3", "2"), recent.map { it.id })
        assertEquals("Updated", recent.first().title)
    }

    @Test fun implicitNewTabCountsOnceAndSavedBlankTabsCountNormally() {
        assertEquals(1, visibleTabCount(emptyList()))
        assertEquals(1, visibleTabCount(listOf(Tab())))
        assertEquals(3, visibleTabCount(listOf(Tab(), tab(1), Tab())))
    }
}
