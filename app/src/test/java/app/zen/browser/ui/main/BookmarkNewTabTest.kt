/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import android.app.Application
import androidx.lifecycle.LiveData
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.zen.browser.db.BookmarkDao
import app.zen.browser.db.ZenDatabase
import app.zen.browser.model.Bookmark
import app.zen.browser.model.BookmarkFolder
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.prefs.PreferencesRepository
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The new tab's bookmark block and the star's folder rules (private tabs leave no folder trace). */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class BookmarkNewTabTest {
    private class FakePrefs(val values: MutableMap<String, Any> = mutableMapOf()) : PreferencesRepository {
        var reads = 0
        override fun <T> observe(key: String, defaultValue: T): LiveData<T> = throw UnsupportedOperationException()
        override suspend fun <T> update(key: String, value: T) { values[key] = value as Any }
        @Suppress("UNCHECKED_CAST")
        override suspend fun <T> get(key: String, defaultValue: T): T { reads++; return values[key] as T? ?: defaultValue }
    }

    private lateinit var database: ZenDatabase
    private lateinit var dao: BookmarkDao
    private val prefs = FakePrefs()
    private lateinit var actions: BookmarkActions

    @Before fun open() {
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ZenDatabase::class.java)
            .allowMainThreadQueries().build()
        dao = database.bookmarkDao()
        actions = BookmarkActions(dao, prefs)
    }

    @After fun close() { database.close() }

    private val reading = BookmarkFolder("r", "Reading", 0, 1)
    private fun bm(n: Int, folder: String? = null) = Bookmark("https://s$n.example/", "Site $n", n.toLong(), folder)

    @Test fun noBookmarksNoBlock() = assertNull(newTabBookmarks(emptyList(), listOf(reading), "r"))

    /** Settings > Tabs > New tab page > Bookmarks. */
    @Test fun theBookmarksPageShowsTheNewestFive() {
        assertNull(bookmarksPage(emptyList(), listOf(reading), "r"))
        val all = (9 downTo 1).map { bm(it, folder = if (it % 2 == 0) "r" else null) }
        assertEquals(NewTabBookmarksData("Bookmarks", all.take(5)), bookmarksPage(all, listOf(reading), ""))
        assertEquals(NewTabBookmarksData("Reading", all.filter { it.folderId == "r" }), bookmarksPage(all, listOf(reading), "r"))
        assertEquals("gone folder", "Bookmarks", bookmarksPage(all, emptyList(), "r")!!.folderName)
        assertEquals(NewTabChoice.ESSENTIALS, NewTabChoice.fromPref("later"))
    }

    @Test fun noFolderChosenIsTheSingleRow() {
        val data = newTabBookmarks(listOf(bm(1)), listOf(reading), "")!!
        assertNull(data.folderName); assertTrue(data.rows.isEmpty())
    }

    @Test fun chosenFolderShowsItsNewestRowsOnly() {
        val all = listOf(bm(5, "r"), bm(4), bm(3, "r"), bm(2, "r"), bm(1, "r"))
        val data = newTabBookmarks(all, listOf(reading), "r", maxRows = 2)!!
        assertEquals("Reading", data.folderName)
        assertEquals(listOf(5, 3), data.rows.map { it.createdAt.toInt() })
    }

    @Test fun deletedOrEmptyChosenFolderFallsBack() {
        assertNull(newTabBookmarks(listOf(bm(1, "r")), emptyList(), "r")!!.folderName)
        assertNull(newTabBookmarks(listOf(bm(1)), listOf(reading), "r")!!.folderName)
    }

    @Test fun rowBudgetFollowsTheSpec() {
        assertEquals(2, newTabBookmarkRows(hasEssentials = true, fontScale = 1f))
        assertEquals(4, newTabBookmarkRows(hasEssentials = false, fontScale = 1f))
        assertEquals(1, newTabRecentRows(hasEssentials = true, fontScale = 1f))
        assertEquals(2, newTabRecentRows(hasEssentials = false, fontScale = 1f))
        for (scale in listOf(1.3f, 2f)) for (e in listOf(true, false)) {
            assertEquals(2, newTabBookmarkRows(e, scale)); assertEquals(2, newTabRecentRows(e, scale))
        }
    }

    @Test fun starSavesToTheLastFolderAndUndoRestoresItsFolder() = runTest {
        val folder = dao.createFolder("Reading", 1)!!
        prefs.values[PrefKeys.BOOKMARKS_LAST_FOLDER] = folder.id
        val saved = actions.star("https://a.example/", "A", isPrivate = false, now = 5)
        assertEquals("Reading", saved.folderName)
        assertEquals(folder.id, dao.get("https://a.example/")?.folderId)
        val removed = actions.star("https://a.example/", "A", isPrivate = false, now = 6)
        assertNull(dao.get("https://a.example/"))
        actions.undo(removed)
        assertEquals(folder.id, dao.get("https://a.example/")?.folderId)
    }

    @Test fun privateStarSavesToTheTopLevelAndTouchesNoPreference() = runTest {
        val folder = dao.createFolder("Reading", 1)!!
        prefs.values[PrefKeys.BOOKMARKS_LAST_FOLDER] = folder.id
        val saved = actions.star("https://p.example/", "P", isPrivate = true, now = 5)
        assertNull(saved.folderName); assertNull(dao.get("https://p.example/")?.folderId)
        assertEquals(0, prefs.reads)
        actions.edit("https://p.example/", "P2", folderId = null, isPrivate = true)
        assertEquals(folder.id, prefs.values[PrefKeys.BOOKMARKS_LAST_FOLDER])
        assertEquals("P2", dao.get("https://p.example/")?.title)
    }

    @Test fun deletedLastFolderFallsBackToTheTopLevel() = runTest {
        val folder = dao.createFolder("Reading", 1)!!
        prefs.values[PrefKeys.BOOKMARKS_LAST_FOLDER] = folder.id
        dao.deleteFolderKeepBookmarks(folder.id)
        actions.star("https://a.example/", "A", isPrivate = false, now = 5)
        assertNull(dao.get("https://a.example/")?.folderId)
    }

    @Test fun doneRemembersTheFolderAndMoveUndoPutsItBack() = runTest {
        val folder = dao.createFolder("Reading", 1)!!
        actions.star("https://a.example/", "A", isPrivate = false, now = 5)
        actions.edit("https://a.example/", " New ", folder.id, isPrivate = false)
        assertEquals("New", dao.get("https://a.example/")?.title)
        assertEquals(folder.id, prefs.values[PrefKeys.BOOKMARKS_LAST_FOLDER])
        assertNull(actions.move("https://a.example/", folder.id)) // already there: no-op
        val moved = actions.move("https://a.example/", null)!!
        assertNull(dao.get("https://a.example/")?.folderId)
        actions.undo(moved)
        assertEquals(folder.id, dao.get("https://a.example/")?.folderId)
    }
}
