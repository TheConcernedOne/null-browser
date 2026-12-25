/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DbBackupTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun dir(name: String) = tmp.newFolder(name)
    private fun File.write(name: String, text: String) = File(this, name).also { it.writeText(text) }

    @Test
    fun export_copiesDatabaseAndWalFiles() {
        val db = dir("databases")
        val out = dir("backup")
        db.write("zen_browser.db", "main")
        db.write("zen_browser.db-wal", "wal")
        db.write("zen_browser.db-shm", "shm")
        db.write("other.db", "x")

        val written = DbBackup.export(db, out)

        assertEquals(listOf("zen_browser.db", "zen_browser.db-wal", "zen_browser.db-shm"), written.map { it.name })
        assertEquals("main", File(out, "zen_browser.db").readText())
        assertEquals("wal", File(out, "zen_browser.db-wal").readText())
        assertFalse(File(out, "other.db").exists())
    }

    @Test
    fun export_removesStaleWalCopyWhenTheLiveOneIsGone() {
        val db = dir("databases")
        val out = dir("backup")
        db.write("zen_browser.db", "main")
        out.write("zen_browser.db-wal", "old wal")

        DbBackup.export(db, out)

        assertFalse(File(out, "zen_browser.db-wal").exists())
    }

    @Test
    fun export_copiesPreferencesAlongsideDatabase() {
        val db = dir("databases")
        val files = dir("files")
        val out = dir("backup")
        db.write(DbBackup.DB_NAME, "main")
        val settings = byteArrayOf(0, 10, 127, -1, -128)
        File(files, DbBackup.PREFERENCES_PATH).apply { parentFile!!.mkdirs(); writeBytes(settings) }

        val written = DbBackup.export(db, out, filesDir = files)

        assertEquals(listOf(DbBackup.DB_NAME, DbBackup.PREFERENCES_NAME), written.map { it.name })
        assertArrayEquals(settings, File(out, DbBackup.PREFERENCES_NAME).readBytes())
    }

    @Test
    fun export_withoutPreferences_skipsAndRemovesStaleCopy() {
        val db = dir("databases")
        val out = dir("backup")
        db.write(DbBackup.DB_NAME, "main")
        out.write(DbBackup.PREFERENCES_NAME, "stale settings")

        val written = DbBackup.export(db, out, filesDir = dir("files"))

        assertEquals(listOf(DbBackup.DB_NAME), written.map { it.name })
        assertFalse(File(out, DbBackup.PREFERENCES_NAME).exists())
    }

    @Test
    fun restore_withoutPendingFile_doesNothing() {
        val db = dir("databases")
        db.write("zen_browser.db", "current")
        db.write("zen_browser.db-wal", "wal")

        assertFalse(DbBackup.restorePending(db, dir("restore")))
        assertEquals("current", File(db, "zen_browser.db").readText())
        assertTrue(File(db, "zen_browser.db-wal").exists())
    }

    @Test
    fun restore_replacesDatabaseDropsWalAndConsumesPendingFile() {
        val db = dir("databases")
        val restore = dir("restore")
        db.write("zen_browser.db", "current")
        db.write("zen_browser.db-wal", "wal")
        db.write("zen_browser.db-shm", "shm")
        restore.write("zen_browser.db", "restored")

        assertTrue(DbBackup.restorePending(db, restore))

        assertEquals("restored", File(db, "zen_browser.db").readText())
        assertFalse(File(db, "zen_browser.db-wal").exists())
        assertFalse(File(db, "zen_browser.db-shm").exists())
        assertFalse(File(restore, "zen_browser.db").exists())
        assertFalse(File(db, "zen_browser.db.restore-tmp").exists())
    }

    /** Both files or none: a database must not be paired with the settings of other data. */
    @Test
    fun restore_thatCannotCopyEverythingChangesNothing() {
        val db = dir("databases")
        val files = dir("files")
        val restore = dir("restore")
        db.write(DbBackup.DB_NAME, "current")
        db.write("${DbBackup.DB_NAME}-wal", "wal")
        files.write("datastore", "a file where the settings folder should be")
        restore.write(DbBackup.DB_NAME, "restored")
        restore.write(DbBackup.PREFERENCES_NAME, "restored settings")

        assertTrue(runCatching { DbBackup.restorePending(db, restore, filesDir = files) }.isFailure)

        assertEquals("current", File(db, DbBackup.DB_NAME).readText())
        assertEquals("wal", File(db, "${DbBackup.DB_NAME}-wal").readText())
        assertFalse(File(db, "${DbBackup.DB_NAME}.restore-tmp").exists())
        assertTrue(File(restore, DbBackup.DB_NAME).exists())
    }

    @Test
    fun restore_intoFreshInstallWithoutDatabaseDir() {
        val db = File(tmp.root, "fresh/databases")
        val restore = dir("restore")
        restore.write("zen_browser.db", "restored")

        assertTrue(DbBackup.restorePending(db, restore))
        assertEquals("restored", File(db, "zen_browser.db").readText())
    }

    @Test
    fun restore_preferencesOnly_createsDataStoreDirectoryAndPreservesDatabase() {
        val db = dir("databases")
        val files = File(tmp.root, "fresh/files")
        val restore = dir("restore")
        db.write(DbBackup.DB_NAME, "current")
        db.write("${DbBackup.DB_NAME}-wal", "wal")
        val settings = byteArrayOf(0, 10, -1, -128)
        File(restore, DbBackup.PREFERENCES_NAME).writeBytes(settings)

        assertTrue(DbBackup.restorePending(db, restore, filesDir = files))

        assertArrayEquals(settings, File(files, DbBackup.PREFERENCES_PATH).readBytes())
        assertFalse(File(restore, DbBackup.PREFERENCES_NAME).exists())
        assertFalse(File(files, "${DbBackup.PREFERENCES_PATH}.restore-tmp").exists())
        assertEquals("current", File(db, DbBackup.DB_NAME).readText())
        assertEquals("wal", File(db, "${DbBackup.DB_NAME}-wal").readText())
        assertFalse(DbBackup.restorePending(db, restore, filesDir = files))
    }

    @Test
    fun restore_replacesPreferencesAndDatabaseAndConsumesBoth() {
        val db = dir("databases")
        val files = dir("files")
        val restore = dir("restore")
        File(files, DbBackup.PREFERENCES_PATH).apply { parentFile!!.mkdirs(); writeText("old settings") }
        restore.write(DbBackup.DB_NAME, "restored db")
        restore.write(DbBackup.PREFERENCES_NAME, "restored settings")

        assertTrue(DbBackup.restorePending(db, restore, filesDir = files))

        assertEquals("restored db", File(db, DbBackup.DB_NAME).readText())
        assertEquals("restored settings", File(files, DbBackup.PREFERENCES_PATH).readText())
        assertFalse(File(restore, DbBackup.DB_NAME).exists())
        assertFalse(File(restore, DbBackup.PREFERENCES_NAME).exists())
        assertFalse(DbBackup.restorePending(db, restore, filesDir = files))
    }

    @Test
    fun restore_databaseOnly_preservesExistingPreferences() {
        val db = dir("databases")
        val files = dir("files")
        val restore = dir("restore")
        File(files, DbBackup.PREFERENCES_PATH).apply { parentFile!!.mkdirs(); writeText("current settings") }
        restore.write(DbBackup.DB_NAME, "restored db")

        assertTrue(DbBackup.restorePending(db, restore, filesDir = files))

        assertEquals("current settings", File(files, DbBackup.PREFERENCES_PATH).readText())
        assertEquals("restored db", File(db, DbBackup.DB_NAME).readText())
    }

    @Test
    fun restore_withoutEitherPendingFile_leavesPreferencesAlone() {
        val files = dir("files")
        File(files, DbBackup.PREFERENCES_PATH).apply { parentFile!!.mkdirs(); writeText("current settings") }

        assertFalse(DbBackup.restorePending(dir("databases"), dir("restore"), filesDir = files))

        assertEquals("current settings", File(files, DbBackup.PREFERENCES_PATH).readText())
    }
}
