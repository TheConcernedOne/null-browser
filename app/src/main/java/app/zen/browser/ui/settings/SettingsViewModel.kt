/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.asFlow
import androidx.lifecycle.viewModelScope
import app.zen.browser.ZenBrowserApp
import app.zen.browser.db.FolderDao
import app.zen.browser.db.ZenDatabase
import app.zen.browser.gecko.CookiePolicy
import app.zen.browser.gecko.EngineConfig
import app.zen.browser.gecko.TrackingProtection
import app.zen.browser.gecko.StoredSitePermissions
import app.zen.browser.gecko.groupStoredPermissions
import app.zen.browser.model.Tab
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission
import app.zen.browser.prefs.ModsOptions
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.prefs.modsOptionsFlow
import app.zen.browser.prefs.resetMods
import app.zen.browser.prefs.restoreMods
import app.zen.browser.prefs.ToolbarMode
import app.zen.browser.prefs.CloseInactiveTabs
import app.zen.browser.prefs.OpenLinksInApps
import app.zen.browser.prefs.PASSCODE_UNREADABLE
import app.zen.browser.prefs.readPasscodeFailClosed
import app.zen.browser.prefs.savePasscode
import app.zen.browser.prefs.PreferencesRepository
import app.zen.browser.privacy.clearBrowsingData
import app.zen.browser.privacy.clearTargetsFor
import app.zen.browser.privacy.itemsToEnable
import app.zen.browser.ui.main.DEFAULT_WORKSPACE_ID
import app.zen.browser.ui.main.NewTabChoice
import app.zen.browser.ui.main.desktopSitesWith
import app.zen.browser.ui.main.lockedGroupIds
import app.zen.browser.ui.main.parseDesktopSites
import app.zen.browser.ui.main.storeLockChange
import app.zen.browser.ui.main.SearchEngine
import app.zen.browser.ui.main.ToolbarPosition
import app.zen.browser.ui.theme.ThemeMode
import app.zen.browser.ui.theme.ZenAccent
import app.zen.browser.ui.theme.saveQuickPick
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import org.mozilla.geckoview.StorageController
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Settings that the app actually honours. Every value here has a consumer: the engine ([EngineConfig]),
 * the theme, or the browser screen.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    application: Application,
    private val prefs: PreferencesRepository,
    private val database: ZenDatabase,
    val passwords: app.zen.browser.passwords.LoginRepository,
) : AndroidViewModel(application) {

    val extensionManager = getApplication<ZenBrowserApp>().let { app ->
        app.geckoRuntime
        app.extensions
    }

    val releaseUpdates = getApplication<ZenBrowserApp>().releaseUpdates
    val translations = getApplication<ZenBrowserApp>().translations
    val offerTranslation = state(PrefKeys.OFFER_TRANSLATION, true)
    private val _translationModels = MutableStateFlow<List<app.zen.browser.gecko.TranslationModel>>(emptyList())
    val translationModels = _translationModels.asStateFlow()
    private val _modelsBusy = MutableStateFlow(false)
    val modelsBusy = _modelsBusy.asStateFlow()
    private val _modelsError = MutableStateFlow<String?>(null)
    val modelsError = _modelsError.asStateFlow()

    fun refreshTranslationModels() = modelOperation { }
    fun deleteTranslationModel(code: String) = modelOperation { translations.deleteModel(code) }

    private fun modelOperation(action: suspend () -> Unit) {
        if (_modelsBusy.value || !translations.supported.value) return
        _modelsBusy.value = true
        _modelsError.value = null
        viewModelScope.launch {
            try {
                kotlinx.coroutines.withTimeout(60_000) {
                    action()
                    _translationModels.value = translations.models()
                }
            } catch (cancelled: CancellationException) {
                if (cancelled is kotlinx.coroutines.TimeoutCancellationException) {
                    _modelsError.value = "Language model operation timed out. Try again."
                } else throw cancelled
            } catch (_: Exception) {
                _modelsError.value = "Couldn't load or delete language models. Check your connection and try again."
            } finally {
                _modelsBusy.value = false
            }
        }
    }
    val checkForUpdates = state(PrefKeys.CHECK_FOR_UPDATES, true)
    private val _sites = MutableStateFlow<List<StoredSitePermissions>>(emptyList())
    val sites = _sites.asStateFlow()
    private val _permissionsBusy = MutableStateFlow(false)
    val permissionsBusy = _permissionsBusy.asStateFlow()
    private val _permissionsError = MutableStateFlow<String?>(null)
    val permissionsError = _permissionsError.asStateFlow()
    private val storage get() = getApplication<ZenBrowserApp>().geckoRuntime.storageController

    /** Sites that keep the desktop layout (small wins). Listed next to the Gecko permissions. */
    val desktopSites: StateFlow<List<String>> = state(PrefKeys.DESKTOP_SITES, "")
        .map(::parseDesktopSites).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun forgetDesktopSite(host: String) {
        viewModelScope.launch {
            prefs.update(PrefKeys.DESKTOP_SITES, desktopSitesWith(parseDesktopSites(prefs.get(PrefKeys.DESKTOP_SITES, "")), host, false).joinToString("\n"))
        }
    }

    /** Clear on exit (small wins). The stored set is never trusted: [clearTargetsFor] filters it. */
    val clearOnExit = state(PrefKeys.CLEAR_ON_EXIT, false)
    val clearOnExitItems: StateFlow<Set<app.zen.browser.privacy.ExitClearItem>> =
        state(PrefKeys.CLEAR_ON_EXIT_DATA, emptySet<String>()).map(::clearTargetsFor)
            .stateIn(viewModelScope, SharingStarted.Eagerly, app.zen.browser.privacy.DEFAULT_EXIT_CLEAR)

    fun setClearOnExit(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) {
                // Nothing usable stored (a restored or edited setting): start from the default, so the switch can turn on.
                prefs.update(PrefKeys.CLEAR_ON_EXIT_DATA, itemsToEnable(clearOnExitItems.value).map { it.pref }.toSet())
            }
            prefs.update(PrefKeys.CLEAR_ON_EXIT, enabled)
            getApplication<ZenBrowserApp>().exitClear.setEnabled(enabled)
        }
    }

    /** An empty choice turns the feature off and goes back to the default list, so no later exit uses a stale list. */
    fun setClearOnExitItems(items: Set<app.zen.browser.privacy.ExitClearItem>) {
        viewModelScope.launch {
            if (items.isEmpty()) {
                prefs.update(PrefKeys.CLEAR_ON_EXIT, false)
                getApplication<ZenBrowserApp>().exitClear.setEnabled(false)
            }
            prefs.update(PrefKeys.CLEAR_ON_EXIT_DATA, (items.ifEmpty { app.zen.browser.privacy.DEFAULT_EXIT_CLEAR }).map { it.pref }.toSet())
        }
    }

    fun refreshSitePermissions() = permissionOperation { }

    fun setSitePermission(permission: ContentPermission, value: Int) = permissionOperation {
        if (!permission.privateMode) storage.setPermission(permission, value)
    }

    /** Gecko's clear APIs remove records entirely, including tracking exceptions that reject VALUE_PROMPT. */
    fun resetSitePermissions(host: String? = null) = permissionOperation {
        if (host == null) {
            storage.clearData(StorageController.ClearFlags.PERMISSIONS).awaitPermissions()
            prefs.update(PrefKeys.DESKTOP_SITES, "")
        } else storage.clearDataFromHost(host, StorageController.ClearFlags.PERMISSIONS).awaitPermissions()
    }

    private fun permissionOperation(action: suspend () -> Unit) {
        if (_permissionsBusy.value) return
        _permissionsBusy.value = true
        _permissionsError.value = null
        viewModelScope.launch {
            try {
                action()
                _sites.value = groupStoredPermissions(storage.allPermissions.awaitPermissions().orEmpty())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _permissionsError.value = "Couldn't load or change site permissions. Try again."
            } finally {
                _permissionsBusy.value = false
            }
        }
    }

    private fun <T> state(key: String, default: T): StateFlow<T> =
        prefs.observe(key, default).asFlow().stateIn(viewModelScope, SharingStarted.Eagerly, default)

    // General
    val playMediaInBackground = state(PrefKeys.PLAY_MEDIA_IN_BACKGROUND, true)
    val searchEngine = state(PrefKeys.SEARCH_ENGINE, SearchEngine.DUCKDUCKGO.prefValue)
    val searchCustomTemplate = state(PrefKeys.SEARCH_CUSTOM_TEMPLATE, "")
    val openLinksInApps = state(PrefKeys.OPEN_LINKS_IN_APPS, OpenLinksInApps.ASK.pref)

    // Tabs and workspaces
    val closeTabBehavior = state(PrefKeys.CLOSE_TAB_BEHAVIOR, CLOSE_SELECT_PREVIOUS)
    val tabView = state(PrefKeys.TAB_VIEW, TAB_VIEW_GRID)
    val newTabPage = state(PrefKeys.NEW_TAB_PAGE, NewTabChoice.ESSENTIALS.pref)
    val closeInactiveTabs = state(PrefKeys.CLOSE_INACTIVE_TABS, CloseInactiveTabs.NEVER.pref)

    // Appearance
    val theme = state(PrefKeys.THEME, ThemeMode.DEFAULT.pref)
    val accent = state(PrefKeys.PALETTE, ZenAccent.DEFAULT.pref)
    val colourDots = state(PrefKeys.COLOUR_DOTS, "")
    val colourGrain = state(PrefKeys.COLOUR_GRAIN, 0)
    fun pickAccent(accent: ZenAccent) { viewModelScope.launch { prefs.saveQuickPick(accent) } }
    val toolbarPosition = state(PrefKeys.TOOLBAR_POSITION, ToolbarPosition.BOTTOM.pref)
    val toolbarMode = state(PrefKeys.TOOLBAR_MODE, ToolbarMode.SCROLL.pref)
    // Mods: the 8 Mods keys as one value (PrefKeys.TAB_SWIPE is one of them).
    val mods = modsOptionsFlow(prefs).stateIn(viewModelScope, SharingStarted.Eagerly, ModsOptions())
    /** Writes the 8 defaults; returns what was stored before, for [restoreMods]. */
    /** The writes run in viewModelScope, so leaving the page or rotating cannot stop a reset halfway. */
    suspend fun resetMods() = viewModelScope.async { prefs.resetMods() }.await()
    fun restoreMods(snapshot: Map<String, Any>) { viewModelScope.launch { prefs.restoreMods(snapshot) } }

    // Privacy and security
    val trackingProtection = state(PrefKeys.TRACKING_PROTECTION, TrackingProtection.DEFAULT.pref)
    val cookiePolicy = state(PrefKeys.COOKIE_POLICY, CookiePolicy.DEFAULT.pref)
    val httpsOnly = state(PrefKeys.HTTPS_ONLY, false)
    val globalPrivacyControl = state(PrefKeys.GLOBAL_PRIVACY_CONTROL, false)
    private val initialPasscode = runBlocking { prefs.readPasscodeFailClosed() }
    // An unreadable settings file must not look like "no passcode" (it would let Settings replace the hash unasked).
    val privateTabsPasscode = prefs.observe(PrefKeys.PRIVATE_TABS_PASSCODE, "").asFlow()
        .filter { it.isNotEmpty() || initialPasscode != PASSCODE_UNREADABLE }
        .stateIn(viewModelScope, SharingStarted.Eagerly, initialPasscode)
    /** No effect without a passcode. */
    val lockAllPrivateTabs = state(PrefKeys.LOCK_ALL_PRIVATE_TABS, true)
    val privateSummary = getApplication<ZenBrowserApp>().privateSummary.asStateFlow()

    /** Whether turning the passcode off would show a group again. */
    val hasLockedGroups = database.folderDao().getAllFolders(DEFAULT_WORKSPACE_ID).map { groups -> groups.any { it.isLocked } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** Moves the open private tabs into the locked set, or makes them ordinary. Only while the locked ones are open. */
    fun setLockAllPrivateTabs(on: Boolean) {
        if (privateSummary.value.open) set(PrefKeys.LOCK_ALL_PRIVATE_TABS, on)
    }
    val savePasswords = state(PrefKeys.SAVE_PASSWORDS, true)
    val autofillLogins = state(PrefKeys.AUTOFILL_LOGINS, true)
    val androidAutofill = state(PrefKeys.ANDROID_AUTOFILL, false)
    val savedLogins = passwords.logins.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val loginExceptions = passwords.exceptions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Accessibility
    val fontFollowSystem = state(PrefKeys.FONT_FOLLOW_SYSTEM, true)
    val fontScalePercent = state(PrefKeys.FONT_SCALE_PERCENT, 100)
    val forceZoom = state(PrefKeys.FORCE_ZOOM, false)
    val reduceMotion = state(PrefKeys.REDUCE_MOTION, false)

    // For developers
    val remoteDebugging = state(PrefKeys.REMOTE_DEBUGGING, false)

    val openTabsSummary = combine(
        database.tabDao().getTabsByWorkspace(DEFAULT_WORKSPACE_ID),
        database.folderDao().getAllFolders(DEFAULT_WORKSPACE_ID), privateTabsPasscode,
    ) { tabs, groups, passcode ->
        val locked = lockedGroupIds(groups, passcode)
        tabs.filter { tab -> locked.none { it == tab.parentId } }
    }.map(::openTabsSummary)
        .stateIn(viewModelScope, SharingStarted.Eagerly, openTabsSummary(emptyList()))
    val historyCount = database.historyDao().observeCount()
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)
    private val _deleting = MutableStateFlow(false)
    val deleting = _deleting.asStateFlow()
    private val _clearResult = MutableStateFlow<ClearResult?>(null)
    val clearResult = _clearResult.asStateFlow()
    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun <T> set(key: String, value: T) {
        viewModelScope.launch { prefs.update(key, value) }
    }

    fun savePasscode(hash: String) {
        viewModelScope.launch {
            if (!storePasscode(prefs, database.folderDao(), hash))
                _messages.send(if (hash.isEmpty()) "Couldn't turn off the passcode. Try again." else "Couldn't save the passcode. Try again.")
        }
    }

    /** Tab deletion is handed back to MainActivity only after the other selected operations succeed. */
    fun clearData(targets: Set<ClearTarget>) {
        if (_deleting.value || targets.isEmpty()) return
        val selected = targets.toSet()
        _deleting.value = true
        viewModelScope.launch {
            try {
                val failed = getApplication<ZenBrowserApp>().let { clearBrowsingData(it.geckoRuntime, database, it.thumbnails, selected) }
                if (ClearTarget.PERMISSIONS in selected && ClearTarget.PERMISSIONS !in failed) prefs.update(PrefKeys.DESKTOP_SITES, "")
                _clearResult.value = ClearResult(ClearTarget.OPEN_TABS in selected, failed)
            } finally {
                _deleting.value = false
            }
        }
    }

    fun consumeClearResult() {
        _clearResult.value = null
    }

    data class ClearResult(val closeTabs: Boolean, val failed: List<ClearTarget>) {
        val message: String get() = if (failed.isEmpty()) "Browsing data deleted" else {
            "Couldn't delete: ${failed.joinToString { it.title }}. Try again." +
                if (closeTabs) " Open tabs were kept." else ""
        }
    }

    enum class ClearTarget(val title: String, val flags: Long = 0L) {
        OPEN_TABS("Open tabs and Essentials"),
        HISTORY("Browsing history"),
        PASSWORDS("Saved passwords"),
        /** Cookies, local storage, IndexedDB, service workers and other per-site storage. */
        SITE_DATA("Cookies and site data", StorageController.ClearFlags.SITE_DATA),
        CACHE("Cached images and files", StorageController.ClearFlags.ALL_CACHES),
        PERMISSIONS("Site permissions", StorageController.ClearFlags.PERMISSIONS),
    }

    companion object {
        const val CLOSE_SELECT_PREVIOUS = "select_previous"
        const val CLOSE_SELECT_NEXT = "select_next"
        const val TAB_VIEW_GRID = "grid"
        const val TAB_VIEW_LIST = "list"
    }
}

