/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.model.Tab
import app.zen.browser.model.TabFolder
import app.zen.browser.model.Workspace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TabGroupsTest {
    private fun tab(id: String, order: Int, group: String? = null, ws: String = "default") =
        Tab(id = id, sortOrder = order, parentId = group, workspaceId = ws)

    private fun group(id: String) = TabFolder(id = id, title = id)

    @Test fun ungroupedTabsStayInOrder() {
        val entries = trayEntries(listOf(tab("a", 0), tab("b", 1)), emptyList())
        assertEquals(listOf("a", "b"), entries.map { it.key })
    }

    @Test fun groupSitsAtItsFirstTab() {
        val tabs = listOf(tab("a", 0), tab("g1", 1, "G"), tab("b", 2), tab("g2", 3, "G"))
        val entries = trayEntries(tabs, listOf(group("G")))
        assertEquals(listOf("a", groupKey("G"), "b"), entries.map { it.key })
        assertEquals(listOf("g1", "g2"), (entries[1] as TrayEntry.Group).tabs.map { it.id })
    }

    @Test fun tabOfMissingGroupShowsAlone() {
        val entries = trayEntries(listOf(tab("a", 0, "gone")), emptyList())
        assertEquals(listOf("a"), entries.map { it.key })
    }

    @Test fun emptyGroupIsNotShown() {
        assertTrue(trayEntries(listOf(tab("a", 0)), listOf(group("G"))).none { it is TrayEntry.Group })
    }

    @Test fun groupKeyRoundTrips() {
        assertEquals("G", groupIdFromKey(groupKey("G")))
        assertEquals(null, groupIdFromKey("plain-tab-id"))
    }

    @Test fun unknownColourFallsBackToYellow() {
        assertEquals(GroupColor.YELLOW, GroupColor.fromStored(null))
        assertEquals(GroupColor.BLUE, GroupColor.fromStored("BLUE"))
    }

    @Test fun conversionWithOnlyDefaultDoesNothing() {
        val plan = planGroupConversion(listOf(tab("a", 0)), listOf(Workspace(id = "default")), "default") { "x" }
        assertTrue(plan.isEmpty)
    }

    @Test fun workspacesBecomeNamedGroupsAfterExistingTabs() {
        var n = 0
        val workspaces = listOf(
            Workspace(id = "default", name = "Personal"),
            Workspace(id = "w1", name = "Work", sortOrder = 1),
            Workspace(id = "w2", name = "Trip", sortOrder = 2),
        )
        val tabs = listOf(
            tab("p", 3),
            tab("t1", 0, ws = "w2"),
            tab("w-b", 1, ws = "w1"),
            tab("w-a", 0, ws = "w1"),
        )
        val plan = planGroupConversion(tabs, workspaces, "default") { "g${n++}" }
        assertEquals(listOf("Work", "Trip"), plan.groups.map { it.title })
        assertEquals(listOf("YELLOW", "ORANGE"), plan.groups.map { it.color })
        assertEquals(
            listOf(
                GroupConversion.Move("w-a", "g0", 4),
                GroupConversion.Move("w-b", "g0", 5),
                GroupConversion.Move("t1", "g1", 6),
            ),
            plan.moves,
        )
        assertEquals(listOf("w1", "w2"), plan.workspacesToDelete)
    }

    @Test fun tabsOfMissingWorkspaceAreKept() {
        val plan = planGroupConversion(listOf(tab("lost", 0, ws = "ghost")), emptyList(), "default") { "g" }
        assertEquals(listOf("Group 1"), plan.groups.map { it.title })
        assertEquals(listOf("lost"), plan.moves.map { it.tabId })
    }
}
