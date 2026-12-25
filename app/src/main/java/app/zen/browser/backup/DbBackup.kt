/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.backup

import android.content.Context
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.zen.browser.model.TabFolder
import app.zen.browser.prefs.PASSCODE_UNREADABLE
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.ui.main.lockedGroupIds
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * Copies of the tabs/history database and settings that work without `run-as`, so the optimised (non-debuggable)
 * release build can still be backed up over adb before an install (DECISIONS 2026-12-15).
 *
 * - Export: [DbBackupReceiver] copies the database and DataStore files to `Android/data/<pkg>/files/backup/`.
 * - Restore: files pushed to `Android/data/<pkg>/files/restore/` are moved into place by
 *   [ZenBrowserApp][app.zen.browser.ZenBrowserApp] at process start, before Room or DataStore opens them.
 * - Settings > General > Backup uses the same two halves: [BackupFile] packs the sanitised copies, and
 *   [BackupRestore] leaves checked files in [ownRestoreDir] for the same start-up step.
 */
object DbBackup {
    const val DB_NAME = "zen_browser.db"
    const val PREFERENCES_NAME = "zen_preferences.preferences_pb"
    const val PREFERENCES_PATH = "datastore/$PREFERENCES_NAME"
    /** Under `filesDir`: the only database and settings files the Auto Backup rules include. Deleted after each backup. */
    const val STAGING_DIR = "backup-staging"
    private const val TAG = "DbBackup"

    /** The database file and its WAL sidecars, in copy order. */
    fun databaseFiles(dbName: String = DB_NAME): List<String> = listOf(dbName, "$dbName-wal", "$dbName-shm")

    /** Copies the live database and settings into [targetDir], replacing older copies. */
    fun export(databaseDir: File, targetDir: File, dbName: String = DB_NAME, filesDir: File? = null): List<File> {
        targetDir.mkdirs()
        val written = mutableListOf<File>()
        for (name in databaseFiles(dbName)) {
            val source = File(databaseDir, name)
            val target = File(targetDir, name)
            if (source.isFile) {
                source.copyTo(target, overwrite = true)
                written += target
            } else {
                target.delete()
            }
        }
        if (filesDir != null) {
            val source = File(filesDir, PREFERENCES_PATH)
            val target = File(targetDir, PREFERENCES_NAME)
            if (source.isFile) {
                source.copyTo(target, overwrite = true)
                written += target
            } else {
                target.delete()
            }
        }
        return written
    }

    /**
     * Moves `<restoreDir>/<dbName>` over the database in [databaseDir] and drops the old WAL files.
     * Also restores pending settings into [filesDir], independently of whether a DB is pending.
     * Must run before Room or DataStore opens. Every copy goes to a temp file first, so a failed copy leaves both
     * current files untouched. A kill during the moves is finished by the next start: a pending file goes last.
     * Returns true when either file was restored.
     */
    fun restorePending(databaseDir: File, restoreDir: File, dbName: String = DB_NAME, filesDir: File? = null): Boolean {
        val files = buildList {
            add(File(restoreDir, dbName) to File(databaseDir, dbName))
            if (filesDir != null) add(File(restoreDir, PREFERENCES_NAME) to File(filesDir, PREFERENCES_PATH))
        }.filter { (pending, _) -> pending.isFile }
        fun temp(target: File) = File(target.parentFile, "${target.name}.restore-tmp")
        try {
            for ((pending, target) in files) {
                target.parentFile?.mkdirs()
                pending.copyTo(temp(target), overwrite = true)
            }
        } catch (error: Exception) {
            files.forEach { (_, target) -> temp(target).delete() }
            throw error
        }
        for ((pending, target) in files) {
            if (target.name == dbName) databaseFiles(dbName).drop(1).forEach { File(databaseDir, it).delete() }
            if (!temp(target).renameTo(target)) {
                target.delete()
                check(temp(target).renameTo(target)) { "Could not move restored ${target.name} into place" }
            }
            pending.delete()
        }
        return files.isNotEmpty()
    }