/**
 * Stores [hash], or turns the passcode off when it is empty: the groups become ordinary ones, and a later passcode does
 * not lock them again. Groups first: if the app dies in between, the passcode is still on and turning it off again
 * finishes the job. Closing the screen cancels neither write. False when it could not be stored: the old passcode stays,
 * and so do the locks of the groups.
 */
internal suspend fun storePasscode(prefs: PreferencesRepository, folders: FolderDao, hash: String): Boolean = storeLockChange({
    val locked = if (hash.isEmpty()) folders.lockedFolderIds() else emptyList()
    if (hash.isEmpty()) folders.unlockAllFolders()
    try {
        prefs.savePasscode(hash)
    } catch (error: Exception) {
        locked.forEach { folders.setFolderLocked(it, true) }
        throw error
    }
}) { }

internal fun browsingDataFlags(targets: Set<SettingsViewModel.ClearTarget>): Long =
    targets.fold(0L) { flags, target -> flags or target.flags }

private suspend fun <T> GeckoResult<T>.awaitPermissions(): T? =
    suspendCancellableCoroutine { continuation ->
        accept(
            { if (continuation.isActive) continuation.resume(it) },
            { if (continuation.isActive) continuation.resumeWithException(it ?: IllegalStateException("Permission operation failed")) },
        )
    }

/** What "Open tabs and Essentials" would delete. The caller leaves out locked groups: they stay. */
internal fun openTabsSummary(tabs: List<Tab>): String {
    val (essentials, normal) = tabs.filterNot { it.isIncognito }.partition { it.isEssential }
    val open = if (normal.size == 1) "1 tab" else "${normal.size} tabs"
    return when (essentials.size) {
        0 -> open
        1 -> "$open, 1 Essential"
        else -> "$open, ${essentials.size} Essentials"
    }
}
