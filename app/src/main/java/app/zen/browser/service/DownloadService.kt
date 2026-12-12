package app.zen.browser.service

import android.app.DownloadManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.IBinder
import android.util.Log
import androidx.core.content.ContextCompat

class DownloadService : Service() {

    private var downloadManager: DownloadManager? = null

    override fun onCreate() {
        super.onCreate()
        downloadManager = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intent?.let {
            val url = it.getStringExtra("url")
            val filename = it.getStringExtra("filename")
            val mimeType = it.getStringExtra("mimeType")
            val referer = it.getStringExtra("referer")
            val userAgent = it.getStringExtra("userAgent")

            if (url != null) {
                startDownload(url, filename, mimeType, referer, userAgent)
            }
        }
        return START_NOT_STICKY
    }

    private fun startDownload(
        url: String,
        filename: String?,
        mimeType: String?,
        referer: String?,
        userAgent: String?
    ) {
        val request = DownloadManager.Request(Uri.parse(url)).apply {
            setTitle(filename ?: Uri.parse(url).lastPathSegment ?: "Download")
            setDescription("Downloading from Zen Browser")
            mimeType?.let { setMimeType(it) }
            referer?.let { addRequestHeader("Referer", it) }
            userAgent?.let { addRequestHeader("User-Agent", it) }
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalFilesDir(this@DownloadService, null, filename)
            setAllowedOverMetered(true)
            setAllowedOverRoaming(false)
        }

        downloadManager?.enqueue(request)
    }

    override fun onBind(intent: Intent?): IBinder? = null
}