    /**
     * Flushes the WAL into the main database file so that copying `zen_browser.db` alone is complete.
     * Best effort and never throws: a busy or missing database just backs up the last checkpointed state.
     * The no-op error handler matters: the default one deletes a database it finds corrupt.
     */
    fun checkpoint(databaseFile: File) {
        if (!databaseFile.isFile) return
        runCatching {
            val flags = SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.ENABLE_WRITE_AHEAD_LOGGING or
                SQLiteDatabase.NO_LOCALIZED_COLLATORS
            SQLiteDatabase.openDatabase(databaseFile.path, null, flags, DatabaseErrorHandler { }).use { db ->
                db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
            }
        }.onFailure { Log.w(TAG, "WAL checkpoint before backup failed", it) }
    }

    /**
     * Auto Backup / device transfer must not carry secrets (audit S0): the passcode hash sits in the settings file
     * and `logins` in the database, and XML rules cannot exclude one key or table. So the rules include only
     * sanitised copies that [stageSanitised] writes under `filesDir/[STAGING_DIR]` just before the backup runs
     * (Android docs, "Back up user data with Auto Backup": the agent's `onFullBackup` may prepare files first).
     * Fail closed: a copy that cannot be sanitised is deleted, so it is simply missing from the backup.
     */
    fun stageSanitised(
        databaseFile: File,
        filesDir: File,
        dir: File = File(filesDir, STAGING_DIR),
        keepLockedGroups: Boolean = false,
        copy: (File, File) -> Unit = ::copyDatabase,
    ) {
        dir.deleteRecursively()
        dir.mkdirs()
        // Settings first: they say whether there is a passcode, and so whether a locked group is really locked.
        var passcode = ""
        stage(File(dir, PREFERENCES_NAME)) { target ->
            val source = File(filesDir, PREFERENCES_PATH)
            if (!source.isFile) return@stage false
            passcode = PASSCODE_UNREADABLE
            source.copyTo(target, overwrite = true)
            passcode = sanitisePreferences(target)
            true
        }
        stage(File(dir, DB_NAME)) { target ->
            if (!databaseFile.isFile) return@stage false
            copy(databaseFile, target)
            sanitiseDatabase(target, if (keepLockedGroups) "" else passcode)
            true
        }
    }

    /** The database with its WAL. While Room has it open, call this inside a write transaction so nothing moves. */
    fun copyDatabase(from: File, to: File) {
        from.copyTo(to, overwrite = true)
        File(from.path + "-wal").takeIf { it.isFile }?.copyTo(File(to.path + "-wal"), overwrite = true)
    }

    private fun stage(target: File, build: (File) -> Boolean) {
        val ok = runCatching { build(target) }
            .onFailure { Log.w(TAG, "Not backing up ${target.name}: could not remove its secrets", it) }
            .getOrDefault(false)
        if (!ok) (databaseFiles(target.name) + "${target.name}.tmp").forEach { File(target.parentFile, it).delete() }
    }

    fun clearStaging(filesDir: File) {
        File(filesDir, STAGING_DIR).deleteRecursively()
    }

