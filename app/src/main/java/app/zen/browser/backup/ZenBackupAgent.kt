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
 * This agent only (1) flushes the SQLite WAL into `zen_browser.db` first, because the rules copy the main file
 * without its `-wal`/`-shm` sidecars, and (2) drops stale sidecars when a restored DB lands.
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
        DbBackup.checkpoint(getDatabasePath(DbBackup.DB_NAME))
        super.onFullBackup(data)
    }

    override fun onRestoreFile(data: ParcelFileDescriptor, size: Long, destination: File, type: Int, mode: Long, mtime: Long) {
        DbBackup.deleteStaleSidecars(destination)
        super.onRestoreFile(data, size, destination, type, mode, mtime)
    }
}
