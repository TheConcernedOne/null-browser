/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.db

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.zen.browser.model.Tab
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class TabDaoTest {
    private lateinit var database: ZenDatabase
    private lateinit var dao: TabDao

    @Before
    fun openDatabase() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            ZenDatabase::class.java,
        ).allowMainThreadQueries().build()
        dao = database.tabDao()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun getTabsByWorkspace_filtersAndOrdersBySortOrderThenMostRecentAccess() = runTest {
        val later = Tab(id = "a3", workspaceId = "A", sortOrder = 2, lastAccessed = 300L)
        val older = Tab(id = "a1", workspaceId = "A", sortOrder = 1, lastAccessed = 100L)
        val newer = Tab(id = "a2", workspaceId = "A", sortOrder = 1, lastAccessed = 200L)
        dao.insertTab(later)
        dao.insertTab(Tab(id = "b1", workspaceId = "B"))
        dao.insertTab(older)
        dao.insertTab(newer)

        assertEquals(listOf(newer, older, later), dao.getTabsByWorkspace("A").first())
    }

    @Test
    fun singleColumnWrites_doNotClobberEachOther() = runTest {
        dao.insertTab(Tab(id = "t", workspaceId = "A", url = "about:blank", title = "New Tab"))

        dao.setTabUrl("t", "https://example.com/", 500L)
        dao.setTabTitle("t", "Example")
        dao.setTabFavicon("t", "https://example.com/favicon.ico")

        val tab = dao.getTabsByWorkspace("A").first().single()
        assertEquals("https://example.com/", tab.url)
        assertEquals("Example", tab.title)
        assertEquals("https://example.com/favicon.ico", tab.faviconUrl)
        assertEquals(500L, tab.lastAccessed)
    }

    @Test
    fun closeTab_keepsATabThatBecameAnEssential() = runTest {
        dao.insertTab(Tab(id = "plain", workspaceId = "A"))
        dao.insertTab(Tab(id = "essential", workspaceId = "A", isEssential = true))

        dao.closeTab("plain")
        dao.closeTab("essential")

        assertEquals(listOf("essential"), dao.allTabs().map { it.id })
    }

    @Test
    fun setTabPlace_movesATabToEssentialsWithoutTouchingItsPage() = runTest {
        val tab = Tab(id = "t", workspaceId = "A", url = "https://example.com/", title = "Example", isPinned = true, parentId = "g")
        dao.insertTab(tab)

        dao.setTabPlace("t", isEssential = true, homeUrl = "https://example.com/", isPinned = false, parentId = null)
        dao.setTabUrl("t", "https://example.com/deep", tab.lastAccessed)

        assertEquals(
            tab.copy(isEssential = true, homeUrl = "https://example.com/", isPinned = false, parentId = null, url = "https://example.com/deep"),
            dao.allTabs().single(),
        )
    }

    @Test
    fun deleteTabsByWorkspace_removesOnlyTabsInThatWorkspace() = runTest {
        val otherTab = Tab(id = "b1", workspaceId = "B")
        dao.insertTab(Tab(id = "a1", workspaceId = "A"))
        dao.insertTab(otherTab)
        dao.insertTab(Tab(id = "a2", workspaceId = "A"))

        val deleted = dao.deleteTabsByWorkspace("A")

        assertEquals(2, deleted)
        assertEquals(emptyList<Tab>(), dao.getTabsByWorkspace("A").first())
        assertEquals(listOf(otherTab), dao.getTabsByWorkspace("B").first())
    }
}
