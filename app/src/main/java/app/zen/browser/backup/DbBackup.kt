/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.backup

import android.content.Context
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.zen.browser.prefs.PrefKeys
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking

/**
 * Copies of the tabs/history database and settings that work without `run-as`, so the optimised (non-debuggable)
 * release build can still be backed up over adb before an install (DECISIONS 2026-12-15).
 *
 * - Export: [DbBackupReceiver] copies the database and DataStore files to `Android/data/<pkg>/files/backup/`.
 * - Restore: files pushed to `Android/data/<pkg>/files/restore/` are moved into place by
 *   [ZenBrowserApp][app.zen.browser.ZenBrowserApp] at process start, before Room or DataStore opens them.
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
     * Must run before Room or DataStore opens. Each copy goes to a temp file first, so a failed copy leaves
     * the current file untouched. Returns true when either file was restored.
     */
    fun restorePending(databaseDir: File, restoreDir: File, dbName: String = DB_NAME, filesDir: File? = null): Boolean {
        val databaseRestored = restoreFile(File(restoreDir, dbName), File(databaseDir, dbName)) {
            File(databaseDir, "$dbName-wal").delete()
            File(databaseDir, "$dbName-shm").delete()
        }
        val preferencesRestored = filesDir != null && restoreFile(
            File(restoreDir, PREFERENCES_NAME), File(filesDir, PREFERENCES_PATH),
        )
        return databaseRestored || preferencesRestored
    }

    private fun restoreFile(pending: File, target: File, beforeReplace: () -> Unit = {}): Boolean {
        if (!pending.isFile) return false
        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, "${target.name}.restore-tmp")
        pending.copyTo(temp, overwrite = true)
        beforeReplace()
        if (!temp.renameTo(target)) {
            target.delete()
            check(temp.renameTo(target)) { "Could not move restored ${target.name} into place" }
        }
        pending.delete()
        return true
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
    fun stageSanitised(databaseFile: File, filesDir: File) {
        clearStaging(filesDir)
        val dir = File(filesDir, STAGING_DIR).apply { mkdirs() }
        stage(File(dir, DB_NAME)) { target ->
            if (!databaseFile.isFile) return@stage false
            databaseFile.copyTo(target, overwrite = true)
            File(databaseFile.path + "-wal").takeIf { it.isFile }?.copyTo(File(target.path + "-wal"), overwrite = true)
            sanitiseDatabase(target)
            true
        }
        stage(File(dir, PREFERENCES_NAME)) { target ->
            val source = File(filesDir, PREFERENCES_PATH)
            if (!source.isFile) return@stage false
            source.copyTo(target, overwrite = true)
            sanitisePreferences(target)
            true
        }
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

    /** Empties `logins` and VACUUMs so the deleted usernames and ciphertext do not linger in free pages. */
    internal fun sanitiseDatabase(copy: File) {
        val flags = SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.ENABLE_WRITE_AHEAD_LOGGING or
            SQLiteDatabase.NO_LOCALIZED_COLLATORS
        SQLiteDatabase.openDatabase(copy.path, null, flags, DatabaseErrorHandler { }).use { db ->
            try {
                db.execSQL("DELETE FROM logins")
            } catch (e: SQLiteException) {
                if (e.message?.contains("no such table") != true) throw e // an old DB without the table has nothing to remove
            }
            db.execSQL("VACUUM")
            val busy = db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() && it.getInt(0) != 0 }
            check(!busy) { "WAL checkpoint of the sanitised copy was blocked" }
        }
        File(copy.path + "-wal").delete()
        File(copy.path + "-shm").delete()
    }

    /** Removes the passcode hash from a copy of the settings file. Throws when the copy cannot be read. */
    internal fun sanitisePreferences(copy: File) {
        val job = SupervisorJob()
        runBlocking {
            try {
                PreferenceDataStoreFactory.create(scope = CoroutineScope(job + Dispatchers.IO), produceFile = { copy })
                    .edit { it.remove(stringPreferencesKey(PrefKeys.PRIVATE_TABS_PASSCODE)) }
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

    /** Called from Application.onCreate in the main process only. Never throws. */
    fun restorePendingOnStart(context: Context) {
        runCatching {
            val restoreDir = restoreDir(context) ?: return
            val databaseDir = context.getDatabasePath(DB_NAME).parentFile ?: return
            if (restorePending(databaseDir, restoreDir, filesDir = context.filesDir)) {
                Log.i(TAG, "Restored database or settings from ${restoreDir.path}")
            }
        }.onFailure { Log.e(TAG, "Database/settings restore failed", it) }
    }
}
