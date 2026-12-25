/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.settings

import android.app.Application
import androidx.lifecycle.LiveData
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.zen.browser.db.ZenDatabase
import app.zen.browser.prefs.PreferencesRepository
import app.zen.browser.prefs.hashPasscode
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Locked groups never go into a file without a password, whatever happens on the sheet meanwhile. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class BackupExportTest {
    private object NoPrefs : PreferencesRepository {
        override fun <T> observe(key: String, defaultValue: T): LiveData<T> = throw UnsupportedOperationException()
        override suspend fun <T> update(key: String, value: T) { throw UnsupportedOperationException() }
        override suspend fun <T> get(key: String, defaultValue: T): T = defaultValue
    }

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val database = Room.inMemoryDatabaseBuilder(app, ZenDatabase::class.java).build()
    private val backup = BackupViewModel(app, database, NoPrefs)

    @After fun close() = database.close()

    private fun form(typed: String) = ExportForm(lockedBy = hashPasscode("2468")).apply {
        protect = true; password = "password1"; repeat = "password1"; passcode = typed
    }.also { backup.form = it }

    @Test fun theChoiceIsTheOneMadeWhenExportWasTapped() = runBlocking<Unit> {
        val form = form(typed = "2468")
        // Runs up to the passcode check, which goes on in the background.
        val confirmed = async(start = CoroutineStart.UNDISPATCHED) { backup.confirmExport() }
        assertTrue(form.checking)
        form.protect = false
        form.password = "other"
        form.passcode = ""
        assertTrue(confirmed.await())
        val export = backup.export!!
        assertEquals("password1", String(export.password!!))
        assertTrue(export.lockedGroups)
    }

    @Test fun aWrongPasscodeExportsNothing() = runBlocking<Unit> {
        val form = form(typed = "1111")
        assertFalse(backup.confirmExport())
        assertTrue(form.wrongPasscode)
        assertNull(backup.export)
    }

    @Test fun anUnprotectedFileNeverTakesLockedGroups() {
        assertFalse(BackupViewModel.Export(password = null, lockedGroups = true).lockedGroups)
        assertTrue(BackupViewModel.Export(password = CharArray(8), lockedGroups = true).lockedGroups)
    }
}
