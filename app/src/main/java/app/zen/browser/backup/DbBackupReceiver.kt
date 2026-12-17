/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.backup

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * `adb shell am broadcast -n app.zen.browser/.backup.DbBackupReceiver -a app.zen.browser.action.EXPORT_DB`
 * copies the database and settings to `Android/data/app.zen.browser/files/backup/` for `adb pull`.
 * The manifest guards it with android.permission.DUMP, which only the adb shell and the system hold.
 */
class DbBackupReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_EXPORT) return
        val result = runCatching {
            val target = DbBackup.exportDir(context) ?: error("External files dir unavailable")
            val databaseDir = context.getDatabasePath(DbBackup.DB_NAME).parentFile ?: error("No database dir")
            DbBackup.export(databaseDir, target, filesDir = context.filesDir)
        }
        result.onSuccess { files ->
            Log.i(TAG, "Exported ${files.joinToString { "${it.name} ${it.length()}" }}")
            resultCode = files.size
            resultData = DbBackup.exportDir(context)?.path
        }.onFailure {
            Log.e(TAG, "Export failed", it)
            resultCode = -1
        }
    }

    companion object {
        const val ACTION_EXPORT = "app.zen.browser.action.EXPORT_DB"
        private const val TAG = "DbBackup"
    }
}
