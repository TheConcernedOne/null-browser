/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.db

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.zen.browser.model.DownloadJob
import app.zen.browser.model.DownloadJobState
import app.zen.browser.model.RecentlyClosedTab
import app.zen.browser.model.Tab
import app.zen.browser.model.TabFolder
import app.zen.browser.model.toRecentlyClosed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class RecentlyClosedDaoTest {
    private lateinit var database: ZenDatabase
    private lateinit var dao: RecentlyClosedDao

    @Before fun openDatabase() {
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ZenDatabase::class.java)
            .allowMainThreadQueries().build()
        dao = database.recentlyClosedDao()
    }

    @After fun closeDatabase() = database.close()

    private fun tab(id: String, used: Long = 0) = Tab(id = id, url = "https://example.com/$id", lastAccessed = used)
    private fun closed(id: String, at: Long, used: Long = 0) = tab(id, used).toRecentlyClosed(at, null)!!
    private suspend fun ids() = dao.observeAll().first().map { it.id }

    @Test fun aClosedTabComesBackAsItWas() = runTest {
        val tab = Tab(id = "a", parentId = "group", title = "A", url = "https://a.example/", userAgent = "ua",
            sortOrder = 4, lastAccessed = 5, createdAt = 6)
        dao.insert(listOf(tab.toRecentlyClosed(closedAt = 7, sessionState = "state")!!))

        val row = dao.observeAll().first().single()
        assertEquals(tab, row.toTab())
        assertEquals("state", row.sessionState)
    }

    @Test fun aPrivateTabHasNoRow() = assertNull(tab("p").copy(isIncognito = true).toRecentlyClosed(1, null))

    @Test fun aHistoryTooLongForARowIsDropped() =
        assertNull(tab("a").toRecentlyClosed(1, "x".repeat(RecentlyClosedTab.MAX_STATE_CHARS + 1))!!.sessionState)

    @Test fun pruneKeepsTheNewestAndDropsTheOld() = runTest {
        dao.insert(listOf(closed("old", 10), closed("b1", 100, used = 1), closed("b2", 100, used = 2), closed("new", 200)))
        assertEquals(listOf("new", "b2", "b1", "old"), ids())

        dao.prune(limit = 25, olderThan = 50)
        assertEquals(listOf("new", "b2", "b1"), ids())
        dao.prune(limit = 2, olderThan = 50)
        assertEquals(listOf("new", "b2"), ids())
    }

    @Test fun historyDeletionReachesClosedTabs() = runTest {
        dao.insert(listOf(closed("a", 10), closed("b", 20), closed("c", 30), closed("d", 40)))
        dao.deleteSince(30)
        assertEquals(listOf("b", "a"), ids())
        dao.deleteUrl("https://example.com/a")
        assertEquals(listOf("b"), ids())
        dao.delete("b")
        assertEquals(emptyList<String>(), ids())
        dao.insert(listOf(closed("e", 50)))
        dao.clear()
        assertEquals(emptyList<String>(), ids())
    }

    @Test fun aDownloadJobIsUpdatedInPlace() = runTest {
        val jobs = database.downloadJobDao()
        val job = DownloadJob(id = "j", url = "https://example.com/f", fileName = "f", mimeType = "text/plain",
            destinationUri = "content://downloads/1", totalBytes = null, bytesDone = 1, validator = null,
            state = DownloadJobState.PAUSED)
        jobs.upsert(job)
        val later = job.copy(totalBytes = 9, bytesDone = 5, validator = "etag", state = DownloadJobState.CONNECTION_LOST)
        jobs.upsert(later)

        assertEquals(later, jobs.get("j"))
        assertEquals(listOf(later), jobs.observeAll().first())
        jobs.upsert(later.copy(sourceTabId = "t", sourceGroupId = "old"))
        jobs.keepSourceGroups()
        assertEquals("a closed tab's download keeps its group", "old", jobs.get("j")?.sourceGroupId)
        database.tabDao().insertTab(Tab(id = "t", parentId = "work"))
        jobs.keepSourceGroups()
        assertEquals("work", jobs.get("j")?.sourceGroupId)
        jobs.delete("j")
        assertNull(jobs.get("j"))
    }

    /** The passcode was switched off: the groups stay and are ordinary ones. */
    @Test fun unlockAllFoldersKeepsTheGroups() = runTest {
        val folders = database.folderDao()
        folders.insertFolder(TabFolder(id = "locked", title = "Locked", workspaceId = "w", isLocked = true))
        folders.insertFolder(TabFolder(id = "plain", title = "Plain", workspaceId = "w"))
        assertEquals(1, folders.unlockAllFolders())
        assertEquals(mapOf("locked" to false, "plain" to false), folders.getAllFolders("w").first().associate { it.id to it.isLocked })
    }
}
