/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.db

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.zen.browser.model.HistoryEntry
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
class HistoryDaoTest {
    private lateinit var database: ZenDatabase
    private lateinit var dao: HistoryDao

    @Before
    fun openDatabase() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            ZenDatabase::class.java,
        ).allowMainThreadQueries().build()
        dao = database.historyDao()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun repeatVisit_incrementsOneRowAndPreservesTitle() = runTest {
        val url = "https://example.com/"
        dao.recordVisit(url, 100L)
        assertNull(dao.observeAll().first().single().title)
        dao.updateTitle(url, "Example")
        dao.recordVisit(url, 300L)

        assertEquals(listOf(HistoryEntry(url, "Example", 300L, 2)), dao.observeAll().first())
    }

    @Test
    fun updateTitle_changesOnlyTheMatchingUrl() = runTest {
        dao.recordVisit("https://example.com/", 100L)
        dao.recordVisit("https://other.com/", 200L)
        dao.updateTitle("https://example.com/", "A new title")

        assertEquals(
            listOf(HistoryEntry("https://other.com/", null, 200L), HistoryEntry("https://example.com/", "A new title", 100L)),
            dao.observeAll().first(),
        )
    }

    @Test
    fun observeAll_ordersByNewestVisitIncludingRevisits() = runTest {
        dao.recordVisit("https://older.com/", 100L)
        dao.recordVisit("https://newer.com/", 200L)
        assertEquals(listOf("https://newer.com/", "https://older.com/"), dao.observeAll().first().map { it.url })

        dao.recordVisit("https://older.com/", 300L)
        assertEquals(listOf("https://older.com/", "https://newer.com/"), dao.observeAll().first().map { it.url })
    }

    @Test
    fun search_matchesTitleAndUrlIgnoringCaseAndOrdersNewestFirst() = runTest {
        dao.recordVisit("https://other.com/", 100L)
        dao.updateTitle("https://other.com/", "EXAMPLE guide")
        dao.recordVisit("https://Example.com/Path", 200L)
        dao.recordVisit("https://unrelated.com/", 300L)

        assertEquals(
            listOf("https://Example.com/Path", "https://other.com/"),
            dao.search("eXaMpLe").first().map { it.url },
        )
        assertEquals(listOf("https://Example.com/Path"), dao.search("pAtH").first().map { it.url })
        assertEquals(emptyList<HistoryEntry>(), dao.search("missing").first())
    }

    @Test
    fun search_treatsPercentAndUnderscoreAsLiteralText() = runTest {
        dao.recordVisit("https://example.com/a_b", 100L)
        dao.updateTitle("https://example.com/a_b", "100% useful")
        dao.recordVisit("https://other.com/", 200L)

        assertEquals(listOf("https://example.com/a_b"), dao.search("_").first().map { it.url })
        assertEquals(listOf("https://example.com/a_b"), dao.search("%").first().map { it.url })
    }

    @Test
    fun delete_removesOnlyTheMatchingUrl() = runTest {
        dao.recordVisit("https://example.com/", 100L)
        dao.recordVisit("https://other.com/", 200L)
        dao.delete("https://example.com/")

        assertEquals(listOf(HistoryEntry("https://other.com/", null, 200L)), dao.observeAll().first())
    }

    @Test
    fun deleteSince_includesTheBoundaryAndKeepsOlderEntries() = runTest {
        dao.recordVisit("https://older.com/", 199L)
        dao.recordVisit("https://boundary.com/", 200L)
        dao.recordVisit("https://newer.com/", 201L)

        dao.deleteSince(200L)

        assertEquals(listOf(HistoryEntry("https://older.com/", null, 199L)), dao.observeAll().first())
        assertEquals(emptyList<HistoryEntry>(), dao.search("boundary").first())
    }

    @Test
    fun deleteSince_usesTheMostRecentVisitAndAllowsNewVisits() = runTest {
        dao.recordVisit("https://revisited.com/", 100L)
        dao.recordVisit("https://revisited.com/", 300L)
        dao.recordVisit("https://older.com/", 150L)

        dao.deleteSince(200L)
        dao.recordVisit("https://revisited.com/", 400L)

        assertEquals(
            listOf(HistoryEntry("https://revisited.com/", null, 400L), HistoryEntry("https://older.com/", null, 150L)),
            dao.observeAll().first(),
        )
    }

    @Test
    fun deleteAll_removesEveryEntryAndCanBeRepeatedOnAnEmptyTable() = runTest {
        dao.recordVisit("https://example.com/", 100L)
        dao.updateTitle("https://example.com/", "Example")
        dao.recordVisit("https://other.com/", 200L)

        dao.deleteAll()
        dao.deleteAll()

        assertEquals(emptyList<HistoryEntry>(), dao.observeAll().first())
        assertEquals(emptyList<HistoryEntry>(), dao.search("Example").first())
        dao.recordVisit("https://example.com/", 300L)
        assertEquals(listOf(HistoryEntry("https://example.com/", null, 300L)), dao.observeAll().first())
    }

    @Test
    fun observeCount_countsRowsWithoutLoadingThem() = runTest {
        assertEquals(0, dao.observeCount().first())

        dao.recordVisit("https://one.com/", 100L)
        dao.recordVisit("https://two.com/", 200L)
        dao.recordVisit("https://one.com/", 300L)
        assertEquals(2, dao.observeCount().first())

        dao.delete("https://one.com/")
        assertEquals(1, dao.observeCount().first())
    }
}
