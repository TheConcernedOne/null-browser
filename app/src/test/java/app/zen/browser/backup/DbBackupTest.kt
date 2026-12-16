/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.backup

import org.junit.Assert.assertEquals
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

    @Test
    fun restore_intoFreshInstallWithoutDatabaseDir() {
        val db = File(tmp.root, "fresh/databases")
        val restore = dir("restore")
        restore.write("zen_browser.db", "restored")

        assertTrue(DbBackup.restorePending(db, restore))
        assertEquals("restored", File(db, "zen_browser.db").readText())
    }
}
