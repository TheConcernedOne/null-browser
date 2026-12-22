/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.updates

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import app.zen.browser.BuildConfig
import app.zen.browser.R
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.prefs.PreferencesRepository
import app.zen.browser.ui.main.MainActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Main-process, application-owned. Every foreground entry checks the persisted daily gate. */
class ReleaseUpdates(private val context: Context, private val prefs: PreferencesRepository) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    // A dedicated client has no cookies, credentials, logging interceptors or browser state.
    private val client = OkHttpClient.Builder()
        .callTimeout(10, TimeUnit.SECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()
    private val _available = MutableStateFlow<AvailableRelease?>(null)
    val available = _available.asStateFlow()
    private val _checking = MutableStateFlow(false)
    val checking = _checking.asStateFlow()
    private val _result = MutableStateFlow<String?>(null)
    val result = _result.asStateFlow()

    fun check(manual: Boolean = false) {
        if (_checking.value) return
        _checking.value = true
        scope.launch {
            try {
                val savedTag = prefs.get(PrefKeys.UPDATE_AVAILABLE_TAG, "")
                val savedUrl = prefs.get(PrefKeys.UPDATE_AVAILABLE_URL, "")
                _available.value = if (isNewerRelease(savedTag, BuildConfig.RELEASE_TAG) && isReleasePage(savedUrl))
                    AvailableRelease(savedTag, savedUrl) else null
                val enabled = prefs.get(PrefKeys.CHECK_FOR_UPDATES, true)
                val now = System.currentTimeMillis()
                val last = prefs.get(PrefKeys.UPDATES_LAST_ATTEMPT, 0L)
                if (!manual && !releaseCheckDue(enabled, last, now)) return@launch
                // Failed/offline attempts count too; a manual check always bypasses the gate.
                prefs.update(PrefKeys.UPDATES_LAST_ATTEMPT, now)
                _result.value = null
                val release = withContext(Dispatchers.IO) { fetchLatest() }
                val newer = isNewerRelease(release.tag, BuildConfig.RELEASE_TAG)
                prefs.update(PrefKeys.UPDATE_AVAILABLE_URL, if (newer) release.url else "")
                prefs.update(PrefKeys.UPDATE_AVAILABLE_TAG, if (newer) release.tag else "")
                _available.value = release.takeIf { newer }
                _result.value = if (newer) "Pocket Zen ${release.tag} is available" else "You're up to date"
                if (newer && enabled) notifyOnce(release)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _result.value = "Couldn't check for updates. Check your connection and try again."
            } finally {
                _checking.value = false
            }
        }
    }

    private fun fetchLatest(): AvailableRelease {
        val request = Request.Builder().url(LATEST_RELEASE_API)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Pocket-Zen")
            .build()
        return client.newCall(request).execute().use { response ->
            // A repository without a published release has no update available.
            if (response.code == 404) return@use AvailableRelease(BuildConfig.RELEASE_TAG, RELEASES_PAGE)
            if (!response.isSuccessful) throw IOException("Release check failed")
            val json = JSONObject(response.body?.string() ?: throw IOException("Empty release response"))
            val tag = json.getString("tag_name")
            val url = json.getString("html_url")
            if (!isReleasePage(url) || !tag.matches(Regex("[vV]?[0-9]+(\\.[0-9]+)*"))) {
                throw IOException("Invalid release response")
            }
            AvailableRelease(tag, url)
        }
    }

    private suspend fun notifyOnce(release: AvailableRelease) {
        if (prefs.get(PrefKeys.UPDATES_NOTIFIED_TAG, "") == release.tag) return
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (!manager.areNotificationsEnabled()) return
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Updates", NotificationManager.IMPORTANCE_DEFAULT))
        if (manager.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE) return
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse(release.url)
        }
        val pending = PendingIntent.getActivity(context, 5101, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        manager.notify(5101, NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_update_notification)
            .setContentTitle("Pocket Zen ${release.tag} is available")
            .setContentText("Open release page")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build())
        prefs.update(PrefKeys.UPDATES_NOTIFIED_TAG, release.tag)
    }

    private companion object { const val CHANNEL = "updates" }
}
