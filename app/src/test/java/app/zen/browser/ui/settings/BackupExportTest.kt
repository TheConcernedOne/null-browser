/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.settings

import android.app.Application
import android.net.Uri
import androidx.lifecycle.LiveData
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.zen.browser.db.ZenDatabase
import app.zen.browser.prefs.PreferencesRepository
import app.zen.browser.prefs.hashPasscode
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Locked groups never go into a file without a password, whatever happens on the sheet meanwhile. */
@OptIn(ExperimentalCoroutinesApi::class)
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
        assertEquals(form.lockedBy, export.verifiedPasscode)
    }

    @Test fun aWrongPasscodeExportsNothing() = runBlocking<Unit> {
        val form = form(typed = "1111")
        assertFalse(backup.confirmExport())
        assertTrue(form.wrongPasscode)
        assertNull(backup.export)
    }

    @Test fun anUnprotectedFileNeverTakesLockedGroups() {
        assertNull(BackupViewModel.Export(password = null, verifiedPasscode = "hash").verifiedPasscode)
        assertEquals("hash", BackupViewModel.Export(password = CharArray(8), verifiedPasscode = "hash").verifiedPasscode)
    }

    @Test fun thePasswordIsWipedWhenTheFileCannotBeOpened() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        try {
            runBlocking {
                form(typed = "")
                assertTrue(backup.confirmExport())
                val password = backup.export!!.password!!
                val uri = Uri.parse("content://gone/backup.zbk")
                shadowOf(app.contentResolver).registerOutputStreamSupplier(uri) { throw IllegalStateException("gone") }
                backup.saveBackup(uri)
                assertEquals("Could not save the backup", withTimeout(10_000) { backup.messages.first() })
                withTimeout(10_000) { while (password.any { it != '\u0000' }) delay(10) }
            }
        } finally {
            Dispatchers.resetMain()
        }
    }
}
