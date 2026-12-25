/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.zen.browser.db.RecentlyClosedDao
import app.zen.browser.db.ZenDatabase
import app.zen.browser.model.Tab
import app.zen.browser.model.toRecentlyClosed
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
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

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class RecentlyClosedStoreTest {
    private lateinit var database: ZenDatabase
    private lateinit var dao: RecentlyClosedDao
    private var now = DAY * 100

    @Before fun open() {
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ZenDatabase::class.java)
            .allowMainThreadQueries().build()
        dao = database.recentlyClosedDao()
    }

    @After fun close() = database.close()

    private val store get() = RecentlyClosedStore(dao) { now }
    private fun tab(id: String, used: Long = 0, private: Boolean = false) =
        Tab(id = id, url = "https://example.com/$id", lastAccessed = used, isIncognito = private)
    private suspend fun ids() = store.tabs.first().map { it.id }

    @Test fun lastTwentyFiveStayAndOlderOnesGo() = runTest {
        (1..30).forEach { n -> now += 1000; store.add(listOf(tab("t$n") to null)) }
        assertEquals((30 downTo 6).map { "t$it" }, ids())
    }

    @Test fun nothingOlderThanThirtyDaysSurvivesTheStartPrune() = runTest {
        store.add(listOf(tab("old") to null))
        now += 29 * DAY
        store.add(listOf(tab("new") to null))
        now += 2 * DAY
        assertEquals(setOf("old"), store.prune())
        assertEquals(listOf("new"), ids())
    }

    /** Nothing else is closed for a month, so no prune has run. */
    @Test fun anExpiredTabIsNeitherListedNorReopened() = runTest {
        store.add(listOf(tab("old") to null))
        now += 30 * DAY
        assertEquals(listOf("old"), ids())
        assertEquals("old", store.get("old")!!.id)
        now += 1
        assertEquals(emptyList<String>(), ids())
        assertNull(store.get("old"))
    }

    @Test fun anEntryLeavesTheOpenListWhenItExpires() = runTest {
        store.add(listOf(tab("old") to null))
        now += DAY
        store.add(listOf(tab("new") to null))
        now += 29 * DAY
        // Nothing is written: only the clock moves on, past the 30 days of "old".
        val lists = store.tabs.onEach { now += 1 }.take(2).toList()
        assertEquals(listOf(listOf("new", "old"), listOf("new")), lists.map { list -> list.map { it.id } })
    }

    /** A crafted backup can hold any time. The clock ends the endless flow: after five minutes, or when it is read in a loop. */
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun aClosingTimeInTheFutureDoesNotKeepTheListBusy() = runTest {
        for (closedAt in listOf(Long.MAX_VALUE, Long.MAX_VALUE - RECENTLY_CLOSED_MAX_AGE_MS, now + DAY)) {
            dao.clear()
            dao.insert(listOf(tab("a").toRecentlyClosed(closedAt, null)!!))
            val end = testScheduler.currentTime + 5 * 60_000
            var reads = 0
            val watched = RecentlyClosedStore(dao) {
                check(++reads <= 100 && testScheduler.currentTime < end)
                now
            }
            assertTrue(runCatching { watched.tabs.collect {} }.isFailure)
            assertTrue("$closedAt: $reads reads", reads in 5..100)
        }
    }

    @Test fun aClosedTabJoinsTheListInTheSameWrite() = runTest {
        val essential = tab("e").copy(isEssential = true)
        database.tabDao().insertTabs(listOf(tab("a"), tab("locked"), tab("stays"), essential))
        store.add(listOf(tab("a") to "s"), closing = listOf("a", "locked", "e"))
        assertEquals(listOf("a"), ids()) // the locked one closes without a row
        assertEquals(setOf("stays", "e"), database.tabDao().allTabs().map { it.id }.toSet())
    }

    @Test fun aCloseThatFailsHalfwayChangesNothing() = runTest {
        database.tabDao().insertTab(tab("a"))
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail BEFORE DELETE ON tabs BEGIN SELECT RAISE(ABORT, 'disk full'); END")
        assertTrue(runCatching { store.add(listOf(tab("a") to "s"), closing = listOf("a")) }.isFailure)
        assertEquals(emptyList<String>(), ids())
        assertEquals(listOf("a"), database.tabDao().allTabs().map { it.id })
    }

    @Test fun aBatchKeepsTheMostRecentlyUsedFirstAndReportsWhatLeft() = runTest {
        val change = store.add(listOf(tab("a", 1) to null, tab("b", 3) to "s", tab("c", 2) to null, tab("p", 9, private = true) to null))
        assertEquals(emptySet<String>(), change.before)
        assertEquals(setOf("a", "b", "c"), change.after)
        assertEquals(listOf("b", "c", "a"), ids())
        assertEquals("s", store.get("b")!!.sessionState)
    }

    /** BUG-061: the row went first, so a kill before the tab was stored lost both. */
    @Test fun aReopenedTabLeavesTheListInTheSameWrite() = runTest {
        store.add(listOf(tab("a") to "s", tab("b") to null))
        val stored = store.get("a")!!.toTab()
        assertEquals(listOf("b", "a").toSet(), ids().toSet()) // reading it takes nothing away
        store.reopen(listOf(stored))
        assertEquals(listOf("b"), ids())
        assertEquals(listOf(stored), database.tabDao().allTabs())
        store.reopen(emptyList())
    }

    @Test fun aFailedReopenKeepsTheRow() = runTest {
        store.add(listOf(tab("a") to "s"))
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail BEFORE DELETE ON recently_closed BEGIN SELECT RAISE(ABORT, 'disk full'); END")
        assertTrue(runCatching { store.reopen(listOf(store.get("a")!!.toTab())) }.isFailure)
        assertEquals(listOf("a"), ids())
        assertTrue(database.tabDao().allTabs().isEmpty())
    }

    @Test fun reopeningATabThatBecameAnEssentialLeavesItAlone() = runTest {
        val essential = tab("a").copy(isEssential = true)
        database.tabDao().insertTab(essential)
        store.reopen(listOf(tab("a")))
        assertEquals(listOf(essential), database.tabDao().allTabs())
    }

    @Test fun historyRangeAndAddressReachClosedTabs() = runTest {
        now = 100; store.add(listOf(tab("a") to null))
        now = 200; store.add(listOf(tab("b") to null, tab("c") to "{\"u\":\"https:\\/\\/example.com\\/b\"}"))
        assertEquals(setOf("b"), store.forgetUrl("https://example.com/b"))
        assertNull(dao.get("c")!!.sessionState) // passed through the address: the row stays, its history goes
        assertEquals(setOf("c"), store.deleteSince(150))
        assertEquals(listOf("a"), ids())
        assertEquals(setOf("a"), store.deleteSince(null))
        assertEquals(emptyList<String>(), ids())
    }

    /** The caller deletes the pictures of what it gets back; the saved page history goes with the row. */
    @Test fun lockingAGroupTakesItsClosedTabsAway() = runTest {
        store.add(listOf("a" to "locked", "b" to "plain", "c" to null).map { (id, group) -> tab(id).copy(parentId = group) to "state" })
        assertEquals(setOf("a"), store.deleteGroups(setOf("locked", "other")))
        assertNull(dao.get("a"))
        assertEquals(setOf("b", "c"), ids().toSet())
        assertEquals(emptySet<String>(), store.deleteGroups(setOf("locked")))
    }

    private companion object { const val DAY = 24L * 60 * 60 * 1000 }
}
