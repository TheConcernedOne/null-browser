package app.zen.browser.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.asFlow
import androidx.lifecycle.viewModelScope
import app.zen.browser.ZenBrowserApp
import app.zen.browser.gecko.CookiePolicy
import app.zen.browser.gecko.EngineConfig
import app.zen.browser.gecko.TrackingProtection
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.prefs.PreferencesRepository
import app.zen.browser.ui.main.SearchEngine
import app.zen.browser.ui.main.ToolbarPosition
import app.zen.browser.ui.theme.ThemeMode
import app.zen.browser.ui.theme.ZenPalette
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.mozilla.geckoview.StorageController
import javax.inject.Inject

/**
 * Settings that the app actually honours. Every value here has a consumer: the engine ([EngineConfig]),
 * the theme, or the browser screen.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    application: Application,
    private val prefs: PreferencesRepository,
) : AndroidViewModel(application) {

    private fun <T> state(key: String, default: T): StateFlow<T> =
        prefs.observe(key, default).asFlow().stateIn(viewModelScope, SharingStarted.Eagerly, default)

    // General
    val searchEngine = state(PrefKeys.SEARCH_ENGINE, SearchEngine.DUCKDUCKGO.prefValue)
    val searchCustomTemplate = state(PrefKeys.SEARCH_CUSTOM_TEMPLATE, "")

    // Tabs and workspaces
    val closeTabBehavior = state(PrefKeys.CLOSE_TAB_BEHAVIOR, CLOSE_SELECT_PREVIOUS)
    val tabView = state(PrefKeys.TAB_VIEW, TAB_VIEW_GRID)

    // Appearance
    val theme = state(PrefKeys.THEME, ThemeMode.SYSTEM.pref)
    val palette = state(PrefKeys.PALETTE, ZenPalette.ZEN.pref)
    val toolbarPosition = state(PrefKeys.TOOLBAR_POSITION, ToolbarPosition.BOTTOM.pref)

    // Privacy and security
    val trackingProtection = state(PrefKeys.TRACKING_PROTECTION, TrackingProtection.DEFAULT.pref)
    val cookiePolicy = state(PrefKeys.COOKIE_POLICY, CookiePolicy.DEFAULT.pref)
    val httpsOnly = state(PrefKeys.HTTPS_ONLY, false)
    val globalPrivacyControl = state(PrefKeys.GLOBAL_PRIVACY_CONTROL, false)

    // Accessibility
    val fontFollowSystem = state(PrefKeys.FONT_FOLLOW_SYSTEM, true)
    val fontScalePercent = state(PrefKeys.FONT_SCALE_PERCENT, 100)
    val forceZoom = state(PrefKeys.FORCE_ZOOM, false)
    val reduceMotion = state(PrefKeys.REDUCE_MOTION, false)

    // Advanced
    val remoteDebugging = state(PrefKeys.REMOTE_DEBUGGING, false)

    fun <T> set(key: String, value: T) {
        viewModelScope.launch { prefs.update(key, value) }
    }

    /** Deletes engine data for every site. [onDone] gets false if Gecko reports a failure. */
    fun clearData(target: ClearTarget, onDone: (Boolean) -> Unit) {
        val runtime = getApplication<ZenBrowserApp>().geckoRuntime
        runtime.storageController.clearData(target.flags).accept({ onDone(true) }, { onDone(false) })
    }

    enum class ClearTarget(val flags: Long) {
        /** Cookies, local storage, IndexedDB, service workers and other per-site storage. */
        SITE_DATA(StorageController.ClearFlags.SITE_DATA),
        CACHE(StorageController.ClearFlags.ALL_CACHES),
    }

    companion object {
        const val CLOSE_SELECT_PREVIOUS = "select_previous"
        const val CLOSE_SELECT_NEXT = "select_next"
        const val TAB_VIEW_GRID = "grid"
        const val TAB_VIEW_LIST = "list"
    }
}
