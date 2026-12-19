/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.backup

import android.app.backup.BackupAgentHelper
import android.app.backup.FullBackupDataOutput

/**
 * Auto Backup (`fullBackupOnly="true"`): the files come from `backup_rules.xml` / `data_extraction_rules.xml`.
 * The only job here is flushing the SQLite WAL into `zen_browser.db` first, because the rules copy the main
 * file without its `-wal`/`-shm` sidecars. No key/value helpers: they are ignored on API 23+ in this mode.
 */
class ZenBackupAgent : BackupAgentHelper() {
    override fun onFullBackup(data: FullBackupDataOutput?) {
        DbBackup.checkpoint(getDatabasePath(DbBackup.DB_NAME))
        super.onFullBackup(data)
    }
}
