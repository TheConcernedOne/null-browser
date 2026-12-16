/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.model.Tab
import org.junit.Assert.assertEquals
import org.junit.Test

/** Drag-to-reorder: the dragged tab takes the target's place, and pinned tabs stay above the others. */
class ReorderTabsTest {
    private val p1 = Tab(id = "p1", isPinned = true)
    private val p2 = Tab(id = "p2", isPinned = true)
    private val a = Tab(id = "a")
    private val b = Tab(id = "b")
    private val c = Tab(id = "c")
    private val list = listOf(p1, p2, a, b, c)

    private fun ids(tabs: List<Tab>) = tabs.map { it.id }

    @Test
    fun movesDown() = assertEquals(listOf("p1", "p2", "b", "c", "a"), ids(reorderedTabs(list, a, c)))

    @Test
    fun movesUp() = assertEquals(listOf("p1", "p2", "c", "a", "b"), ids(reorderedTabs(list, c, a)))

    @Test
    fun movesToNeighbour() = assertEquals(listOf("p1", "p2", "b", "a", "c"), ids(reorderedTabs(list, a, b)))

    @Test
    fun reordersPinnedSection() = assertEquals(listOf("p2", "p1", "a", "b", "c"), ids(reorderedTabs(list, p1, p2)))

    @Test
    fun crossSectionDropIsIgnored() = assertEquals(ids(list), ids(reorderedTabs(list, a, p1)))

    @Test
    fun dropOnItselfIsIgnored() = assertEquals(ids(list), ids(reorderedTabs(list, b, b)))
}
