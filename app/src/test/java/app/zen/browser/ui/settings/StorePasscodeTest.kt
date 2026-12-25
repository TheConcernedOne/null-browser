/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.settings

import android.app.Application
import androidx.lifecycle.LiveData
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.zen.browser.db.ZenDatabase
import app.zen.browser.model.TabFolder
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.prefs.PreferencesRepository
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class StorePasscodeTest {
    private lateinit var database: ZenDatabase
    private val folders get() = database.folderDao()

    /** Every write waits for [gate], and tells [reached] that it does. */
    private class SlowPrefs : PreferencesRepository {
        val values = mutableMapOf<String, Any>(PrefKeys.PRIVATE_TABS_PASSCODE to "hash")
        val reached = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        var full = false
        override fun <T> observe(key: String, defaultValue: T): LiveData<T> = throw UnsupportedOperationException()
        override suspend fun <T> update(key: String, value: T) { reached.complete(Unit); gate.await(); if (full) throw IOException("disk full"); values[key] = value as Any }
        @Suppress("UNCHECKED_CAST")
        override suspend fun <T> get(key: String, defaultValue: T): T = values[key] as T? ?: defaultValue
    }

    @Before fun open() {
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ZenDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After fun close() = database.close()

    private suspend fun groupLocked() = folders.getAllFolders("default").first().single().isLocked

    @Test fun turningItOffFinishesWhenTheScreenCloses() = runTest {
        folders.insertFolder(TabFolder(id = "g", title = "G", workspaceId = "default", isLocked = true))
        val prefs = SlowPrefs()
        val job = launch { storePasscode(prefs, folders, "") }
        prefs.reached.await()
        // A kill here leaves the passcode on and the groups ordinary, never the other way round.
        assertFalse(groupLocked())
        assertEquals("hash", prefs.values[PrefKeys.PRIVATE_TABS_PASSCODE])
        job.cancel()
        prefs.gate.complete(Unit)
        job.join()
        assertEquals("", prefs.values[PrefKeys.PRIVATE_TABS_PASSCODE])
    }

    @Test fun changingItKeepsTheGroupsLocked() = runTest {
        folders.insertFolder(TabFolder(id = "g", title = "G", workspaceId = "default", isLocked = true))
        val prefs = SlowPrefs().also { it.gate.complete(Unit) }
        assertTrue(storePasscode(prefs, folders, "new"))
        assertTrue(groupLocked())
        assertEquals("new", prefs.values[PrefKeys.PRIVATE_TABS_PASSCODE])
    }

    @Test fun aFailedWriteIsReportedAndKeepsTheLocks() = runTest {
        folders.insertFolder(TabFolder(id = "g", title = "G", workspaceId = "default", isLocked = true))
        val prefs = SlowPrefs().also { it.gate.complete(Unit); it.full = true }
        for (hash in listOf("", "new")) {
            assertFalse(storePasscode(prefs, folders, hash))
            assertTrue(groupLocked())
            assertEquals("hash", prefs.values[PrefKeys.PRIVATE_TABS_PASSCODE])
        }
    }
}
