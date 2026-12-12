package app.zen.browser.backup

import android.app.backup.BackupAgentHelper
import android.app.backup.FileBackupHelper
import android.app.backup.SharedPreferencesBackupHelper
import app.zen.browser.ZenBrowserApp

class ZenBackupAgent : BackupAgentHelper() {

    override fun onCreate() {
        super.onCreate()

        // Backup database
        val dbHelper = FileBackupHelper(this, "databases/zen_browser.db")
        addHelper("zen_database", dbHelper)

        // Backup preferences
        val prefsHelper = SharedPreferencesBackupHelper(this, "zen_preferences")
        addHelper("zen_preferences", prefsHelper)
    }
}