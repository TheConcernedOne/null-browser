/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.backup

import android.content.Context
import android.util.Log
import java.io.File

/**
 * Copies of the tabs/history database that work without `run-as`, so the optimised (non-debuggable)
 * release build can still be backed up over adb before an install (DECISIONS 2026-12-15).
 *
 * - Export: [DbBackupReceiver] copies the database files to `Android/data/<pkg>/files/backup/`.
 * - Restore: a database pushed to `Android/data/<pkg>/files/restore/` is moved into place by
 *   [ZenBrowserApp][app.zen.browser.ZenBrowserApp] at process start, before Room opens it.
 */
object DbBackup {
    const val DB_NAME = "zen_browser.db"
    private const val TAG = "DbBackup"

    /** The database file and its WAL sidecars, in copy order. */
    fun databaseFiles(dbName: String = DB_NAME): List<String> = listOf(dbName, "$dbName-wal", "$dbName-shm")

    /** Copies the live database files into [targetDir], replacing older copies. Returns the files written. */
    fun export(databaseDir: File, targetDir: File, dbName: String = DB_NAME): List<File> {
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
        return written
    }

    /**
     * Moves `<restoreDir>/<dbName>` over the database in [databaseDir] and drops the old WAL files.
     * Must run before the database is opened. The copy goes to a temp file first, so a failed copy leaves
     * the current database untouched. Returns true when a restore happened.
     */
    fun restorePending(databaseDir: File, restoreDir: File, dbName: String = DB_NAME): Boolean {
        val pending = File(restoreDir, dbName)
        if (!pending.isFile) return false
        databaseDir.mkdirs()
        val temp = File(databaseDir, "$dbName.restore-tmp")
        pending.copyTo(temp, overwrite = true)
        File(databaseDir, "$dbName-wal").delete()
        File(databaseDir, "$dbName-shm").delete()
        val target = File(databaseDir, dbName)
        if (!temp.renameTo(target)) {
            target.delete()
            check(temp.renameTo(target)) { "Could not move the restored database into place" }
        }
        pending.delete()
        return true
    }

    fun exportDir(context: Context): File? = context.getExternalFilesDir("backup")
    fun restoreDir(context: Context): File? = context.getExternalFilesDir("restore")

    /** Called from Application.onCreate in the main process only. Never throws. */
    fun restorePendingOnStart(context: Context) {
        runCatching {
            val restoreDir = restoreDir(context) ?: return
            val databaseDir = context.getDatabasePath(DB_NAME).parentFile ?: return
            if (restorePending(databaseDir, restoreDir)) Log.i(TAG, "Restored $DB_NAME from ${restoreDir.path}")
        }.onFailure { Log.e(TAG, "Database restore failed", it) }
    }
}
