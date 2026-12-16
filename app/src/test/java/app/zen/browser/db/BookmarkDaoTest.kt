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
}
