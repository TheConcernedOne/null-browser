package app.zen.browser

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import app.zen.browser.prefs.PreferencesRepositoryImpl
import dagger.hilt.android.HiltAndroidApp
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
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
        val contentBlocking = ContentBlocking.Settings.Builder()
            .antiTracking(ContentBlocking.AntiTracking.STRICT)
            .enhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.STRICT)
            .cookieBehavior(ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY)
            .cookieBehaviorPrivateMode(ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY)
            .build()
        val settings = GeckoRuntimeSettings.Builder()
            .contentBlocking(contentBlocking)
            .preferredColorScheme(GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM)
            .build()
        GeckoRuntime.create(this, settings)
    }

    override fun onCreate() {
        super.onCreate()
        INSTANCE = this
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
