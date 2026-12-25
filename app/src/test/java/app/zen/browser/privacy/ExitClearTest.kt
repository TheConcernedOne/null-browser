/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.privacy

import android.app.Application
import androidx.lifecycle.LiveData
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.zen.browser.db.ZenDatabase
import app.zen.browser.model.Tab
import app.zen.browser.model.TabFolder
import app.zen.browser.model.toRecentlyClosed
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.prefs.PreferencesRepository
import app.zen.browser.ui.main.ThumbnailStore
import app.zen.browser.ui.settings.SettingsViewModel.ClearTarget
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Quit and reopen in one process: old data goes, and the new run's tabs are never touched. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ExitClearTest {
    private class FakePrefs(val values: MutableMap<String, Any>) : PreferencesRepository {
        override fun <T> observe(key: String, defaultValue: T): LiveData<T> = throw UnsupportedOperationException()
        override suspend fun <T> update(key: String, value: T) { values[key] = value as Any }
        @Suppress("UNCHECKED_CAST")
        override suspend fun <T> get(key: String, defaultValue: T): T = values[key] as T? ?: defaultValue
    }

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val pending = File(context.noBackupFilesDir, "clear_pending")
    private val prefs = FakePrefs(
        mutableMapOf(PrefKeys.CLEAR_ON_EXIT to true, PrefKeys.CLEAR_ON_EXIT_DATA to setOf("history", "open_tabs")),
    )
    private lateinit var database: ZenDatabase
    private lateinit var exit: ExitClear
    private var calls = 0
    /** What the engine clear does on each call; the default succeeds. */
    private var engine: suspend (Int) -> List<ClearTarget> = { emptyList() }

    @Before fun open() {
        // Real time with runBlocking: a virtual clock would run into the start cap while Room is still working.
        Dispatchers.setMain(Dispatchers.Unconfined)
        database = Room.inMemoryDatabaseBuilder(context, ZenDatabase::class.java).allowMainThreadQueries().build()
        exit = ExitClear(context, database, prefs, ThumbnailStore(context)) { engine(++calls) }
    }

    @After fun close() {
        database.close()
        Dispatchers.resetMain()
    }

    private suspend fun start() = exit.startGate { }
    private suspend fun addTab(id: String) { database.tabDao().insertTab(Tab(id = id)) }
    private suspend fun tabIds() = database.tabDao().allTabs().map { it.id }.toSet()

    @Test fun reopeningDuringTheExitClearFinishesItBeforeTheNewRunStarts() = runBlocking<Unit> {
        engine = { call -> if (call == 1) awaitCancellation() else emptyList() }
        assertTrue(start())
        addTab("old")
        exit.leave()
        val exitJob = exit.clearIfPending()
        assertTrue(exitJob.isActive)

        assertTrue(start())
        assertTrue(exitJob.isCompleted)
        assertEquals(emptySet<String>(), tabIds())
        addTab("new")
        assertTrue(pending.exists()) // the new run's own flag
        assertEquals(setOf("new"), tabIds())
    }

    @Test fun aLateDestroyOfTheOldScreenLeavesTheNewRunAlone() = runBlocking<Unit> {
        assertTrue(start())
        addTab("old")
        exit.leave()
        assertTrue(start()) // the new screen starts before Android destroys the old one
        assertEquals(emptySet<String>(), tabIds())
        addTab("new")

        exit.clearIfPending().join()

        assertEquals(setOf("new"), tabIds())
        assertTrue(pending.exists())
    }

    @Test fun aFailedExitClearIsRetriedWhenReopenedInTheSameProcess() = runBlocking<Unit> {
        engine = { call -> if (call == 1) listOf(ClearTarget.HISTORY) else emptyList() }
        assertTrue(start())
        exit.leave()
        exit.clearIfPending().join()
        assertTrue(pending.exists())

        assertTrue(start())

        assertEquals(2, calls)
    }

    @Test fun aScreenRecreatedInTheSameProcessClearsNothing() = runBlocking<Unit> {
        assertTrue(start())
        addTab("mine")
        assertTrue(start()) // Android reclaimed the stopped screen; the user never left
        assertEquals(setOf("mine"), tabIds())
        assertEquals(0, calls)
    }

    @Test fun closingDuringTheStartClearLeavesItToTheNextStart() = runBlocking<Unit> {
        engine = { call -> if (call == 1) awaitCancellation() else emptyList() }
        exit.setEnabled(true) // the flag a killed run left behind
        addTab("old")
        val firstStart = launch(Dispatchers.Unconfined) { start() }
        assertEquals(1, calls)
        firstStart.cancelAndJoin()

        assertTrue(start())

        assertEquals(emptySet<String>(), tabIds())
    }

    @Test fun aThumbnailThatCannotBeDeletedKeepsItsTabForTheRetry() = runBlocking<Unit> {
        assertTrue(start())
        addTab("stuck")
        addTab("other")
        val picture = File(context.cacheDir, "thumbnails/stuck.webp")
        assertTrue(File(picture, "child").mkdirs()) // a folder with something in it: File.delete() returns false
        exit.leave()

        exit.clearIfPending().join()
        assertEquals(setOf("stuck"), tabIds())
        assertTrue(pending.exists())

        assertTrue(picture.deleteRecursively())
        assertTrue(start())
        assertEquals(emptySet<String>(), tabIds())
    }

    @Test fun picturesOfClosedTabsGoAndThoseOfKeptTabsStay() = runBlocking<Unit> {
        assertTrue(start())
        database.tabDao().insertTab(Tab(id = "pinned", isPinned = true))
        val folder = File(context.cacheDir, "thumbnails").apply { mkdirs() }
        val closed = File(folder, "closed.webp").apply { writeText("x") }
        val kept = File(folder, "pinned.webp").apply { writeText("x") }
        exit.leave()

        exit.clearIfPending().join()

        assertFalse(closed.exists())
        assertTrue(kept.exists())
        assertFalse(pending.exists())
    }

    /** Settings > Delete browsing data too, which is not followed by a start that would sweep them. */
    @Test fun clearingHistoryTakesPicturesOfClosedTabsAtOnce() = runBlocking<Unit> {
        addTab("open")
        database.recentlyClosedDao().insert(listOf(
            Tab(id = "closed", url = "https://closed.example/").toRecentlyClosed(closedAt = 1, sessionState = null)!!))
        val folder = File(context.cacheDir, "thumbnails").apply { mkdirs() }
        listOf("open", "closed").forEach { File(folder, "$it.webp").writeText("x") }

        assertTrue(clearHistory(database, ThumbnailStore(context)))

        assertFalse(File(folder, "closed.webp").exists())
        assertTrue(File(folder, "open.webp").exists())
        assertTrue(database.recentlyClosedDao().observeAll().first().isEmpty())
        assertEquals(setOf("open"), tabIds())
    }

    @Test fun lockedGroupsLoseTheirTabsPicturesAndClosedTabsToo() = runBlocking<Unit> {
        assertTrue(start())
        database.folderDao().insertFolder(TabFolder(id = "locked", title = "Locked", isLocked = true))
        database.folderDao().insertFolder(TabFolder(id = "plain", title = "Plain"))
        database.tabDao().insertTab(Tab(id = "in-locked", parentId = "locked"))
        database.tabDao().insertTab(Tab(id = "in-plain", parentId = "plain"))
        database.recentlyClosedDao().insert(listOf(
            Tab(id = "closed", url = "https://closed.example/").toRecentlyClosed(closedAt = 1, sessionState = null)!!))
        val picture = File(context.cacheDir, "thumbnails/in-locked.webp").apply { parentFile!!.mkdirs(); writeText("x") }
        prefs.update(PrefKeys.PRIVATE_TABS_PASSCODE, "hash")
        exit.leave()
        exit.clearIfPending().join()
        assertEquals(emptySet<String>(), tabIds())
        assertFalse(picture.exists())
        assertTrue(database.recentlyClosedDao().observeAll().first().isEmpty())
    }

    /** BUG-060: a clear the engine has started goes on after its caller gave up, and would delete the new run's data. */
    @Test fun theGateStaysClosedUntilTheEngineHasAnswered() = runBlocking<Unit> {
        lateinit var answer: Continuation<List<ClearTarget>>
        engine = { call -> if (call == 1) untilAnswered { answer = it } else emptyList() }
        assertTrue(start())
        addTab("old")
        exit.leave()
        exit.clearIfPending()
        val shown = mutableListOf<Boolean>()

        val gate = async(Dispatchers.Unconfined) { exit.startGate { shown += it } }
        assertTrue(gate.isActive)
        assertEquals(listOf(true), shown) // the ring, not an empty browser
        assertEquals(1, calls)

        answer.resume(emptyList())
        assertTrue(gate.await())
        assertEquals(2, calls)
        assertEquals(false, shown.last())
        assertEquals(emptySet<String>(), tabIds())
    }

    /** An engine that never answers must not lock the user out: the app restarts, and that start opens without the clear. */
    @Test fun anEngineThatNeverAnswersRestartsTheApp() = runBlocking<Unit> {
        val restarted = CompletableDeferred<Unit>()
        val hung = ExitClear(context, database, prefs, ThumbnailStore(context), stuckAfterMs = 50, restart = { restarted.complete(Unit) }) {
            awaitCancellation()
        }
        hung.setEnabled(true) // the flag a killed run left behind
        addTab("old")
        val gate = launch(Dispatchers.Unconfined) { hung.startGate { } }
        restarted.await()
        assertTrue(gate.isActive) // nothing was restored beside the running clear
        gate.cancelAndJoin()

        assertFalse(start()) // the new process
        assertEquals(0, calls)
        assertEquals(setOf("old"), tabIds())

        exit.leave()
        assertTrue(start()) // and the start after that clears
        assertEquals(1, calls)
        assertEquals(emptySet<String>(), tabIds())
    }

    @Test fun switchingTheSettingOffStopsARunningExitClear() = runBlocking<Unit> {
        engine = { awaitCancellation() }
        assertTrue(start())
        addTab("kept")
        exit.leave()
        val exitJob = exit.clearIfPending()
        prefs.update(PrefKeys.CLEAR_ON_EXIT, false)
        exit.setEnabled(false)
        exitJob.join()

        assertTrue(start())

        assertEquals(setOf("kept"), tabIds())
        assertFalse(pending.exists())
    }
}
