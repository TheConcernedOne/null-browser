/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.zen.browser.db.ZenDatabase
import app.zen.browser.model.TabFolder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class RemoveGroupLockTest {
    private lateinit var database: ZenDatabase
    private val folders get() = database.folderDao()
    private val locks = TabLocks("hash", lockAllPrivate = false)

    @Before fun open() {
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ZenDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After fun close() = database.close()

    @Test fun aStoredChangeRemovesTheLock() = runTest {
        folders.insertFolder(TabFolder(id = "g", title = "G", workspaceId = "default", isLocked = true))
        assertEquals(RemoveLockResult.REMOVED, removeGroupLock("g", folders, locks))
        assertFalse(folders.getFolder("g").first()!!.isLocked)
    }

    @Test fun nothingChangedIsNotASuccess() = runTest {
        assertEquals(RemoveLockResult.NOT_STORED, removeGroupLock("gone", folders, locks))
    }
}
