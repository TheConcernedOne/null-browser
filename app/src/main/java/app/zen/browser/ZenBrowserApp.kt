/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser

import android.app.ActivityManager
import android.app.Application
import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.os.Process
import app.zen.browser.backup.DbBackup
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import app.zen.browser.prefs.PreferencesRepositoryImpl
import dagger.hilt.android.HiltAndroidApp
import app.zen.browser.gecko.EngineConfig
import app.zen.browser.gecko.EngineSettings
import app.zen.browser.gecko.Extensions
import app.zen.browser.gecko.GeckoPrefs
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import org.mozilla.geckoview.GeckoRuntime
import javax.inject.Inject

@HiltAndroidApp
class ZenBrowserApp : Application(), Configuration.Provider {

    private val _backgroundEvents = MutableStateFlow(0L)
    /** Counts whole-app background transitions, including while the browser is behind another Zen activity. */
    val backgroundEvents = _backgroundEvents.asStateFlow()
    var isInBackground = false
        private set

    /** Written by the browser, read by Settings. */
    val privateSummary = MutableStateFlow(app.zen.browser.ui.main.PrivateSummary())

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject lateinit var loginStorage: app.zen.browser.gecko.LoginStorage

    @Inject lateinit var database: app.zen.browser.db.ZenDatabase

    /** The one store of page pictures: the browser and Clear on exit must share its lock. */
    val thumbnails by lazy { app.zen.browser.ui.main.ThumbnailStore(this) }

    /** Clear on exit (small wins). */
    val exitClear by lazy { app.zen.browser.privacy.ExitClear(this, database, preferencesRepository, thumbnails) {
        app.zen.browser.privacy.clearBrowsingData(geckoRuntime, database, thumbnails, it)
    } }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    // Start Gecko on the first browser session. Its child service processes also run Application.onCreate().
    internal val geckoRuntime: GeckoRuntime by lazy {
        // Privacy settings must be in force before the first page loads, so read them once up front
        // (a small local DataStore file) instead of waiting for an observer.
        val config = runBlocking { EngineConfig.load(preferencesRepository) }
        val geckoConfig = GeckoPrefs.writeConfig(noBackupFilesDir)
        GeckoRuntime.create(this, config.runtimeSettings(geckoConfig)).also { runtime ->
            runtime.setAutocompleteStorageDelegate(loginStorage)
            extensions.start(runtime)
            EngineSettings.observe(runtime, preferencesRepository, MainScope())
            translations.start()
        }
    }

    override fun onCreate() {
        // Before Hilt injection and before anything can open Room or DataStore; Gecko's child processes skip it.
        if (isMainProcess()) DbBackup.restorePendingOnStart(this)
        super.onCreate()
        INSTANCE = this
        // Once, so the first frame already shows the right toolbar mode (a small local DataStore read).
        if (isMainProcess()) runBlocking { app.zen.browser.prefs.migrateToolbarMode(preferencesRepository) }
        if (isMainProcess()) app.zen.browser.service.Downloads.restore(this)
        if (isMainProcess()) app.zen.browser.gecko.deleteOldUploads(app.zen.browser.gecko.uploadRoot(this))
        registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            private var started = 0

            override fun onActivityStarted(activity: Activity) {
                if (started == 0 && isMainProcess()) releaseUpdates.check()
                started++
                isInBackground = false
                mediaPlayback.setAppInBackground(false)
            }

            override fun onActivityStopped(activity: Activity) {
                started--
                if (started == 0 && !activity.isChangingConfigurations) {
                    isInBackground = true
                    mediaPlayback.setAppInBackground(true)
                    _backgroundEvents.value++
                }
            }

            override fun onActivityCreated(activity: Activity, state: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    private fun isMainProcess(): Boolean {
        val name = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            getProcessName()
        } else {
            val pid = Process.myPid()
            getSystemService(ActivityManager::class.java)?.runningAppProcesses?.firstOrNull { it.pid == pid }?.processName
        }
        return name == packageName
    }

    companion object {
        @Volatile private var INSTANCE: ZenBrowserApp? = null

        fun getInstance(): ZenBrowserApp = checkNotNull(INSTANCE)
        fun getRuntime(): GeckoRuntime? = INSTANCE?.geckoRuntime
    }

    // Preferences Repository - isolates DataStore from KAPT
    val preferencesRepository by lazy {
        PreferencesRepositoryImpl(this)
    }

    val extensions by lazy { Extensions(preferencesRepository) }

    val translations by lazy { app.zen.browser.gecko.Translations() }

    val releaseUpdates by lazy { app.zen.browser.updates.ReleaseUpdates(this, preferencesRepository) }

    val mediaPlayback by lazy { app.zen.browser.service.MediaPlaybackController(this, preferencesRepository) }
}
