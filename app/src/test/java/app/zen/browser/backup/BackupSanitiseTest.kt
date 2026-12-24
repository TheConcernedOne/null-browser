/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.backup

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.zen.browser.prefs.PrefKeys
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Auto Backup copies must carry no passcode hash and no saved logins (audit S0), yet keep everything else. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class BackupSanitiseTest {
    @get:Rule val tmp = TemporaryFolder()

    private val passcodeKey = stringPreferencesKey(PrefKeys.PRIVATE_TABS_PASSCODE)
    private val themeKey = stringPreferencesKey(PrefKeys.THEME)
    private val usernameMarker = "alice-secret-username"

    private fun liveDatabase(withLogins: Boolean = true): File {
        val file = File(tmp.newFolder("databases"), DbBackup.DB_NAME)
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE bookmarks (id INTEGER PRIMARY KEY, title TEXT)")
            db.execSQL("INSERT INTO bookmarks (title) VALUES ('kept bookmark')")
            if (withLogins) {
                db.execSQL("CREATE TABLE logins (guid TEXT PRIMARY KEY, username TEXT, ciphertext BLOB)")
                db.execSQL("INSERT INTO logins VALUES ('g1', '$usernameMarker', x'0102')")
            }
            db.version = 4
        }
        return file
    }

    private fun count(file: File, table: String): Int =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("SELECT COUNT(*) FROM $table", null).use { it.moveToFirst(); it.getInt(0) }
        }

    private fun <T> withStore(file: File, block: suspend (androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>) -> T): T {
        val job = SupervisorJob()
        return runBlocking {
            try {
                block(PreferenceDataStoreFactory.create(scope = CoroutineScope(job + Dispatchers.IO), produceFile = { file }))
            } finally {
                job.cancelAndJoin()
            }
        }
    }

    private fun livePreferences(filesDir: File): File {
        val file = File(filesDir, DbBackup.PREFERENCES_PATH).apply { parentFile!!.mkdirs() }
        withStore(file) { store ->
            store.edit {
                it[passcodeKey] = "aabb:ccdd"
                it[themeKey] = "light"
            }
        }
        return file
    }

    @Test fun stagedDatabaseHasNoLoginsButKeepsEverythingElse() {
        val live = liveDatabase()
        val filesDir = tmp.newFolder("files")

        DbBackup.stageSanitised(live, filesDir)

        val staged = File(filesDir, "${DbBackup.STAGING_DIR}/${DbBackup.DB_NAME}")
        assertFalse(File(staged.path + "-wal").exists()) // before any read-only open can recreate it
        assertFalse(File(staged.path + "-shm").exists())
        assertEquals(0, count(staged, "logins"))
        assertEquals(1, count(staged, "bookmarks"))
        SQLiteDatabase.openDatabase(staged.path, null, SQLiteDatabase.OPEN_READONLY).use { assertEquals(4, it.version) }
        assertFalse("deleted rows must not linger in free pages", String(staged.readBytes(), Charsets.ISO_8859_1).contains(usernameMarker))
        assertEquals("the live database is untouched", 1, count(live, "logins"))
    }

    @Test fun databaseWithoutLoginsTableIsStillStaged() {
        val live = liveDatabase(withLogins = false)
        val filesDir = tmp.newFolder("files")

        DbBackup.stageSanitised(live, filesDir)

        assertEquals(1, count(File(filesDir, "${DbBackup.STAGING_DIR}/${DbBackup.DB_NAME}"), "bookmarks"))
    }

    @Test fun stagedPreferencesDropOnlyThePasscode() {
        val filesDir = tmp.newFolder("files")
        val live = livePreferences(filesDir)

        DbBackup.stageSanitised(File(tmp.root, "no-such.db"), filesDir)

        val staged = File(filesDir, "${DbBackup.STAGING_DIR}/${DbBackup.PREFERENCES_NAME}")
        val copy = withStore(staged) { it.data.first() }
        assertEquals(null, copy[passcodeKey])
        assertEquals("light", copy[themeKey])
        assertEquals("the live settings keep the passcode", "aabb:ccdd", withStore(live) { it.data.first()[passcodeKey] })
    }

    @Test fun anUnreadableCopyIsLeftOutOfTheBackup() {
        val badDb = File(tmp.newFolder("databases"), DbBackup.DB_NAME).apply { writeText("not a database, just text ".repeat(50)) }
        val filesDir = tmp.newFolder("files")
        File(filesDir, DbBackup.PREFERENCES_PATH).apply { parentFile!!.mkdirs(); writeText("garbage") }

        DbBackup.stageSanitised(badDb, filesDir)

        val staging = File(filesDir, DbBackup.STAGING_DIR)
        assertTrue(staging.isDirectory)
        assertEquals(emptyList<String>(), staging.list()!!.toList())
    }

    @Test fun missingSourcesStageNothingAndStagingIsClearedAfterwards() {
        val filesDir = tmp.newFolder("files")
        DbBackup.stageSanitised(File(tmp.root, "no-such.db"), filesDir)
        assertEquals(emptyList<String>(), File(filesDir, DbBackup.STAGING_DIR).list()!!.toList())

        File(filesDir, "${DbBackup.STAGING_DIR}/stale.db").writeText("old")
        DbBackup.clearStaging(filesDir)
        assertFalse(File(filesDir, DbBackup.STAGING_DIR).exists())
    }

    @Test fun staleStagedFilesAreRemovedBeforeStaging() {
        val filesDir = tmp.newFolder("files")
        File(filesDir, "${DbBackup.STAGING_DIR}/${DbBackup.DB_NAME}").apply { parentFile!!.mkdirs(); writeText("old unsanitised") }

        DbBackup.stageSanitised(File(tmp.root, "no-such.db"), filesDir)

        assertFalse(File(filesDir, "${DbBackup.STAGING_DIR}/${DbBackup.DB_NAME}").exists())
    }

    @Test fun restoreMovesStagedCopiesToTheRealLocations() {
        val databaseDir = File("/data/data/app/databases")
        val filesDir = File("/data/data/app/files")
        fun staged(name: String) = File(filesDir, "${DbBackup.STAGING_DIR}/$name")

        assertEquals(File(databaseDir, DbBackup.DB_NAME), DbBackup.restoreDestination(staged(DbBackup.DB_NAME), databaseDir, filesDir))
        assertEquals(File(filesDir, DbBackup.PREFERENCES_PATH), DbBackup.restoreDestination(staged(DbBackup.PREFERENCES_NAME), databaseDir, filesDir))
        val identity = File(filesDir, "zen_identity.json")
        assertEquals(identity, DbBackup.restoreDestination(identity, databaseDir, filesDir))
        val legacyDb = File(databaseDir, DbBackup.DB_NAME)
        assertEquals(legacyDb, DbBackup.restoreDestination(legacyDb, databaseDir, filesDir))
    }

    @Test fun databaseWithBookmarkFoldersSurvivesStagingExportAndRestore() {
        val live = liveDatabase()
        SQLiteDatabase.openDatabase(live.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("CREATE TABLE bookmark_folders (id TEXT PRIMARY KEY, name TEXT, sortOrder INTEGER, createdAt INTEGER)")
            db.execSQL("INSERT INTO bookmark_folders VALUES ('f1', 'Reading', 0, 1)")
            db.execSQL("ALTER TABLE bookmarks ADD COLUMN folderId TEXT")
            db.execSQL("UPDATE bookmarks SET folderId = 'f1'")
            db.version = 6
        }
        val filesDir = tmp.newFolder("files")
        DbBackup.stageSanitised(live, filesDir)
        val staged = File(filesDir, "${DbBackup.STAGING_DIR}/${DbBackup.DB_NAME}")
        assertEquals(1, count(staged, "bookmark_folders"))
        SQLiteDatabase.openDatabase(staged.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("SELECT f.name FROM bookmarks b JOIN bookmark_folders f ON f.id = b.folderId", null).use {
                assertTrue(it.moveToFirst())
                assertEquals("Reading", it.getString(0))
            }
        }

        // Export (Auto Backup and manual) copies the file whole; restoring it brings the folders and each bookmark's folder back.
        val out = tmp.newFolder("backup")
        DbBackup.export(live.parentFile!!, out)
        val target = tmp.newFolder("restored")
        assertTrue(DbBackup.restorePending(target, out))
        val restored = File(target, DbBackup.DB_NAME)
        SQLiteDatabase.openDatabase(restored.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("SELECT f.name FROM bookmarks b JOIN bookmark_folders f ON f.id = b.folderId", null).use {
                assertTrue(it.moveToFirst())
                assertEquals("Reading", it.getString(0))
            }
            assertEquals(6, db.version)
        }
    }
}
