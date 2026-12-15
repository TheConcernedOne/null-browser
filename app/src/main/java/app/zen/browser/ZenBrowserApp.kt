package app.zen.browser

import android.app.ActivityManager
import android.app.Application
import android.os.Build
import android.os.Process
import app.zen.browser.backup.DbBackup
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import app.zen.browser.prefs.PreferencesRepositoryImpl
import dagger.hilt.android.HiltAndroidApp
import app.zen.browser.gecko.EngineConfig
import app.zen.browser.gecko.EngineSettings
import app.zen.browser.gecko.GeckoPrefs
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.runBlocking
import org.mozilla.geckoview.GeckoRuntime
import javax.inject.Inject

@HiltAndroidApp
class ZenBrowserApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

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
            EngineSettings.observe(runtime, preferencesRepository, MainScope())
        }
    }

    override fun onCreate() {
        // Before Hilt injection and before anything can open Room; Gecko's child processes skip it.
        if (isMainProcess()) DbBackup.restorePendingOnStart(this)
        super.onCreate()
        INSTANCE = this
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
}
