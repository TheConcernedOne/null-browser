/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.backup

import android.app.backup.BackupAgentHelper
import android.app.backup.FileBackupHelper

class ZenBackupAgent : BackupAgentHelper() {

    override fun onCreate() {
        super.onCreate()

        // Backup database
        val dbHelper = FileBackupHelper(this, "databases/zen_browser.db")
        addHelper("zen_database", dbHelper)

        // FileBackupHelper paths are relative to filesDir; settings use Preferences DataStore.
        val prefsHelper = FileBackupHelper(this, DbBackup.PREFERENCES_PATH)
        addHelper("zen_preferences", prefsHelper)

        addHelper("zen_identity", FileBackupHelper(this, "zen_identity.json"))
    }
}
