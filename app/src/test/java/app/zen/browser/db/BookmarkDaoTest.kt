/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.db

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.zen.browser.model.Bookmark
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class BookmarkDaoTest {
    private lateinit var database: ZenDatabase
    private lateinit var dao: BookmarkDao

    @Before fun openDatabase() {
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ZenDatabase::class.java)
            .allowMainThreadQueries().build()
        dao = database.bookmarkDao()
    }

    @After fun closeDatabase() { database.close() }

    @Test fun savedPagesAreOrderedSearchableAndUniqueByUrl() = runTest {
        dao.add(Bookmark("https://old.example/", "Old", 10))
        dao.add(Bookmark("https://example.com/", "GIT guide", 20))
        dao.add(Bookmark("https://git.example/", "Code", 30))
        assertEquals(listOf(30L, 20L, 10L), dao.observeAll().first().map { it.createdAt })
        assertEquals(listOf("Code", "GIT guide"), dao.search("gIt").first().map { it.title })
        assertTrue(dao.search("%").first().isEmpty())
        dao.add(Bookmark("https://git.example/", "Updated", 40))
        assertEquals(3, dao.observeAll().first().size)
        assertEquals("Updated", dao.get("https://git.example/")?.title)
    }

    @Test fun deleteAndUndoPreserveTheOriginalBookmark() = runTest {
        val bookmark = Bookmark("https://example.com/", "Example", 10)
        assertFalse(dao.isBookmarked(bookmark.url).first())
        dao.add(bookmark)
        assertTrue(dao.isBookmarked(bookmark.url).first())
        dao.delete(bookmark.url)
        assertFalse(dao.isBookmarked(bookmark.url).first())
        dao.add(bookmark)
        assertEquals(bookmark, dao.observeAll().first().single())
    }

    @Test fun foldersAreCreatedRenamedAndRefusedWhenBlankDuplicateOrOverTheCap() = runTest {
        val reading = dao.createFolder("  Reading ", 1)!!
        assertEquals("Reading", reading.name)
        assertNull(dao.createFolder("   ", 2))
        assertNull(dao.createFolder("READING", 2))
        assertNull(dao.createFolder("x".repeat(41), 2))
        val recipes = dao.createFolder("Recipes", 3)!!
        assertFalse(dao.renameFolder(recipes.id, "reading"))
        assertTrue(dao.renameFolder(reading.id, "READING")) // its own name in another case is fine
        assertTrue(dao.renameFolder(recipes.id, "Food"))
        assertFalse(dao.renameFolder("missing", "Anything"))
        assertEquals(listOf("READING", "Food"), dao.folders().map { it.name })
        for (i in 3..50) assertNotNull(dao.createFolder("F$i", 4))
        assertNull(dao.createFolder("One too many", 5))
    }

    @Test fun movingFoldersRenumbersAndStopsAtTheEnds() = runTest {
        val a = dao.createFolder("A", 1)!!
        val b = dao.createFolder("B", 1)!!
        val c = dao.createFolder("C", 1)!!
        assertEquals(2, dao.moveFolder(c.id, -1))
        assertEquals(listOf("A", "C", "B"), dao.folders().map { it.name })
        assertNull(dao.moveFolder(a.id, -1))
        assertNull(dao.moveFolder(b.id, 1))
        assertEquals(listOf(0, 1, 2), dao.folders().map { it.sortOrder })
    }

    @Test fun moveGroupsCountsAndDanglingFolderReadsAsTopLevel() = runTest {
        val reading = dao.createFolder("Reading", 1)!!
        dao.add(Bookmark("https://a.example/", "A", 10))
        dao.add(Bookmark("https://b.example/", "B", 20, reading.id))
        dao.add(Bookmark("https://c.example/", "C", 30, "gone-after-restore"))
        dao.moveToFolder("https://a.example/", reading.id)
        assertEquals(listOf("https://c.example/"), dao.observeTopLevel().first().map { it.url })
        assertEquals(listOf("https://b.example/", "https://a.example/"), dao.observeInFolder(reading.id).first().map { it.url })
        assertEquals(2, dao.countByFolder(reading.id))
        assertEquals(listOf(FolderCount(reading.id, 2), FolderCount("gone-after-restore", 1)).toSet(), dao.observeFolderCounts().first().toSet())
        dao.moveToFolder("https://a.example/", null)
        assertEquals(1, dao.countByFolder(reading.id))
    }

    @Test fun searchLooksThroughEveryFolderAndNamesThem() = runTest {
        val reading = dao.createFolder("Reading", 1)!!
        dao.add(Bookmark("https://a.example/", "Kotlin loose", 10))
        dao.add(Bookmark("https://b.example/", "Kotlin filed", 20, reading.id))
        dao.add(Bookmark("https://c.example/", "Kotlin orphan", 5, "gone"))
        assertEquals(
            listOf("Kotlin filed" to "Reading", "Kotlin loose" to null, "Kotlin orphan" to null),
            dao.searchWithFolder("kotlin").first().map { it.bookmark.title to it.folderName },
        )
    }

    @Test fun deleteFolderKeepsOrRemovesItsBookmarksAndUndoRestoresThem() = runTest {
        val reading = dao.createFolder("Reading", 1)!!
        val other = dao.createFolder("Other", 2)!!
        val a = Bookmark("https://a.example/", "A", 10, reading.id)
        val b = Bookmark("https://b.example/", "B", 20, reading.id)
        val c = Bookmark("https://c.example/", "C", 30, other.id)
        dao.addAll(listOf(a, b, c))
        dao.deleteFolderKeepBookmarks(reading.id)
        assertEquals(listOf(other), dao.folders())
        assertNull(dao.get(a.url)?.folderId)
        assertEquals(other.id, dao.get(c.url)?.folderId)
        assertTrue(dao.restoreFolder(reading, listOf(a, b))) // undo
        assertEquals(listOf(reading.id, other.id), dao.folders().map { it.id })
        assertEquals(reading.id, dao.get(a.url)?.folderId)
        assertEquals(reading.id, dao.get(b.url)?.folderId)
        dao.deleteFolderWithBookmarks(reading.id)
        assertNull(dao.get(a.url))
        assertNull(dao.get(b.url))
        assertNotNull(dao.get(c.url))
        dao.restoreFolder(reading, listOf(a, b))
        assertEquals(reading.id, dao.get(b.url)?.folderId)
    }

    @Test fun deletingAFolderReturnsTheRowsItTookAndUndoKeepsNewerOnes() = runTest {
        val reading = dao.createFolder("Reading", 1)!!
        val a = Bookmark("https://a.example/", "A", 10, reading.id)
        val b = Bookmark("https://b.example/", "B", 20, reading.id)
        dao.addAll(listOf(a, b))
        val deleted = dao.deleteFolderWithBookmarks(reading.id)
        assertEquals(setOf(a, b), deleted.toSet())
        val starredAgain = Bookmark(a.url, "Starred again", 99)
        dao.add(starredAgain)
        assertTrue(dao.restoreFolder(reading, deleted))
        assertEquals(starredAgain, dao.get(a.url))
        assertEquals(b, dao.get(b.url))

        // Keeping the bookmarks: one moved elsewhere meanwhile stays there, the untouched one goes back.
        dao.add(a)
        val other = dao.createFolder("Other", 2)!!
        val kept = dao.deleteFolderKeepBookmarks(reading.id)
        assertEquals(setOf(a, b), kept.toSet())
        dao.moveToFolder(a.url, other.id)
        assertTrue(dao.restoreFolder(reading, kept))
        assertEquals(other.id, dao.get(a.url)?.folderId)
        assertEquals(b, dao.get(b.url))
    }

    @Test fun addIfAbsentNeverOverwritesAnExistingRowOrItsFolder() = runTest {
        val reading = dao.createFolder("Reading", 1)!!
        dao.add(Bookmark("https://a.example/", "Mine", 10, reading.id))
        assertEquals(-1L, dao.addIfAbsent(Bookmark("https://a.example/", "Star", 99)))
        assertEquals(Bookmark("https://a.example/", "Mine", 10, reading.id), dao.get("https://a.example/"))
        assertNotEquals(-1L, dao.addIfAbsent(Bookmark("https://new.example/", "New", 1)))
    }

    @Test fun undoDoesNotBypassTheNameRuleOrTheCap() = runTest {
        val reading = dao.createFolder("Reading", 1)!!
        val a = Bookmark("https://a.example/", "A", 10, reading.id)
        dao.add(a)
        dao.deleteFolderWithBookmarks(reading.id)
        dao.createFolder("reading", 2)!! // the name is taken meanwhile
        assertFalse(dao.restoreFolder(reading, listOf(a)))
        assertEquals(1, dao.folders().size)
        assertNull(dao.get(a.url)?.folderId) // back at the top level, never dangling
        dao.deleteFolderKeepBookmarks(dao.folders().single().id)
        for (i in 1..50) dao.createFolder("F$i", 3)
        assertFalse(dao.restoreFolder(reading, listOf(a)))
        assertEquals(50, dao.folders().size)
    }
}
