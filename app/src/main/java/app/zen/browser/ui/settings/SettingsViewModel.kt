package app.zen.browser.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.viewModelScope
import app.zen.browser.prefs.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    application: Application,
    private val prefsRepository: PreferencesRepository
) : AndroidViewModel(application) {

    // General
    val homepage: LiveData<String> = prefsRepository.observe("zen.general.homepage", "https://zen-browser.app")
    val searchEngine: LiveData<String> = prefsRepository.observe("zen.general.search_engine", "duckduckgo")
    val searchCustomTemplate: LiveData<String> = prefsRepository.observe("zen.general.search_custom_template", "")
    val theme: LiveData<String> = prefsRepository.observe("zen.general.theme", "system")
    val compactMode: LiveData<Boolean> = prefsRepository.observe("zen.general.compact_mode", false)
    val verticalTabs: LiveData<Boolean> = prefsRepository.observe("zen.general.vertical_tabs", true)

    // Workspaces
    val workspacesEnabled: LiveData<Boolean> = prefsRepository.observe("zen.workspaces.enabled", true)
    val autoCreateWorkspace: LiveData<Boolean> = prefsRepository.observe("zen.workspaces.auto_create", false)

    // Tabs
    val tabBehavior: LiveData<String> = prefsRepository.observe("zen.tabs.behavior", "new_tab_after_current")
    val closeTabBehavior: LiveData<String> = prefsRepository.observe("zen.tabs.close_behavior", "select_previous")

    // Glance
    val glanceEnabled: LiveData<Boolean> = prefsRepository.observe("zen.glance.enabled", true)
    val glancePreviewDelay: LiveData<Int> = prefsRepository.observe("zen.glance.preview_delay_ms", 300)
    val glancePreviewSize: LiveData<String> = prefsRepository.observe("zen.glance.preview_size", "medium")

    // Split View
    val splitViewEnabled: LiveData<Boolean> = prefsRepository.observe("zen.splitview.enabled", true)
    val splitViewDefaultLayout: LiveData<String> = prefsRepository.observe("zen.splitview.default_layout", "horizontal")

    // Compact Mode
    val compactAutoHideToolbar: LiveData<Boolean> = prefsRepository.observe("zen.compact.auto_hide_toolbar", true)
    val compactAutoHideSidebar: LiveData<Boolean> = prefsRepository.observe("zen.compact.auto_hide_sidebar", false)

    // Mods
    val modsEnabled: LiveData<Boolean> = prefsRepository.observe("zen.mods.enabled", true)
    val modsAutoUpdate: LiveData<Boolean> = prefsRepository.observe("zen.mods.auto_update", true)

    // Boosts
    val boostsEnabled: LiveData<Boolean> = prefsRepository.observe("zen.boosts.enabled", true)

    // Space Routing
    val spaceRoutingEnabled: LiveData<Boolean> = prefsRepository.observe("zen.spacerouting.enabled", true)

    // Live Folders
    val liveFoldersEnabled: LiveData<Boolean> = prefsRepository.observe("zen.livefolders.enabled", true)

    // Extensions
    val extensionsEnabled: LiveData<Boolean> = prefsRepository.observe("zen.extensions.enabled", true)
    val allowUnknownSources: LiveData<Boolean> = prefsRepository.observe("zen.extensions.allow_unknown_sources", false)

    // Privacy
    val blockTrackers: LiveData<Boolean> = prefsRepository.observe("zen.privacy.block_trackers", true)
    val blockThirdPartyCookies: LiveData<Boolean> = prefsRepository.observe("zen.privacy.block_third_party_cookies", true)
    val httpsOnly: LiveData<Boolean> = prefsRepository.observe("zen.privacy.https_only", true)
    val doh: LiveData<String> = prefsRepository.observe("zen.privacy.doh", "cloudflare")
    val clearOnExit: LiveData<Boolean> = prefsRepository.observe("zen.privacy.clear_on_exit", false)

    // Appearance
    val accentColor: LiveData<String> = prefsRepository.observe("zen.appearance.accent_color", "#0066CC")
    val fontSize: LiveData<Int> = prefsRepository.observe("zen.appearance.font_size", 14)
    val fontFamily: LiveData<String> = prefsRepository.observe("zen.appearance.font_family", "system")
    val roundedCorners: LiveData<Boolean> = prefsRepository.observe("zen.appearance.rounded_corners", true)
    val animationsEnabled: LiveData<Boolean> = prefsRepository.observe("zen.appearance.animations", true)
    val density: LiveData<String> = prefsRepository.observe("zen.appearance.density", "normal")

    // Developer
    val developerEnabled: LiveData<Boolean> = prefsRepository.observe("zen.developer.enabled", false)
    val remoteDebugging: LiveData<Boolean> = prefsRepository.observe("zen.developer.remote_debugging", false)
    val showPerformance: LiveData<Boolean> = prefsRepository.observe("zen.developer.show_performance", false)
    val customUserAgent: LiveData<String> = prefsRepository.observe("zen.developer.custom_user_agent", "")

    // Helper functions to update preferences
    fun setHomepage(value: String) = updatePref("zen.general.homepage", value)
    fun setSearchEngine(value: String) = updatePref("zen.general.search_engine", value)
    fun setSearchCustomTemplate(value: String) = updatePref("zen.general.search_custom_template", value)
    fun setTheme(value: String) = updatePref("zen.general.theme", value)
    fun setCompactMode(value: Boolean) = updatePref("zen.general.compact_mode", value)
    fun setVerticalTabs(value: Boolean) = updatePref("zen.general.vertical_tabs", value)
    fun setWorkspacesEnabled(value: Boolean) = updatePref("zen.workspaces.enabled", value)
    fun setAutoCreateWorkspace(value: Boolean) = updatePref("zen.workspaces.auto_create", value)
    fun setTabBehavior(value: String) = updatePref("zen.tabs.behavior", value)
    fun setCloseTabBehavior(value: String) = updatePref("zen.tabs.close_behavior", value)
    fun setGlanceEnabled(value: Boolean) = updatePref("zen.glance.enabled", value)
    fun setGlancePreviewDelay(value: Int) = updatePref("zen.glance.preview_delay_ms", value)
    fun setGlancePreviewSize(value: String) = updatePref("zen.glance.preview_size", value)
    fun setSplitViewEnabled(value: Boolean) = updatePref("zen.splitview.enabled", value)
    fun setSplitViewDefaultLayout(value: String) = updatePref("zen.splitview.default_layout", value)
    fun setCompactAutoHideToolbar(value: Boolean) = updatePref("zen.compact.auto_hide_toolbar", value)
    fun setCompactAutoHideSidebar(value: Boolean) = updatePref("zen.compact.auto_hide_sidebar", value)
    fun setModsEnabled(value: Boolean) = updatePref("zen.mods.enabled", value)
    fun setModsAutoUpdate(value: Boolean) = updatePref("zen.mods.auto_update", value)
    fun setBoostsEnabled(value: Boolean) = updatePref("zen.boosts.enabled", value)
    fun setSpaceRoutingEnabled(value: Boolean) = updatePref("zen.spacerouting.enabled", value)
    fun setLiveFoldersEnabled(value: Boolean) = updatePref("zen.livefolders.enabled", value)
    fun setExtensionsEnabled(value: Boolean) = updatePref("zen.extensions.enabled", value)
    fun setAllowUnknownSources(value: Boolean) = updatePref("zen.extensions.allow_unknown_sources", value)
    fun setBlockTrackers(value: Boolean) = updatePref("zen.privacy.block_trackers", value)
    fun setBlockThirdPartyCookies(value: Boolean) = updatePref("zen.privacy.block_third_party_cookies", value)
    fun setHttpsOnly(value: Boolean) = updatePref("zen.privacy.https_only", value)
    fun setDoh(value: String) = updatePref("zen.privacy.doh", value)
    fun setClearOnExit(value: Boolean) = updatePref("zen.privacy.clear_on_exit", value)
    fun setAccentColor(value: String) = updatePref("zen.appearance.accent_color", value)
    fun setFontSize(value: Int) = updatePref("zen.appearance.font_size", value)
    fun setFontFamily(value: String) = updatePref("zen.appearance.font_family", value)
    fun setRoundedCorners(value: Boolean) = updatePref("zen.appearance.rounded_corners", value)
    fun setAnimationsEnabled(value: Boolean) = updatePref("zen.appearance.animations", value)
    fun setDensity(value: String) = updatePref("zen.appearance.density", value)
    fun setDeveloperEnabled(value: Boolean) = updatePref("zen.developer.enabled", value)
    fun setRemoteDebugging(value: Boolean) = updatePref("zen.developer.remote_debugging", value)
    fun setShowPerformance(value: Boolean) = updatePref("zen.developer.show_performance", value)
    fun setCustomUserAgent(value: String) = updatePref("zen.developer.custom_user_agent", value)

    private fun <T> updatePref(key: String, value: T) {
        viewModelScope.launch {
            prefsRepository.update(key, value)
        }
    }
}
