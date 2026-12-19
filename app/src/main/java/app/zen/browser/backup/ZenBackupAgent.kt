/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.backup

import android.app.backup.BackupAgentHelper
import android.app.backup.FileBackupHelper
import android.app.backup.FullBackupDataOutput
import android.os.ParcelFileDescriptor
import java.io.File

/**
 * Auto Backup (`fullBackupOnly="true"`): the files come from `backup_rules.xml` / `data_extraction_rules.xml`.
 * Those rules list only sanitised copies in `files/backup-staging`. Before each backup this agent (1) flushes the
 * SQLite WAL into `zen_browser.db`, (2) writes the copies without the passcode hash and saved logins
 * ([DbBackup.stageSanitised], audit S0) and deletes them afterwards. On restore it (3) moves the copies to the real
 * database and settings locations and (4) drops stale sidecars when a restored DB lands. A restored install has no
 * passcode (lock off, set it again in Settings) and no saved logins.
 * The two helpers are never used for backup; they only restore key/value sets made by older versions
 * (they carried the settings and identity files; the DB path in them was wrong, so no DB was ever saved).
 */
class ZenBackupAgent : BackupAgentHelper() {
    override fun onCreate() {
        super.onCreate()
        addHelper("zen_preferences", FileBackupHelper(this, DbBackup.PREFERENCES_PATH))
        addHelper("zen_identity", FileBackupHelper(this, "zen_identity.json"))
    }

    override fun onFullBackup(data: FullBackupDataOutput?) {
        val database = getDatabasePath(DbBackup.DB_NAME)
        DbBackup.checkpoint(database)
        DbBackup.stageSanitised(database, filesDir)
        try {
            super.onFullBackup(data)
        } finally {
            DbBackup.clearStaging(filesDir)
        }
    }

    override fun onRestoreFile(data: ParcelFileDescriptor, size: Long, destination: File, type: Int, mode: Long, mtime: Long) {
        val target = DbBackup.restoreDestination(destination, getDatabasePath(DbBackup.DB_NAME).parentFile!!, filesDir)
        DbBackup.deleteStaleSidecars(target)
        super.onRestoreFile(data, size, target, type, mode, mtime)
    }
}