    /**
     * Leaves out what must never reach a backup: saved logins, stopped downloads (they point at files of this phone),
     * private tabs, the page history of closed tabs, and the groups [passcode] locks with their tabs. VACUUMs, so
     * nothing deleted lingers in free pages.
     */
    internal fun sanitiseDatabase(copy: File, passcode: String = PASSCODE_UNREADABLE) {
        val flags = SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.ENABLE_WRITE_AHEAD_LOGGING or
            SQLiteDatabase.NO_LOCALIZED_COLLATORS
        SQLiteDatabase.openDatabase(copy.path, null, flags, DatabaseErrorHandler { }).use { db ->
            // An older database may miss a table or column; then there is nothing of it to remove.
            fun has(table: String, column: String) = db.rawQuery("PRAGMA table_info(`$table`)", null).use { cursor ->
                generateSequence { if (cursor.moveToNext()) cursor.getString(1) else null }.any { it == column }
            }
            if (has("logins", "guid")) db.execSQL("DELETE FROM logins")
            if (has("download_jobs", "id")) db.execSQL("DELETE FROM download_jobs")
            if (has("tabs", "isIncognito")) db.execSQL("DELETE FROM tabs WHERE isIncognito != 0")
            if (has("recently_closed", "sessionState")) db.execSQL("UPDATE recently_closed SET sessionState = NULL")
            if (has("tab_folders", "isLocked")) {
                val groups = db.rawQuery("SELECT id FROM tab_folders WHERE isLocked != 0", null).use { cursor ->
                    generateSequence { if (cursor.moveToNext()) cursor.getString(0) else null }
                        .map { TabFolder(id = it, title = "", isLocked = true) }.toList()
                }
                for (id in lockedGroupIds(groups, passcode)) {
                    db.execSQL("DELETE FROM tabs WHERE parentId = ?", arrayOf(id))
                    db.execSQL("DELETE FROM recently_closed WHERE parentId = ?", arrayOf(id))
                    db.execSQL("DELETE FROM tab_folders WHERE id = ?", arrayOf(id))
                }
            }
            db.execSQL("VACUUM")
            val busy = db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() && it.getInt(0) != 0 }
            check(!busy) { "WAL checkpoint of the sanitised copy was blocked" }
        }
        File(copy.path + "-wal").delete()
        File(copy.path + "-shm").delete()
    }

    /** Removes the passcode hash from a copy of the settings file and returns it. Throws when the copy cannot be read. */
    internal fun sanitisePreferences(copy: File): String {
        val key = stringPreferencesKey(PrefKeys.PRIVATE_TABS_PASSCODE)
        return withPreferences(copy) { store ->
            store.data.first()[key].orEmpty().also { store.edit { it.remove(key) } }
        }
    }

    /** Opens a settings [file] that is not the app's live one, and closes it again. */
    internal fun <T> withPreferences(file: File, block: suspend (DataStore<Preferences>) -> T): T {
        val job = SupervisorJob()
        return runBlocking {
            try {
                block(PreferenceDataStoreFactory.create(scope = CoroutineScope(job + Dispatchers.IO), produceFile = { file }))
            } finally {
                job.cancelAndJoin() // joined, so the file is free for the next DataStore on it
            }
        }
    }

    /**
     * Where Auto Backup restore must write [destination]: the staged copies go to the real database and settings
     * locations, everything else (older backups, the identity file) stays where the backup put it.
     */
    fun restoreDestination(destination: File, databaseDir: File, filesDir: File): File {
        // By directory name: the framework may spell the filesDir path differently from Context.filesDir.
        if (destination.parentFile?.name != STAGING_DIR) return destination
        return when (destination.name) {
            DB_NAME -> File(databaseDir, DB_NAME)
            PREFERENCES_NAME -> File(filesDir, PREFERENCES_PATH)
            else -> destination
        }
    }

    /** Auto Backup restore does not clear an existing install's data: stale sidecars would replay onto the restored DB. */
    fun deleteStaleSidecars(restoredDatabase: File) {
        if (restoredDatabase.name != DB_NAME) return
        databaseFiles().drop(1).forEach { File(restoredDatabase.parentFile, it).delete() }
    }

    fun exportDir(context: Context): File? = context.getExternalFilesDir("backup")
    fun restoreDir(context: Context): File? = context.getExternalFilesDir("restore")
    /** Checked files of a restore from Settings. Private storage: they hold the saved logins of this phone. */
    fun ownRestoreDir(context: Context): File = File(context.noBackupFilesDir, "restore")
    /** Working copies of an export or a restore from Settings. Always disposable. */
    fun workDir(context: Context): File = File(context.noBackupFilesDir, "backup-work")

    /** Called from Application.onCreate in the main process only. Never throws. */
    fun restorePendingOnStart(context: Context) {
        val own = ownRestoreDir(context)
        for (restoreDir in listOfNotNull(runCatching { restoreDir(context) }.getOrNull(), own)) {
            runCatching {
                val databaseDir = context.getDatabasePath(DB_NAME).parentFile ?: return@runCatching
                if (restorePending(databaseDir, restoreDir, filesDir = context.filesDir)) {
                    // Clear on exit still owed for the replaced data would delete what was just restored.
                    File(context.noBackupFilesDir, "clear_pending").delete()
                    Log.i(TAG, "Restored database or settings from ${restoreDir.path}")
                }
            }.onFailure { Log.e(TAG, "Database/settings restore failed", it) }
        }
        // One try only: a failed restore from Settings must not replace newer data at some later start.
        own.deleteRecursively()
        BackupRestore.discard(context)
    }
}
