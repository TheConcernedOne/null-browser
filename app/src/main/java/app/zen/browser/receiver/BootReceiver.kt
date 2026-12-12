package app.zen.browser.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.WorkManager
import app.zen.browser.service.LiveFolderRefreshWorker

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Log.d("BootReceiver", "Boot completed, scheduling background work")

            val workManager = WorkManager.getInstance(context)

            // Schedule live folder refresh
            workManager.enqueue(LiveFolderRefreshWorker.createPeriodicWorkRequest())
        }
    }
}
