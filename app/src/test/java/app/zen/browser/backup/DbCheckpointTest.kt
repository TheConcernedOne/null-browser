/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.backup

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DbCheckpointTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun rowCount(file: File): Int =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("SELECT COUNT(*) FROM t", null).use { it.moveToFirst(); it.getInt(0) }
        }

    @Test fun mainFileAloneHoldsEveryCommittedRowAfterCheckpoint() {
        val dbFile = File(tmp.newFolder("databases"), DbBackup.DB_NAME)
        val live = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            live.enableWriteAheadLogging()
            live.execSQL("CREATE TABLE t (id INTEGER PRIMARY KEY)")
            repeat(5) { live.execSQL("INSERT INTO t VALUES ($it)") }

            DbBackup.checkpoint(dbFile) // the app (live connection) stays open, as during a real backup

            val copy = File(tmp.newFolder("backup"), DbBackup.DB_NAME)
            dbFile.copyTo(copy) // what Auto Backup copies: the main file without -wal/-shm
            assertEquals(5, rowCount(copy))
        } finally {
            live.close()
        }
    }

    @Test fun missingOrBrokenDatabaseNeverThrows() {
        val dir = tmp.newFolder("databases")
        DbBackup.checkpoint(File(dir, "absent.db"))
        val broken = File(dir, "broken.db").also { it.writeText("not a database") }
        DbBackup.checkpoint(broken)
        assertEquals("not a database", broken.readText()) // the default error handler would delete it
    }

    @Test fun restoredDatabaseDropsOnlyItsOwnStaleSidecars() {
        val dir = tmp.newFolder("restored")
        listOf("zen_browser.db", "zen_browser.db-wal", "zen_browser.db-shm", "other.db-wal").forEach { File(dir, it).writeText("x") }
        DbBackup.deleteStaleSidecars(File(dir, "other.db"))
        assertTrue(File(dir, "zen_browser.db-wal").exists())
        DbBackup.deleteStaleSidecars(File(dir, "zen_browser.db"))
        assertEquals(listOf("other.db-wal", "zen_browser.db"), dir.list()!!.sorted())
    }
}
