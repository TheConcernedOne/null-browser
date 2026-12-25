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

    private val names = DbBackup.databaseFiles() + DbBackup.PREFERENCES_NAME
    private val before = names.associateWith { "old $it" }
    private val after = mapOf(DbBackup.DB_NAME to "new database", DbBackup.PREFERENCES_NAME to "new settings")

    /** A phone with data, its last changes still in the WAL, and a restore waiting. */
    private fun phone(name: String): File = dir(name).also { root ->
        for ((file, text) in before) live(root, file).apply { parentFile!!.mkdirs(); writeText(text) }
        File(root, "restore").mkdirs()
        for ((file, text) in after) File(root, "restore/$file").writeText(text)
    }
    private fun live(root: File, name: String) =
        if (name == DbBackup.PREFERENCES_NAME) File(root, "files/${DbBackup.PREFERENCES_PATH}") else File(root, "databases/$name")
    private fun data(root: File) = names.filter { live(root, it).isFile }.associateWith { live(root, it).readText() }
    private fun start(root: File, onRestored: () -> Unit = {}, step: () -> Unit = {}) = DbBackup.restorePending(
        File(root, "databases"), File(root, "restore"), filesDir = File(root, "files"), onRestored = onRestored, step = step,
    )
    private fun assertNothingLeftBehind(name: String, root: File) = assertEquals(
        name, data(root).keys, listOf("databases", "files/datastore").flatMap { File(root, it).list()!!.toList() }.toSet(),
    )

    /** Each step sees the disk as a process killed there would leave it. */
    @Test
    fun restore_killedAtAnyStep_isFinishedOrUndoneByTheNextStart() {
        val phone = phone("phone")
        var steps = 0
        assertTrue(start(phone, step = { phone.copyRecursively(File(tmp.root, "killed${++steps}")) }))
        assertEquals(after, data(phone))
        assertNothingLeftBehind("done", phone)
        assertTrue("every move is a step: $steps", steps >= 12)

        for (step in 1..steps) {
            val killed = File(tmp.root, "killed$step")
            val givenUp = killed.copyRecursively(File(tmp.root, "givenUp$step")).let { File(tmp.root, "givenUp$step") }
            start(killed)
            assertEquals("finished after step $step", after, data(killed))
            assertNothingLeftBehind("finished after step $step", killed)

            File(givenUp, "restore").deleteRecursively()
            assertFalse(start(givenUp))
            assertTrue("one snapshot after step $step: ${data(givenUp)}", data(givenUp) in listOf(before, after))
            assertNothingLeftBehind("given up after step $step", givenUp)
        }
    }

    @Test
    fun restore_killedWhileUndoing_isUndoneByTheNextStart() {
        val phone = phone("phone")
        var moves = 0
        // Stopped with everything moved aside and the database replaced; from then on each step is one of the undoing.
        var undoing = 0
        val failed = runCatching {
            start(phone, step = {
                if (undoing > 0 || live(phone, DbBackup.DB_NAME).let { it.isFile && it.readText() == "new database" }) {
                    if (undoing++ == 0) throw java.io.IOException("disk")
                    phone.copyRecursively(File(tmp.root, "undo${++moves}"))
                }
            })
        }
        assertTrue(failed.isFailure)
        assertEquals("undone at once", before, data(phone))
        assertNothingLeftBehind("undone at once", phone)
        assertTrue(moves >= 5)
        for (move in 1..moves) {
            val killed = File(tmp.root, "undo$move")
            File(killed, "restore").deleteRecursively()
            start(killed)
            assertEquals("undone after move $move", before, data(killed))
            assertNothingLeftBehind("undone after move $move", killed)
        }
    }

    @Test
    fun restore_failingAtAnyStep_neverMixesTwoSnapshots() {
        var steps = 0
        start(phone("count"), step = { steps++ })
        for (failing in 1..steps) for (undoFailsToo in listOf(false, true)) {
            val name = "failing$failing$undoFailsToo"
            val phone = phone(name)
            var step = 0
            val result = runCatching {
                start(phone, step = { step++; if (step == failing || (undoFailsToo && step > failing)) throw java.io.IOException("disk") })
            }
            assertTrue(name, result.isFailure)
            if (!undoFailsToo) assertTrue("$name: ${data(phone)}", data(phone) in listOf(before, after))
            File(phone, "restore").deleteRecursively()
            start(phone)
            assertTrue("$name, next start: ${data(phone)}", data(phone) in listOf(before, after))
            assertNothingLeftBehind(name, phone)
        }
    }

    /** The copies aside were deleted as leftovers, or every start failed. */
    @Test
    fun restore_withADamagedMarker_putsTheOriginalsBack() {
        for ((index, text) in listOf("", "\u0000\u0000\u0000", "true\nfalse", "true unknown.db").withIndex()) {
            val phone = phone("damaged$index")
            for (name in names) live(phone, name).let { it.renameTo(File("${it.path}.restore-old")) }
            live(phone, DbBackup.DB_NAME).writeText("new database")
            File(phone, "databases/${DbBackup.DB_NAME}.restore-marker").writeText(text)
            File(phone, "restore").deleteRecursively()
            assertFalse(start(phone))
            assertEquals("marker $index", before, data(phone))
            assertNothingLeftBehind("marker $index", phone)
        }
    }

    @Test
    fun restore_failingOnAFreshInstall_leavesNoHalf() {
        val phone = phone("fresh")
        names.forEach { live(phone, it).delete() }
        assertTrue(runCatching {
            start(phone, step = { if (live(phone, DbBackup.DB_NAME).isFile) throw java.io.IOException("disk") })
        }.isFailure)
        File(phone, "restore").deleteRecursively()
        start(phone)
        assertEquals(emptyMap<String, String>(), data(phone))
    }

    /** What is done for restored data is repeated when a kill comes before the pending files are gone. */
    @Test
    fun restore_reportsBeforeThePendingFilesGo() {
        val phone = phone("phone")
        var pending = emptySet<String>()
        start(phone, onRestored = { pending = File(phone, "restore").list()!!.toSet() })
        assertEquals(after.keys, pending)
    }
}
