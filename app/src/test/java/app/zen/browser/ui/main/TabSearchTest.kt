/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.model.Tab
import app.zen.browser.model.TabFolder
import org.junit.Assert.*
import org.junit.Test

class TabSearchTest {
    private val a = Tab(id = "a", title = "Kotlin reference", url = "https://example.org/kotlin")
    private val b = Tab(id = "b", title = "News", url = "https://news.example.com", parentId = "g")
    private val c = Tab(id = "c", title = "Mail", url = "https://mail.example.com", parentId = "g")
    private val entries = trayEntries(listOf(a, b, c), listOf(TabFolder(id = "g", title = "Work")))

    @Test fun blankQueryKeepsOriginalOrder() {
        assertEquals(entries, filterTrayEntries(entries, "  "))
    }
    @Test fun titleMatchesWithoutCase() {
        assertEquals(listOf(TrayEntry.Single(a)), filterTrayEntries(entries, "KOTLIN"))
    }
    @Test fun urlMatchesWithoutCaseAndTrimsQuery() {
        assertEquals(listOf(TrayEntry.Single(a)), filterTrayEntries(entries, " EXAMPLE.ORG "))
    }
    @Test fun matchingMemberKeepsWholeGroupInOrder() {
        val group = filterTrayEntries(entries, "MAIL").single() as TrayEntry.Group
        assertEquals(listOf(b, c), group.tabs)
    }
    @Test fun groupNameAloneDoesNotMatch() {
        assertTrue(filterTrayEntries(entries, "Work").isEmpty())
    }
    @Test fun noMatchIsEmpty() {
        assertTrue(filterTrayEntries(entries, "absent").isEmpty())
    }
    @Test fun privateEntriesUseSameFilterWithoutGroups() {
        assertEquals(listOf(TrayEntry.Single(c)), filterTrayEntries(listOf(TrayEntry.Single(b), TrayEntry.Single(c)), "mail"))
    }
}
