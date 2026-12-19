/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.backup

import android.content.Context
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import java.io.File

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
