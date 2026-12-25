/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.asFlow
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import androidx.work.WorkManager
import app.zen.browser.R
import app.zen.browser.ZenBrowserApp
import app.zen.browser.db.ZenDatabase
import app.zen.browser.gecko.ExternalLink
import app.zen.browser.gecko.HistoryRecorder
import app.zen.browser.gecko.LinkTarget
import app.zen.browser.gecko.PagePrompt
import app.zen.browser.gecko.LinkContext
import app.zen.browser.gecko.SitePermission
import app.zen.browser.gecko.SitePermissionState
import app.zen.browser.gecko.FindResult
import app.zen.browser.gecko.SiteSecurity
import app.zen.browser.gecko.TrackingProtection
import app.zen.browser.gecko.ZenGeckoSession
import app.zen.browser.gecko.classifyLink
import app.zen.browser.gecko.externalLinkFor
import app.zen.browser.model.Tab
import app.zen.browser.model.Bookmark
import app.zen.browser.model.BookmarkFolder
import app.zen.browser.model.TabFolder
import app.zen.browser.model.Workspace
import app.zen.browser.prefs.ModsOptions
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.prefs.modsOptionsFlow
import app.zen.browser.prefs.ToolbarMode
import app.zen.browser.prefs.hashPasscode
import app.zen.browser.prefs.passcodeNeedsUpgrade
import app.zen.browser.prefs.PreferencesRepository
import app.zen.browser.prefs.CloseInactiveTabs
import app.zen.browser.prefs.OpenLinksInApps
import app.zen.browser.prefs.readPasscodeFailClosed
import app.zen.browser.prefs.savePasscode
import app.zen.browser.service.DownloadOffer
import app.zen.browser.service.DownloadResult
import app.zen.browser.service.Downloads
import app.zen.browser.service.PRIVATE_FILE_LABEL
import app.zen.browser.service.downloadSize
import app.zen.browser.service.downloadValidator
import app.zen.browser.service.resolveDownloadName
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebResponse
import javax.inject.Inject

/** Per-tab state that only matters while the app runs (never persisted). */
data class TabRuntime(
    /** null while not loading; 0 = started, nothing reported yet. */
    val progress: Int? = null,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val failed: Boolean = false,
    val crashed: Boolean = false,
    val security: SiteSecurity? = null,
    val trackersBlocked: Int = 0,
    val desktopMode: Boolean = false,
    /** Sticky for this tab's lifetime, including session suspension. */
    val hasShownPage: Boolean = false,
    val readerView: Boolean = false,
    val readerable: Boolean = false,
) {
    val isLoading: Boolean get() = progress != null
}

enum class ToolbarPosition(val pref: String) {
    BOTTOM("bottom"), TOP("top");

    companion object {
        fun fromPref(value: String?) = entries.firstOrNull { it.pref == value } ?: BOTTOM
    }
}

/** One-off things the screen must show or do. */
sealed interface BrowserEvent {
    data class OpenExternal(val link: ExternalLink, val host: String, val ask: Boolean = true) : BrowserEvent
    data class Message(val text: String) : BrowserEvent
    data class TabClosed(val title: String) : BrowserEvent
    data class TabsClosed(val count: Int, val pinnedKept: Int = 0) : BrowserEvent
    /** [groupId]/[groupTitle]: the group a pinned tab was taken out of. [undoable] shows an Undo action. */
    data class PinChanged(
        val tabId: String, val title: String, val pinned: Boolean,
        val groupId: String?, val groupTitle: String?, val undoable: Boolean,
        /** Tab ids in order before the change, so Undo puts the tab (and its group) back where it was. */
        val previousOrder: List<String> = emptyList(),
    ) : BrowserEvent
    /** A swipe or close hit a pinned tab; the snackbar offers Unpin. */
    data class PinnedStayPut(val tabIds: Set<String>) : BrowserEvent
    /** A tab became an Essential or went back to the tabs. [before] and [order] let Undo put it back. */
    data class EssentialsChanged(val before: Tab, val order: List<String>) : BrowserEvent {
        val added: Boolean get() = !before.isEssential
    }
    data class InactiveTabsClosed(val count: Int) : BrowserEvent
    data class TabOpened(val tabId: String, val isPrivate: Boolean) : BrowserEvent
    data class PermissionBlocked(val notice: PermissionNotice) : BrowserEvent
    /** [bookmark] is the row Undo restores (Removed, Moved) or deletes (Saved); [folderName] is where it went (null: top level). [tab] showed the page; null when no tab did, or after a restore. */
    data class BookmarkChanged(
        val bookmark: Bookmark, val kind: Kind, val folderName: String? = null, val isPrivate: Boolean = false, val tab: Tab? = null,
    ) : BrowserEvent {
        enum class Kind { Saved, Removed, Moved }
        val added: Boolean get() = kind == Kind.Saved
    }
}

const val NEW_TAB_URL = "about:blank"
private const val WARM_UP_TIMEOUT_MS = 1_000L
private const val PASSCODE_CHECK_DEBOUNCE_MS = 100L
const val DEFAULT_WORKSPACE_ID = "default"
private const val THUMBNAIL_DELAY_MS = 600L

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MainViewModel @Inject constructor(
    application: Application,
    private val prefs: PreferencesRepository,
) : AndroidViewModel(application) {

    private val db = ZenDatabase.getInstance(application)
    private val tabDao = db.tabDao()
    private val workspaceDao = db.workspaceDao()
    private val folderDao = db.folderDao()
    private val historyDao = db.historyDao()
    private val bookmarkDao = db.bookmarkDao()
    private val bookmarkWrites = Mutex()
    private val bookmarkActions = BookmarkActions(bookmarkDao, prefs)
    private val tabWrites = Mutex()
    /** Set as soon as a tab is made an Essential: the cached tab list lags behind, and a close would end its page. */
    private val essentialIds = HashSet<String>()
    // Acquire on Main in callback order, then write on IO so a title cannot overtake its visit insert.
    private val historyWrites = Mutex()
    /** Asks at every visit whether the tab is locked now, because a tab can enter or leave a group. A closed tab records nothing. */
    private fun historyRecorderFor(tabId: () -> String) = object : HistoryRecorder {
        private val records get() = anyTab(tabId())?.let { locks.state.value.keyOf(it) == null } == true

        override fun onVisit(url: String) {
            if (!records) return
            val visitedAt = System.currentTimeMillis()
            viewModelScope.launch {
                historyWrites.withLock {
                    withContext(Dispatchers.IO) { historyDao.recordVisit(url, visitedAt) }
                }
            }
        }

        override fun onTitle(url: String, title: String) {
            if (!records) return
            viewModelScope.launch {
                historyWrites.withLock {
                    withContext(Dispatchers.IO) { historyDao.updateTitle(url, title) }
                }
            }
        }
    }

    // Locks (rules in TabLocks.kt). Read the small local preferences before chrome can expose any locked tab on startup.
    // An unreadable settings file keeps everything locked until the next start.
    private val locks = runBlocking { TabLocks(prefs.readPasscodeFailClosed(), prefs.get(PrefKeys.LOCK_ALL_PRIVATE_TABS, true)) }
    val lockState: StateFlow<LockState> get() = locks.state
    val privateHidden: StateFlow<Boolean> get() = locks.privateHidden

    /** Every stored tab, hidden ones too: only for work that must reach them, such as renumbering. Room is the source of truth. */
    private val storedTabs: StateFlow<OpenTabs> = tabDao.getTabsByWorkspace(DEFAULT_WORKSPACE_ID)
        .map { splitEssentials(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, OpenTabs(loaded = false))

    /** Normal tabs and Essentials, in order, without the tabs of a hidden group. One flow, so a tab moves between them in one step. */
    val openTabs: StateFlow<OpenTabs> = combine(storedTabs, locks.state) { stored, state ->
        val normal = state.visible(stored.normal)
        if (normal === stored.normal) stored else stored.copy(normal = normal)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, OpenTabs(loaded = false))

    /** What the tab counter, tray and swipe work on. Lookups of any open tab use [openTab], which includes Essentials. */
    private val tabs: List<Tab> get() = locks.state.value.visible(storedTabs.value.normal)

    /** Private tabs and their metadata live only in this ViewModel, never in a DAO or saved instance state. Hidden ones too. */
    private val _privateTabs = MutableStateFlow<List<Tab>>(emptyList())
    /** The private tabs that may be shown now. */
    val privateTabs: StateFlow<List<Tab>> = combine(_privateTabs, locks.state) { list, state -> state.visible(list) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    suspend fun awaitStartup() = startup.join()

    private val _clearingOnStart = MutableStateFlow(false)
    /** True while Clear on exit deletes data at the start; the screen shows a ring and no page loads. */
    val clearingOnStart: StateFlow<Boolean> = _clearingOnStart.asStateFlow()
    /** Shows the Quit row in the menu. */
    val clearOnExit = prefState(PrefKeys.CLEAR_ON_EXIT, false)

    /** Something the screen must do: open Bookmarks or Downloads, or put the cursor in the address field. Kept until the
     *  screen takes it, because at a cold start it is asked before the screen exists. */
    val screenRequest = MutableStateFlow<ShortcutRequest?>(null)

    /** Call after every lock or unlock: whatever belongs to a tab that is hidden now leaves the screen. */
    private fun locksChanged() {
        val state = locks.state.value
        if (state.lockAllPrivate) movePrivate(_privateTabs.value.mapTo(HashSet()) { it.id }, toLocked = true)
        else if (!state.hasPasscode && state.lockedPrivateIds.isNotEmpty()) movePrivate(state.lockedPrivateIds, toLocked = false)
        // Undo brings a closed tab back only until its lock closes.
        lastClosed = lastClosed.filterNot { locks.state.value.isHidden(it.first) }
        if (downloadOfferTab?.let(::isHidden) == true) cancelDownload()
        for ((id, session) in sessions) session.allowExtensionInstall = !refusesInstall(id)
        getApplication<ZenBrowserApp>().extensions.cancelInstallFrom(::refusesInstall)
        // [_launchedPagePrompt] stays until its picker returns, or that late answer could go to the next prompt.
        dismissHiddenPrompts(pendingPagePrompts, ::isHiddenTab)
        // Changing the tab closes its Glance card too.
        if (anyTab(_currentTabId.value)?.let(::isHidden) == true) showTab(tabs.maxByOrNull { it.lastAccessed })
    }

    /**
     * Private tabs change between ordinary and locked. The cookie jar of a session is fixed, so each page loads again
     * from its address in the other jar. Its state is not carried over: that is what the old jar gave it.
     */
    private fun movePrivate(ids: Set<String>, toLocked: Boolean) {
        val before = locks.state.value.privateSets(_privateTabs.value)
        val moving = (if (toLocked) before.ordinary else before.locked) intersect ids
        if (toLocked) locks.lockPrivateTabs(moving) else locks.unlockPrivateTabs(ids)
        // The same for a closed one that Undo can bring back.
        lastClosed = lastClosed.map { (tab, state) -> tab to state.takeUnless { tab.isIncognito && tab.id in ids } }
        if (moving.isEmpty()) return
        val current = _currentTabId.value
        if (current in moving) closeGlance()
        val private = before.ordinary + before.locked
        keepPrivateCookies(private, private - moving)
        moving.forEach { id ->
            sitePermissions.remove(id)
            sessions.remove(id)?.destroy()
            savedStates.remove(id)
        }
        runtime.update { it - moving }
        privateJars.changed(before, locks.state.value.privateSets(_privateTabs.value))
        if (current in moving) {
            _currentSession.value = null
            if (!isHiddenTab(current)) showTab(anyTab(current))
        }
    }

    private fun setLockAllPrivate(on: Boolean) {
        if (locks.setLockAllPrivate(on)) movePrivate(locks.state.value.lockedPrivateIds, toLocked = false)
    }

    /** A "New private tab" shortcut waiting for the passcode; memory only, forgotten when the address bar loses focus. */
    var privateTabPending = false

    fun requestPrivateTab() {
        if (!privateHidden.value) { createNewTab(isPrivate = true); return }
        screenRequest.value = ShortcutRequest.NewPrivateTab // the passcode is typed in the address field
    }

    /** Suspends while the passcode hash is checked off the main thread; the caller must not search the text until it returns. */
    private suspend fun unlock(key: String, input: String): PasscodeResult {
        val stored = locks.passcode // the hash the answer is about, even if Settings changes it while we wait
        val result = locks.unlock(key, input)
        if (result == PasscodeResult.WRONG) return result
        locksChanged()
        upgradePasscodeHash(input, stored)
        return result
    }

    /** Shows the locked private tabs, which are all private tabs while "Lock all private tabs" is on. See [unlock]. */
    suspend fun tryUnlockPrivate(input: String): PasscodeResult = unlock(PRIVATE_LOCK, input)

    /** A legacy (single SHA-256) or weaker hash is re-hashed with the current KDF right after a successful unlock. */
    private fun upgradePasscodeHash(input: String, stored: String) {
        if (!passcodeNeedsUpgrade(stored)) return
        viewModelScope.launch(Dispatchers.Default) {
            // Skip if the passcode was changed in Settings meanwhile.
            val upgraded = hashPasscode(input) // slow: hash first, then check nothing changed
            if (locks.passcode == stored) prefs.update(PrefKeys.PRIVATE_TABS_PASSCODE, upgraded)
        }
    }

    fun lockAll() {
        locks.lockAll()
        locksChanged()
    }

    /** Locks the locked private tabs again, and nothing else. For a group: [lockGroup]. */
    fun relockPrivate() {
        locks.lock(PRIVATE_LOCK)
        locksChanged()
    }

    /** Stores the first passcode and uses it at once, so a lock can follow. False when there is one already or it could not be stored. */
    suspend fun setFirstPasscode(input: String): Boolean {
        val hash = withContext(Dispatchers.Default) { hashPasscode(input) }
        if (locks.passcode.isNotEmpty()) return false
        val stored = storeLockChange({ prefs.savePasscode(hash); prefs.get(PrefKeys.LOCK_ALL_PRIVATE_TABS, true) }) { lockAll ->
            setLockAllPrivate(lockAll)
            locks.setPasscode(hash)
            locksChanged()
        }
        if (!stored) _events.tryEmit(BrowserEvent.Message("Couldn't save the passcode. Try again."))
        return stored
    }

    /** Every tab group row. The locks hear of a change before anything that shows groups or their tabs does. */
    private val storedGroups: StateFlow<List<TabFolder>> = folderDao.getAllFolders(DEFAULT_WORKSPACE_ID)
        .onEach { locks.setGroups(it); locksChanged() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Tab groups (see TabGroups.kt) but the hidden ones. One without tabs is hidden by the tab manager. */
    val groups: StateFlow<List<TabFolder>> = combine(storedGroups, locks.state) { list, state -> list.filterNot { state.isGroupHidden(it) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Locked groups that have tabs, open or hidden. Only for the place that asks for the passcode: names are private too. */
    val lockedGroups: StateFlow<List<TabFolder>> = combine(storedGroups, storedTabs, locks.state) { list, stored, state ->
        val used = stored.normal.mapTo(HashSet()) { it.parentId }
        list.filter { state.isGroupLocked(it) && it.id in used }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _currentTabId = MutableStateFlow<String?>(null)
    val currentTabId: StateFlow<String?> = _currentTabId.asStateFlow()

    val isBookmarked: StateFlow<Boolean> = combine(openTabs, privateTabs, currentTabId) { open, private, id ->
        findOpenTab(open.all, private, id)?.url.orEmpty()
    }.distinctUntilChanged().flatMapLatest { bookmarkDao.isBookmarked(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _currentSession = MutableStateFlow<ZenGeckoSession?>(null)
    /** The engine session on screen; null for a new-tab page that hasn't loaded anything. */
    val currentSession: StateFlow<ZenGeckoSession?> = _currentSession.asStateFlow()

    val mediaPlayback = getApplication<ZenBrowserApp>().mediaPlayback
    val translations = getApplication<ZenBrowserApp>().translations
    val offerTranslation = prefs.observe(PrefKeys.OFFER_TRANSLATION, true).asFlow()
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)
    private var browserVisible = true

    fun setBrowserVisible(visible: Boolean) {
        browserVisible = visible
        glanceSession?.setBrowserVisible(visible)
        if (!visible) earlySession.keepOnly(null)
        sessions.values.toList().forEach { it.setBrowserVisible(visible) }
    }

    fun setPictureInPicture(enabled: Boolean) { _currentSession.value?.setPictureInPicture(enabled) }

    /** Notification taps respect the existing private-tab lock; locked tabs require the passcode. */
    fun openMediaTab(tabId: String) {
        viewModelScope.launch {
            startup.join()
            selectTab(tabId)
        }
    }

    private val runtime = MutableStateFlow<Map<String, TabRuntime>>(emptyMap())
    val currentRuntime: StateFlow<TabRuntime> = combine(runtime, _currentTabId) { map, id ->
        id?.let { map[it] } ?: TabRuntime()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, TabRuntime())

    private val _fullscreen = MutableStateFlow(false)
    val fullscreen: StateFlow<Boolean> = _fullscreen.asStateFlow()

    private val _events = MutableSharedFlow<BrowserEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<BrowserEvent> = _events

    /** A download Gecko handed over, waiting for the user's Download/Cancel (DECISIONS 2026-12-14: ask first). */
    private val _downloadOffer = MutableStateFlow<DownloadOffer?>(null)
    val downloadOffer: StateFlow<DownloadOffer?> = _downloadOffer.asStateFlow()
    /** The tab the last offer came from: the offer goes when that tab is hidden. */
    private var downloadOfferTab: Tab? = null

    /** FIFO per tab, in memory only (including private prompts and entered credentials). */
    private val pendingPagePrompts = mutableMapOf<String, List<PagePrompt>>()
    private val _pagePrompt = MutableStateFlow<PagePrompt?>(null)
    val pagePrompt: StateFlow<PagePrompt?> = _pagePrompt.asStateFlow()
    private val _launchedPagePrompt = MutableStateFlow<PagePrompt?>(null)
    val launchedPagePrompt: StateFlow<PagePrompt?> = _launchedPagePrompt.asStateFlow()

    private val _linkContext = MutableStateFlow<LinkContext?>(null)
    val linkContext = _linkContext.asStateFlow()
    fun dismissLinkContext() { _linkContext.value = null }

    // Glance: one link in its own session above the current tab. The session is kept out of [sessions] but counts
    // against [maxLiveSessions] and is destroyed on close, tab change, memory pressure and when private tabs lock.
    private val _glance = MutableStateFlow<GlanceState?>(null)
    val glance: StateFlow<GlanceState?> = _glance.asStateFlow()
    private var glanceSession: ZenGeckoSession? = null
    /** The id its tab will have if "Open in tab" keeps the page. */
    private var glanceTabId: String? = null
    /** A Glance page on its way to the tab that adopts it in [sessionFor]. */
    private class AdoptedGlance(val session: ZenGeckoSession, val progress: Int?)
    private val adoptedGlances = HashMap<String, AdoptedGlance>()
    private val _glanceSession = MutableStateFlow<ZenGeckoSession?>(null)
    val glanceSessionFlow: StateFlow<ZenGeckoSession?> = _glanceSession.asStateFlow()

    fun openGlance(url: String) {
        if (!glanceCanOpen(url)) return
        val tab = currentTab() ?: return
        // Only sessions that can't be suspended block the card; with no room, say so instead of opening.
        val suspendable = suspendableSessionIds(sessions.keys.toList(), _currentTabId.value, _privateTabs.value.mapTo(HashSet()) { it.id }, playingSessionIds())
            .filterNot { it in pendingPagePrompts }.size
        if (!glanceHasRoom(sessions.size, suspendable, maxLiveSessions)) {
            _events.tryEmit(BrowserEvent.Message("Close a tab to use Glance"))
            return
        }
        closeGlance()
        if (_findOpen.value) closeFind() // its Back handler would otherwise act behind the card
        val private = tab.isIncognito
        val id = UUID.randomUUID().toString()
        val session = ZenGeckoSession(
            context = getApplication(), tabId = id, isIncognito = private, allowExtensionInstall = false,
            historyRecorder = historyRecorderFor { if (id == glanceTabId || id in adoptedGlances) tab.id else id }
                .takeIf { glanceRecordsHistory(private) },
            contextId = contextIdFor(tab),
            sitePermissions = sitePermissions.getOrPut(id) { SitePermissionState() },
        )
        fun update(change: (GlanceState) -> GlanceState) { if (glanceSession === session) _glance.update { it?.let(change) } }
        session.navigationListener = object : ZenGeckoSession.NavigationListener {
            override fun onLocationChange(url: String) = update { it.copy(url = url) }
            override fun onTitleChange(title: String) = update { it.copy(title = title) }
            override fun onLoadRequest(request: GeckoSession.NavigationDelegate.LoadRequest): Boolean {
                val web = classifyLink(request.uri) == LinkTarget.WEB
                if (web && request.target != GeckoSession.NavigationDelegate.TARGET_WINDOW_NEW) glanceDesktopFor(session, request.uri)
                return !web
            }
            override fun onPageStart(url: String) = update { it.copy(progress = 0, failed = glanceFailedAfterPageStart(it.failed, url), secure = false) }
            override fun onSecurityChange(security: SiteSecurity) = update { it.copy(secure = security.isSecure) }
            override fun onCrashChange(crashed: Boolean) { if (crashed && glanceSession === session) closeGlance() }
            override fun onPageStop(success: Boolean) = update { it.copy(progress = null) }
            override fun onHistoryChange(canGoBack: Boolean, canGoForward: Boolean) = update { it.copy(canGoBack = canGoBack) }
            override fun onLoadFailed(failed: Boolean) = update { it.copy(failed = failed) }
            override fun onFirstContentfulPaint() = update { it.copy(hasShownPage = true) }
        }
        // A download goes the normal way (the offer owns the response); the card closes if it has no page to show.
        session.downloadListener = object : ZenGeckoSession.DownloadListener {
            override fun onDownloadRequest(request: WebResponse, fromNavigation: Boolean) {
                if (glanceSession !== session) return
                val shown = _glance.value?.hasShownPage == true
                offerDownload(tab, session, request, fromNavigation)
                if (glanceClosesAfterDownload(shown)) closeGlance()
            }
        }
        session.progressListener = object : ZenGeckoSession.ProgressListener {
            override fun onProgress(progress: Float) = update { if (it.progress == null) it else it.copy(progress = progress.toInt().coerceIn(0, 100)) }
        }
        session.onKilled = { if (glanceSession === session) closeGlance() }
        session.setBrowserVisible(browserVisible)
        session.setVisible(true)
        glanceSession = session
        glanceTabId = id
        _glanceSession.value = session
        _glance.value = GlanceState(url, private)
        refreshPagePrompt()
        glanceDesktopFor(session, url)
        session.loadUrl(url)
        trimSessions()
        // Every tab session may be protected (current tab, private keeper): then there is no room for the card.
        if (sessionsOverBudget(sessions.size, true, maxLiveSessions) > 0) closeGlance()
    }

    fun closeGlance() {
        val session = glanceSession ?: return
        glanceTabId?.let { sitePermissions.remove(it) }
        glanceSession = null
        glanceTabId = null
        _glanceSession.value = null
        _glance.value = null
        refreshPagePrompt()
        session.destroy()
        // Destroying the card detached its extension session; make the current tab the active one again.
        currentTab()?.let { sessions[it.id] }?.setVisible(true)
    }

    /** System Back inside the card: one page back, then close. */
    fun glanceBack() {
        val state = _glance.value ?: return
        if (glanceBackClosesCard(state.canGoBack)) closeGlance() else glanceSession?.goBack()
    }

    /** The new tab takes over the card's live page, scroll position and history; a card with no page shown loads the address instead. */
    fun glanceToTab() {
        val state = _glance.value ?: return
        val session = glanceSession ?: return
        val id = glanceTabId
        // Where createNewTab puts it: next to the tab the card was opened from, in its group, or among its private tabs.
        val after = _currentTabId.value
        if (id == null || !glanceCanAdopt(state, session.crashed)) {
            closeGlance()
            createNewTab(state.url, select = true, isPrivate = state.isPrivate, afterTabId = after)
            return
        }
        adoptedGlances[id] = AdoptedGlance(session, state.progress) // first: the lock rules must not lose sight of the page
        // Take the card down without destroying the page: showTab closes whatever card it finds.
        glanceSession = null
        glanceTabId = null
        _glanceSession.value = null
        _glance.value = null
        refreshPagePrompt()
        session.detachFromView() // the page view of the new tab attaches it next
        createNewTab(state.url, select = true, isPrivate = state.isPrivate, afterTabId = after, tabId = id)
    }

    /** A session that no tab took over (the tab was refused or stayed hidden) is closed. */
    private fun discardAdoptedGlance(tabId: String) {
        adoptedGlances.remove(tabId)?.let { it.session.destroy(); sitePermissions.remove(tabId) }
    }
    fun downloadContextUrl(url: String) { _currentSession.value?.download(url) }

    private val _findOpen = MutableStateFlow(false)
    val findOpen = _findOpen.asStateFlow()
    private val _findResult = MutableStateFlow(FindResult())
    val findResult = _findResult.asStateFlow()
    fun openFind() { if (_currentSession.value != null) { _findResult.value = FindResult(); _findOpen.value = true } }
    fun closeFind() { _currentSession.value?.clearFind(); _findOpen.value = false; _findResult.value = FindResult() }
    fun find(text: String) { _currentSession.value?.find(text) { _findResult.value = it } }
    fun findNext(backwards: Boolean) { _currentSession.value?.findNext(backwards) { _findResult.value = it } }

    private val sitePermissions = mutableMapOf<String, SitePermissionState>()
    private val androidRequests = ArrayDeque<AndroidPermissionRequest>()
    private val _androidPermissionRequest = MutableStateFlow<AndroidPermissionRequest?>(null)
    val androidPermissionRequest = _androidPermissionRequest.asStateFlow()
    var androidPermissionLaunched = false
    private fun requestAndroid(permissions: List<String>, complete: (Map<String, Boolean>) -> Unit) {
        val app = getApplication<Application>()
        if (permissions.all { app.checkSelfPermission(it) == android.content.pm.PackageManager.PERMISSION_GRANTED }) {
            complete(permissions.associateWith { true }); return
        }
        androidRequests.addLast(AndroidPermissionRequest(permissions, complete))
        if (_androidPermissionRequest.value == null) _androidPermissionRequest.value = androidRequests.first()
    }
    fun androidPermissionsReturned(result: Map<String, Boolean>) {
        val finished = androidRequests.removeFirstOrNull() ?: return
        androidPermissionLaunched = false
        _androidPermissionRequest.value = androidRequests.firstOrNull()
        finished.complete(result)
    }
    fun permissionNoticeCurrent(notice: PermissionNotice): Boolean = _currentTabId.value == notice.tabId &&
        sitePermissions[notice.tabId]?.page == notice.page

    fun permissionActionLabel(notice: PermissionNotice): String =
        if (currentTab()?.isIncognito != true && notice.permission.canRemember) "Always allow" else "Allow once"

    fun allowPermission(notice: PermissionNotice) {
        if (!permissionNoticeCurrent(notice)) return
        requestAndroid(notice.permission.androidPermissions) { result ->
            val granted = if (notice.permission == SitePermission.LOCATION)
                result[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true
            else notice.permission.androidPermissions.all { result[it] == true }
            if (granted && permissionNoticeCurrent(notice)) {
                sessions[notice.tabId]?.allowSitePermission(notice.host, notice.permission)
            }
        }
    }

    /** With [site], only pages of that site. */
    suspend fun suggestAddress(query: String, site: SearchSite?): AddressSuggestionResult {
        // One PBKDF2 per pause in typing (the caller cancels on each key); isPasscode() runs it off the main thread.
        if (locks.state.value.hasPasscode) delay(PASSCODE_CHECK_DEBOUNCE_MS)
        if (locks.isPasscode(query)) return AddressSuggestionResult()
        // Read after the wait: the tabs may have been locked meanwhile.
        return locks.underSameLocks { state ->
            val open = state.visible(storedTabs.value.all + _privateTabs.value)
            val private = currentTab()?.isIncognito == true
            withContext(Dispatchers.IO) {
                val bookmarks = bookmarkDao.search(query.trim()).first()
                addressSuggestions(query, open, historyDao.suggest(query.trim(), 6 + open.size + bookmarks.size, site?.host.orEmpty()),
                    private, bookmarks = bookmarks, site = site)
            }
        } ?: AddressSuggestionResult() // the address field asks again when the locks change
    }

    fun markPagePromptLaunched(prompt: PagePrompt) { _launchedPagePrompt.value = prompt }
    fun pagePromptReturned(id: String) {
        if (_launchedPagePrompt.value?.id == id) _launchedPagePrompt.value = null
    }

    private fun refreshPagePrompt() {
        _pagePrompt.value = promptToShow(_glance.value != null, pendingPagePrompts[_currentTabId.value])
    }

    /** System picker results belong to the launching request, even after rotation or switching tabs. */
    fun pagePromptById(id: String): PagePrompt? = answerablePrompt(pendingPagePrompts, id, ::isHiddenTab)

    val searchEngine: StateFlow<String> = prefState(PrefKeys.SEARCH_ENGINE, "duckduckgo")
    val searchCustomTemplate: StateFlow<String> = prefState(PrefKeys.SEARCH_CUSTOM_TEMPLATE, "")
    val androidAutofill: StateFlow<Boolean> = prefState(PrefKeys.ANDROID_AUTOFILL, false)
    val toolbarMode: StateFlow<String> = prefState(PrefKeys.TOOLBAR_MODE, ToolbarMode.SCROLL.pref)
    val compactHintSeen: StateFlow<Boolean> = prefState(PrefKeys.COMPACT_HINT_SEEN, false)
    fun markCompactHintSeen() { viewModelScope.launch { prefs.update(PrefKeys.COMPACT_HINT_SEEN, true) } }
    val tabSwipe: StateFlow<Boolean> = prefState(PrefKeys.TAB_SWIPE, true)
    /** Mods (Settings > Appearance > Mods): the chrome and gesture choices; the reader ones go to the extension. */
    val mods: StateFlow<ModsOptions> = modsOptionsFlow(prefs).stateIn(viewModelScope, SharingStarted.Eagerly, ModsOptions())
    private val tabSwipeHintSeen: StateFlow<Boolean> = prefState(PrefKeys.TAB_SWIPE_HINT_SEEN, false)
    private var trayPicks = 0
    private val _tabSwipeHint = MutableStateFlow(false)
    /** The one-time "swipe the address bar" card: shown from the third tab picked in the tab manager, with 3+ tabs. */
    val tabSwipeHint: StateFlow<Boolean> = _tabSwipeHint

    fun onTrayPick(openTabs: Int) {
        if (++trayPicks >= 3 && openTabs >= 3 && tabSwipe.value && !tabSwipeHintSeen.value) _tabSwipeHint.value = true
    }

    /** [turnOff] is the card's "Turn off" button. Either way the card never shows again. */
    fun dismissTabSwipeHint(turnOff: Boolean) {
        _tabSwipeHint.value = false
        viewModelScope.launch {
            prefs.update(PrefKeys.TAB_SWIPE_HINT_SEEN, true)
            if (turnOff) prefs.update(PrefKeys.TAB_SWIPE, false)
        }
    }
    val toolbarPosition: StateFlow<ToolbarPosition> = prefs.observe(PrefKeys.TOOLBAR_POSITION, ToolbarPosition.BOTTOM.pref)
        .asFlow().map { ToolbarPosition.fromPref(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ToolbarPosition.BOTTOM)
    /** Tab manager layout, "grid" or "list". */
    val tabView: StateFlow<String> = prefState(PrefKeys.TAB_VIEW, "grid")
    private val closeBehavior: StateFlow<String> = prefState(PrefKeys.CLOSE_TAB_BEHAVIOR, "select_previous")
    val trackingProtection: StateFlow<TrackingProtection> = prefs.observe(PrefKeys.TRACKING_PROTECTION, TrackingProtection.DEFAULT.pref)
        .asFlow().map { TrackingProtection.fromPref(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, TrackingProtection.DEFAULT)

    // Live engine sessions in least-recently-used order. Hidden tabs beyond the budget are suspended:
    // their history is kept in savedStates and the session is recreated when the tab is shown again.
    private val sessions = LinkedHashMap<String, ZenGeckoSession>(16, 0.75f, true)
    private val savedStates = mutableMapOf<String, GeckoSession.SessionState>()
    /** Opened while the user types and kept out of [sessions] until a page loads in it ([warmUpNewTab]). */
    private val earlySession = EarlySession<ZenGeckoSession> { id, session ->
        session.destroy()
        sitePermissions.remove(id)
    }
    // Holds the cookie jar if closing loaded private tabs leaves only suspended/blank private tabs.
    // It has no page, listeners or saved state, so blank tabs still show the private new-tab page.
    private var privateCookieKeeper: ZenGeckoSession? = null
    private val privateJars = PrivateJars { getApplication<ZenBrowserApp>().geckoRuntime.storageController.clearDataForSessionContext(it) }

    /** Call before the last live private session closes while private tabs stay open. */
    private fun keepPrivateCookies(privateIds: Set<String>, remainingIds: Set<String>) {
        if (privateCookieKeeper == null && needsPrivateCookieKeeper(privateIds, remainingIds, sessions.keys)) {
            privateCookieKeeper = ZenGeckoSession(getApplication(), tabId = "private-cookie-keeper", isIncognito = true)
        }
    }

    private fun contextIdFor(tab: Tab): String? =
        if (tab.isIncognito) privateJars.contextId(tab.id in locks.state.value.lockedPrivateIds) else null
    private val maxLiveSessions: Int = run {
        val am = application.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        if (am.isLowRamDevice) 2 else 5
    }

    private var lastClosed: List<Pair<Tab, GeckoSession.SessionState?>> = emptyList()
    private val recentlyClosedStore = RecentlyClosedStore(db.recentlyClosedDao())
    /** Main.immediate takes this in call order, so an Undo cannot overtake the close it undoes. */
    private val closedListWrites = Mutex()
    /** Kept in Room; a group that was locked after its tab closed does not list it. */
    val recentlyClosed: StateFlow<List<Tab>> = combine(recentlyClosedStore.tabs, locks.state) { list, state ->
        list.filter { state.keyOf(it) == null }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    // Only tabs created here can be download-only: restored tabs may already have displayed a page.
    private val downloadTabCandidates = mutableSetOf<String>()
    private val previousTabs = mutableMapOf<String, String?>()
    private val thumbnails = getApplication<ZenBrowserApp>().thumbnails
    private var autoSelectOnLoad = true
    /** False until the start clear is over: no tab is shown before that, so none loads the last run's page. */
    private var tabsReady = false
    /** The tab on screen as it was when shown: Room lists a new tab a moment later, and its lock must hold until then. */
    private var shownTab: Tab? = null
    /** Converts old workspaces, tidies groups and restores the last tab; anything that creates tabs waits for it. */
    private val startup: Job

    init {
        // Run the hardware capability check even when startup restores only the new-tab page.
        getApplication<ZenBrowserApp>().geckoRuntime
        viewModelScope.launch {
            prefs.observe(PrefKeys.PRIVATE_TABS_PASSCODE, "").asFlow().collect { stored ->
                // Stored together with a first passcode, but its own flow may answer later: never lock with the old value.
                setLockAllPrivate(prefs.get(PrefKeys.LOCK_ALL_PRIVATE_TABS, true))
                locks.setPasscode(stored)
                if (getApplication<ZenBrowserApp>().isInBackground) locks.lockAll()
                locksChanged()
            }
        }
        viewModelScope.launch {
            prefs.observe(PrefKeys.LOCK_ALL_PRIVATE_TABS, true).asFlow().collect { on ->
                setLockAllPrivate(on)
                locksChanged()
            }
        }
        viewModelScope.launch {
            getApplication<ZenBrowserApp>().backgroundEvents.drop(1).collect {
                lockAll()
                viewModelScope.launch { pruneClosed() } // the app can stay in memory for weeks
            }
        }
        viewModelScope.launch {
            combine(_privateTabs, locks.state) { list, state -> state.privateSummary(list) }
                .collect { getApplication<ZenBrowserApp>().privateSummary.value = it }
        }
        // Whatever way a tab gets into a lock, what was kept of it goes. Also at the start, for a lock cut short.
        viewModelScope.launch {
            var known = emptySet<String>()
            combine(storedTabs, locks.state, _glance, _currentTabId) { stored, state, _, current ->
                // A Glance page of a locked tab counts too, and a new tab before Room lists it: both can play media.
                val glances = if (isLockedTab(current)) adoptedGlances.keys + listOfNotNull(glanceTabId) else emptySet()
                state.lockedIds(stored.all + listOfNotNull(anyTab(current))) + glances
            }.distinctUntilChanged().collect { ids ->
                mediaPlayback.setLockedTabs(ids)
                val added = ids - known
                known = ids
                if (added.isNotEmpty()) viewModelScope.launch { thumbnails.forget(added) }
            }
        }
        // Its own collector: a closed tab has no locked id, but its download can still belong to a group.
        viewModelScope.launch {
            // Until the groups are known every grouped tab counts as locked, and concealing drops a stored download for good.
            combine(storedTabs, locks.state) { stored, state -> stored.loaded && state.lockedGroupIds != null }
                .collect { known -> if (known) Downloads.conceal(getApplication(), { anyTab(it.id) }, ::hidesDownload) }
        }
        viewModelScope.launch {
            locks.state.map { if (it.hasPasscode) it.lockedGroupIds.orEmpty() else emptySet() }.distinctUntilChanged().collect { groups ->
                // Behind the closes that were decided before this lock, so their rows are written by now and go too.
                if (groups.isNotEmpty()) thumbnails.forget(closedListWrites.withLock { recentlyClosedStore.deleteGroups(groups) })
            }
        }
        startup = viewModelScope.launch {
            // Clear on exit: what the last run left is deleted before any tab is restored, so no page meets old data.
            if (!getApplication<ZenBrowserApp>().exitClear.startGate { _clearingOnStart.value = it }) {
                // The screen may not be listening yet at the start. Not a child of startup, which must not wait for it.
                viewModelScope.launch {
                    _events.subscriptionCount.first { it > 0 }
                    _events.tryEmit(BrowserEvent.Message("Couldn't clear everything. Will retry"))
                }
            }
            // Old requests had no unique name/custom tag. WorkRequest.Builder automatically tagged
            // them with the worker's fully qualified class name; retain the string for upgrade cleanup.
            WorkManager.getInstance(application)
                .cancelAllWorkByTag("app.zen.browser.service.LiveFolderRefreshWorker")
            if (workspaceDao.getAllWorkspaces().first().isEmpty()) {
                // First run, or an install from before workspaces had UI: existing tabs already use "default".
                workspaceDao.insertWorkspace(
                    Workspace(id = DEFAULT_WORKSPACE_ID, name = "Personal", icon = "🌿", isDefault = true)
                )
            }
            convertWorkspacesToGroups()
            folderDao.deleteEmptyFolders()
            // The first tab is chosen next: the locks must know the groups by now, not when their flow answers.
            locks.setGroups(folderDao.getAllFolders(DEFAULT_WORKSPACE_ID).first())
            selectMostRecentTab()
        }
        viewModelScope.launch {
            startup.join()
            // Startup closures need their Undo notice to reach the first browser screen.
            _events.subscriptionCount.first { it > 0 }
            prefs.observe(PrefKeys.CLOSE_INACTIVE_TABS, CloseInactiveTabs.NEVER.pref).asFlow()
                .distinctUntilChanged().collect { value ->
                    // A hidden tab is never closed behind the user's back.
                    val list = locks.state.value.visible(tabDao.getTabsByWorkspace(DEFAULT_WORKSPACE_ID).first())
                    val ids = inactiveTabIds(list, _currentTabId.value, CloseInactiveTabs.fromPref(value), System.currentTimeMillis()) - playingSessionIds()
                    closeTabsInternal(ids, normalTabs = splitEssentials(list).normal, inactive = true)?.join()
                }
        }
        viewModelScope.launch {
            startup.join()
            // Closed tabs older than 30 days go, and with them any page picture that no tab or list entry owns
            // (a history clear leaves some behind).
            pruneClosed()
            try {
                thumbnails.deleteExcept(tabDao.allTabs().mapTo(HashSet()) { it.id } + recentlyClosedStore.ids())
            } catch (error: Exception) {
                if (error is CancellationException) throw error
            }
        }
        viewModelScope.launch {
            // If the selected tab disappears from the database (closed elsewhere) or into a hidden group, fall back to another one.
            openTabs.collect { open ->
                val current = _currentTabId.value
                if (current != null && _privateTabs.value.none { it.id == current } &&
                    open.all.none { it.id == current } && !autoSelectOnLoad
                ) {
                    val row = tabDao.getTab(current).first()
                    if ((row == null || locks.state.value.isHidden(row)) && _currentTabId.value == current) {
                        showTab(tabs.maxByOrNull { it.lastAccessed })
                    }
                }
            }
        }
    }

    private suspend fun pruneClosed() {
        try { recentlyClosedStore.prune().forEach { thumbnails.delete(it) } } catch (error: Exception) {
            if (error is CancellationException) throw error
        }
    }

    private fun <T> prefState(key: String, default: T): StateFlow<T> =
        prefs.observe(key, default).asFlow().stateIn(viewModelScope, SharingStarted.Eagerly, default)

    private suspend fun selectMostRecentTab() {
        desktopSites.value = prefs.get(PrefKeys.DESKTOP_SITES, "") // restored tabs apply it before they load
        // Never an Essential: a tile loads only when it is tapped.
        val list = splitEssentials(tabDao.getTabsByWorkspace(DEFAULT_WORKSPACE_ID).first()).normal
        tabsReady = true
        showTab(locks.state.value.visible(list).maxByOrNull { it.lastAccessed })
        autoSelectOnLoad = false
    }

    // ---------------------------------------------------------------------------------------------------------
    // Tabs
    // ---------------------------------------------------------------------------------------------------------

    /** Any open tab, hidden or not. What the user can see or act on comes from [openTab]. */
    private fun anyTab(tabId: String?): Tab? = findOpenTab(storedTabs.value.all, _privateTabs.value, tabId)
        ?: shownTab?.takeIf { it.id == tabId }

    /** By the tab's group now: callers may hold a copy from before it moved. */
    private fun isHidden(tab: Tab): Boolean = locks.state.value.isHidden(anyTab(tab.id) ?: tab)

    private fun openTab(tabId: String?): Tab? = anyTab(tabId)?.takeUnless(::isHidden)

    fun isHiddenTab(tabId: String?): Boolean = anyTab(tabId)?.let { locks.state.value.isHidden(it) } == true

    /** See [LockState.mayInstallFrom]. */
    private fun refusesInstall(tabId: String): Boolean = anyTab(tabId)?.let { !locks.state.value.mayInstallFrom(it) } == true

    /** The tab belongs to a lock, open or not. */
    fun isLockedTab(tabId: String?): Boolean = anyTab(tabId)?.let { locks.state.value.keyOf(it) } != null

    /** A private tab opened from this tab's page would be hidden, so its link menu does not offer one. */
    fun hidesPrivateTabFrom(tabId: String?): Boolean = locks.state.value.isPrivateHidden(locked = isLockedTab(tabId))

    private fun normalTab(tabId: String): Tab? = openTab(tabId)?.takeUnless { it.isIncognito }

    /** Tabs that may join a group: normal and not pinned (a pinned tab belongs to the pinned section). */
    private fun normalIds(ids: Set<String>): Set<String> =
        tabs.filter { it.id in ids && !it.isIncognito && !it.isPinned }.mapTo(HashSet()) { it.id }

    private fun updatePrivateTab(tabId: String, change: (Tab) -> Tab) {
        _privateTabs.update { list -> list.map { if (it.id == tabId) change(it) else it } }
    }

    fun currentTab(): Tab? = openTab(_currentTabId.value)

    /**
     * Get this when an address is submitted in the field of [tabId], and call it once the text is known not to be the
     * passcode. If that tab or its lock changed since, the address is dropped: it could end up in the history of another tab.
     */
    fun addressLoader(tabId: String?): (String) -> Unit {
        fun origin() = _currentTabId.value.let { locks.originOf(it, anyTab(it)) }
        val from = origin()
        return { url -> if (from.tabId == tabId && from == origin()) loadUrl(url) }
    }

    /** Loads [url] in the current tab, or in a new one when the new-tab page shows no tab. */
    fun loadUrl(url: String) {
        val tab = currentTab()
        if (tab == null) {
            createNewTab(url)
        } else {
            if (tab.url == NEW_TAB_URL && tab.id !in sessions && tab.id !in savedStates) {
                downloadTabCandidates.add(tab.id)
            } else {
                downloadTabCandidates.remove(tab.id)
            }
            val session = sessionFor(tab)
            if (_currentSession.value !== session) {
                session.setVisible(true)
                _currentSession.value = session
            }
            session.loadUrl(url)
        }
    }

    /** A link or text from another app. Reads the engine setting directly: the StateFlows hold defaults until DataStore loads on a cold start. */
    fun openIncoming(target: IncomingTarget) {
        when (target) {
            is IncomingTarget.Open -> createNewTab(target.url)
            is IncomingTarget.Search -> viewModelScope.launch {
                // The passcode is never searched (the address bar treats it the same way).
                if (locks.isPasscode(target.text)) return@launch
                val engine = SearchEngine.fromPref(prefs.get(PrefKeys.SEARCH_ENGINE, "duckduckgo"))
                val template = prefs.get(PrefKeys.SEARCH_CUSTOM_TEMPLATE, "")
                createNewTab(searchUrl(target.text, engine, template))
            }
            IncomingTarget.Ignore -> Unit
        }
    }

    /**
     * [openerId] is the tab whose page asks for the new one, which then stays inside that tab's lock. Null: the browser's
     * own buttons and other apps, for an ordinary tab. [lockedPrivate]: a new locked private tab.
     */
    fun createNewTab(
        url: String = NEW_TAB_URL,
        select: Boolean = true,
        isPrivate: Boolean = false,
        announce: Boolean = false,
        afterTabId: String? = null,
        openerId: String? = afterTabId,
        lockedPrivate: Boolean = false,
        /** The id for the new tab: a Glance page keeps the one it was opened with. */
        tabId: String? = null,
        fromLauncher: Boolean = false,
        onCreated: () -> Unit = {},
    ) {
        val lock = if (lockedPrivate) PRIVATE_LOCK else locks.state.value.lockForPageFrom(anyTab(openerId), isPrivate)
        @Suppress("NAME_SHADOWING")
        val isPrivate = isPrivate || lock == PRIVATE_LOCK
        viewModelScope.launch {
            startup.join()
            // The lock may have closed while this waited.
            val hidden = locks.state.value.let { if (isPrivate) it.isPrivateHidden(lock == PRIVATE_LOCK) else lock in it.hiddenGroupIds }
            if (hidden) { tabId?.let(::discardAdoptedGlance); return@launch }
            val tab = tabWrites.withLock {
                val list = if (isPrivate) _privateTabs.value
                else tabDao.getTabsByWorkspace(DEFAULT_WORKSPACE_ID).first().filterNot { it.isEssential }
                val anchor = list.firstOrNull { it.id == afterTabId }
                val insertion = anchor?.let { list.indexOf(it) + 1 } ?: list.size
                val newTab = Tab(
                    // The first load from the page without a tab takes over the session opened for it.
                    id = tabId ?: earlySession.tabId.takeIf { _currentTabId.value == null && !isPrivate && select && url != NEW_TAB_URL }
                        ?: UUID.randomUUID().toString(),
                    workspaceId = DEFAULT_WORKSPACE_ID,
                    parentId = anchor?.parentId ?: lock.takeUnless { isPrivate },
                    url = url,
                    title = if (url == NEW_TAB_URL) { if (isPrivate) "New private tab" else "New tab" } else displayHost(url),
                    isIncognito = isPrivate,
                    sortOrder = insertion,
                )
                val ordered = list.toMutableList().apply { add(insertion, newTab) }
                if (isPrivate) {
                    if (lock == PRIVATE_LOCK || locks.state.value.lockAllPrivate) locks.lockPrivateTabs(listOf(newTab.id))
                    _privateTabs.value = ordered.mapIndexed { i, t -> t.copy(sortOrder = i) }
                } else db.withTransaction {
                    ordered.forEachIndexed { i, t ->
                        if (t.id == newTab.id) tabDao.insertTab(t.copy(sortOrder = i))
                        else if (t.sortOrder != i) tabDao.updateTabOrder(t.id, i)
                    }
                }
                newTab
            }
            if (url != NEW_TAB_URL) downloadTabCandidates.add(tab.id)
            previousTabs[tab.id] = _currentTabId.value
            if (select) {
                showTab(tab)
                if (url == NEW_TAB_URL && newTabOpensKeyboard(newTabChoice.value, isPrivate, fromLauncher)) {
                    screenRequest.value = ShortcutRequest.FocusAddress
                }
            }
            discardAdoptedGlance(tab.id)
            if (announce && !isHidden(tab)) _events.tryEmit(BrowserEvent.TabOpened(tab.id, isPrivate))
            onCreated()
        }
    }

    /**
     * Opens the engine session of the new-tab page while the user is still typing. The first load otherwise waits for
     * Gecko to start a page process: about 1.0 s for a search instead of 0.35 s (BUG-023). Private tabs are left out,
     * because closing an unused private session could drop the private cookie jar.
     */
    suspend fun warmUpNewTab() {
        startup.join()
        val id = _currentTabId.value
        // Room may not have listed a tab that was created a moment ago. With no tab at all, the first load creates one.
        val tab = if (id == null) Tab(workspaceId = DEFAULT_WORKSPACE_ID)
        else withTimeoutOrNull(WARM_UP_TIMEOUT_MS) { openTabs.mapNotNull { open -> open.all.firstOrNull { it.id == id } }.first() }
        if (tab == null || _currentTabId.value != id || tab.url != NEW_TAB_URL || tab.id in sessions || tab.id in savedStates) return
        // The app may have left the screen while this waited.
        if (!browserVisible || (id == null && earlySession.tabId != null)) return
        earlySession.open(tab.id) { newSession(tab) }
    }

    fun selectTab(tabId: String) {
        showTab(openTab(tabId) ?: return)
    }

    /** The one way a tab gets on screen, and so the one place its page starts to load. */
    private fun showTab(tab: Tab?) {
        if (tab != null && !tabsReady) return
        if (tab != null && isHidden(tab)) {
            showTab(null)
            return
        }
        shownTab = tab
        if (_currentTabId.value != tab?.id) { closeFind(); dismissLinkContext(); closeGlance(); cancelPdf() }
        earlySession.keepOnly(tab?.id)
        val previous = _currentTabId.value?.let { sessions[it] }
        val next = tab?.let { t ->
            // A new-tab page needs no engine session until something loads in it.
            if (t.url == NEW_TAB_URL && t.id !in sessions && t.id !in savedStates) null else sessionFor(t)
        }
        if (previous !== next) {
            previous?.setVisible(false)
            next?.setVisible(true)
        }
        _currentTabId.value = tab?.id
        refreshPagePrompt()
        _currentSession.value = next
        if (_fullscreen.value) _fullscreen.value = false
        tab?.let { t ->
            val now = System.currentTimeMillis()
            if (t.isIncognito) updatePrivateTab(t.id) { it.copy(lastAccessed = now) }
            else viewModelScope.launch { tabDao.updateLastAccessed(t.id, now) }
        }
        trimSessions()
    }

    fun closeTab(tabId: String) = closeTabs(setOf(tabId))

    /** Closes the shown mode; the tray can show a different mode from the current page. */
    fun closeAllTabs(isPrivate: Boolean = currentTab()?.isIncognito == true) =
        closeTabs(closeAllIds(if (isPrivate) locks.state.value.visible(_privateTabs.value) else tabs, isPrivate))

    /**
     * Browsing-data deletion: no Undo, no close event. Private tabs remain in memory, and the tabs of locked groups
     * stay, open or not: Settings does not count them, and hidden tabs must not be deleted unseen.
     */
    fun deleteAllNormalTabs(onDone: (Boolean) -> Unit) {
        // Invalidate Undo immediately, including a previous batch whose rows have already been deleted.
        val pendingThumbnails = lastClosed.map { it.first }.filterNot { it.isIncognito }.map { it.id }
        lastClosed = emptyList()
        viewModelScope.launch {
            val success = try {
                startup.join()
                val closedIds = recentlyClosedStore.clear()
                val (kept, closing) = db.withTransaction {
                    db.downloadJobDao().keepSourceGroups()
                    tabDao.allTabs().filterNot { it.isIncognito }.partition { locks.state.value.keyOf(it) != null }
                        .also { (_, closing) -> closing.forEach { tabDao.deleteTab(it.id) } }
                }
                val keptIds = (_privateTabs.value + kept).mapTo(HashSet()) { it.id }
                val ids = (closing.map { it.id } + sessions.keys + savedStates.keys + pendingThumbnails + closedIds)
                    .filterNot { it in keptIds }.toSet()
                // Always return to the empty normal new-tab page, even if a private tab was selected.
                showTab(null)
                ids.forEach { id ->
                    downloadTabCandidates.remove(id)
                    previousTabs.remove(id)
                    sitePermissions.remove(id)
                    sessions.remove(id)?.destroy()
                    savedStates.remove(id)
                }
                runtime.update { it - ids }
                // Try every picture even if one file cannot be removed.
                ids.map { thumbnails.delete(it) }.all { it }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
            onDone(success)
        }
    }

    /** Closes [ids]; one Undo restores all of them with their history. */
    fun closeTabs(ids: Set<String>) {
        // Pinned tabs never close from here: unpin first. Deleting browsing data is the one path that closes them.
        val pinned = tabs.filter { it.id in ids && it.isPinned }
        if (pinned.isEmpty()) { closeTabsInternal(ids); return }
        val allowed = closableIds(tabs, ids)
        if (allowed.isEmpty()) _events.tryEmit(BrowserEvent.PinnedStayPut(pinned.mapTo(HashSet()) { it.id }))
        else closeTabsInternal(allowed, pinnedKept = pinned.size)
    }

    private fun closeTabsInternal(
        requested: Set<String>,
        rememberClosed: Boolean = true,
        returnToPrevious: Boolean = false,
        justOpened: Tab? = null,
        normalTabs: List<Tab>? = null,
        inactive: Boolean = false,
        pinnedKept: Int = 0,
    ): Job? {
        // A cached download can finish before Room's tab-list flow observes the new insert.
        val normal = (normalTabs ?: tabs).let { list ->
            if (justOpened != null && !justOpened.isIncognito && list.none { it.id == justOpened.id }) list + justOpened else list
        }
        val privateList = _privateTabs.value
        // Whatever asks: a hidden tab stays, and is not the one shown next.
        val visiblePrivate = locks.state.value.visible(privateList)
        val closing = (normal + visiblePrivate).filter { it.id in requested && it.id !in essentialIds }
        if (closing.isEmpty()) return null
        val ids = closing.mapTo(HashSet()) { it.id }
        closing.forEach { secretDesktop.remove(it.id) }
        val privateSets = locks.state.value.privateSets(privateList)
        val currentId = _currentTabId.value
        val previous = if (returnToPrevious) openTab(currentId?.let { previousTabs[it] })?.takeUnless { it.id in ids } else null
        val next = previous ?: tabAfterClosing(normal, visiblePrivate, currentId, ids,
            !returnToPrevious && closeBehavior.value == "select_next")
        val previousUndo = lastClosed.filterNot { it.first.isIncognito }.mapTo(HashSet()) { it.first.id }
        var remember = emptyList<Pair<Tab, GeckoSession.SessionState?>>()
        if (rememberClosed) {
            lastClosed = closing.map { tab -> tab to (sessions[tab.id]?.saveState() ?: savedStates[tab.id]) }
            val remembered = tabsToRemember(closing) { tab -> locks.state.value.keyOf(tab) != null }.mapTo(HashSet()) { it.id }
            remember = lastClosed.filter { it.first.id in remembered }
        }
        val undoIds = lastClosed.mapTo(HashSet()) { it.first.id }
        val persistent = closing.filterNot { it.isIncognito }.map { it.id }
        val deletion = viewModelScope.launch {
            val change = closedListWrites.withLock {
                val rows = withContext(Dispatchers.Default) { remember.map { (tab, state) -> tab to state?.toString() } }
                tabWrites.withLock {
                    try { recentlyClosedStore.add(rows, closing = persistent) } catch (error: Exception) {
                        if (error is CancellationException) throw error
                        // The tabs close either way; a list that could not be saved only costs the restart.
                        db.withTransaction { db.downloadJobDao().keepSourceGroups(); persistent.forEach { tabDao.closeTab(it) } }
                        null
                    }
                }
            } ?: return@launch
            closedPicturesToDelete(change.before, previousUndo, change.after, undoIds).forEach { thumbnails.delete(it) }
        }
        val remainingPrivate = privateList.filterNot { it.id in ids }
        _privateTabs.value = remainingPrivate
        // Keep the jar before destroying the last live private session. Do not load a hidden page just for this.
        keepPrivateCookies(privateList.mapTo(HashSet()) { it.id }, remainingPrivate.mapTo(HashSet()) { it.id })
        closing.forEach { tab ->
            downloadTabCandidates.remove(tab.id)
            previousTabs.remove(tab.id)
            sitePermissions.remove(tab.id)
            sessions.remove(tab.id)?.destroy()
            savedStates.remove(tab.id)
        }
        if (remainingPrivate.isEmpty()) {
            privateCookieKeeper?.destroy()
            privateCookieKeeper = null
        }
        privateJars.changed(privateSets, locks.state.value.privateSets(remainingPrivate))
        runtime.update { it - ids }
        if (shouldCancelPdf(_pdfSaving.value?.tabId, currentId, ids)) cancelPdf()

        if (currentId != null && currentId in ids) {
            showTab(next)
        }
        if (rememberClosed) _events.tryEmit(
            if (inactive) BrowserEvent.InactiveTabsClosed(closing.size)
            else if (closing.size == 1 && pinnedKept == 0) BrowserEvent.TabClosed(closing.single().title)
            else BrowserEvent.TabsClosed(closing.size, pinnedKept)
        )
        return deletion
    }

    /** Restore a chosen recent normal tab, or Undo the last batch (including private tabs). */
    fun restoreClosedTab(tabId: String? = null) {
        // Undo takes the last batch at once, so a second tap finds nothing; a chosen tab is read from the list in Room.
        val undo = if (tabId == null) lastClosed else emptyList()
        if (tabId == null) lastClosed = emptyList()
        viewModelScope.launch {
            startup.join()
            val batch = closedListWrites.withLock {
                val found = if (tabId == null) undo
                else recentlyClosedStore.get(tabId)?.let { row -> listOf(row.toTab() to parseSessionState(row.sessionState)) }.orEmpty()
                val opening = found.map { (tab, state) -> tab.copy(workspaceId = DEFAULT_WORKSPACE_ID) to state }
                tabWrites.withLock { recentlyClosedStore.reopen(opening.map { it.first }.filterNot { it.isIncognito }) }
                opening
            }
            if (batch.isEmpty()) return@launch
            val ids = batch.mapTo(HashSet()) { it.first.id }
            lastClosed = lastClosed.filterNot { it.first.id in ids }
            batch.forEach { (tab, state) -> state?.let { savedStates[tab.id] = it } }
            val restored = batch.map { it.first }
            _privateTabs.update { (it + restored.filter { tab -> tab.isIncognito }).sortedBy { tab -> tab.sortOrder } }
            locksChanged()
            // A single tab comes back on screen, as before; after "Close all" the one that was showing does.
            val show = restored.singleOrNull() ?: restored.maxByOrNull { it.lastAccessed }
            show?.let { showTab(it.copy(lastAccessed = System.currentTimeMillis())) }
        }
    }

    // ---------------------------------------------------------------------------------------------------------
    // Thumbnails (tab manager grid)
    // ---------------------------------------------------------------------------------------------------------

    val thumbnailVersions: StateFlow<Map<String, Long>> get() = thumbnails.versions

    suspend fun thumbnail(tabId: String) = normalTab(tabId)?.takeUnless { isLockedTab(it.id) }?.let { thumbnails.load(it.id) }

    /** Pictures the tab on screen, like Firefox does when the tab counter is tapped or a page finishes loading. */
    fun captureThumbnail() {
        val tab = currentTab()?.takeUnless { it.isIncognito || isLockedTab(it.id) } ?: return
        val tabId = tab.id
        val session = _currentSession.value ?: return
        // A tab being restored passes through about:blank first; picturing that would replace the real page.
        val url = session.getUrl()
        if (url.isNullOrEmpty() || url == "about:blank") return
        session.captureBitmap { bitmap ->
            if (bitmap != null && normalTab(tabId) != null && !isLockedTab(tabId) && sessions[tabId] === session) {
                viewModelScope.launch { thumbnails.save(tabId, bitmap) }
            }
        }
    }

    fun duplicateTab(tabId: String) {
        val tab = normalTab(tabId) ?: return
        createNewTab(sessions[tabId]?.getUrl() ?: tab.url, openerId = tabId)
    }

    /**
     * Pins or unpins a normal tab. Pinned tabs sit first and leave their group ([withPinned]). [announce] shows the
     * snackbar; [undoable] adds Undo. [regroupId] puts an unpinned tab back in the group it was taken from.
     */
    fun setPinned(
        tabId: String, pinned: Boolean, announce: Boolean = true, undoable: Boolean = false,
        regroupId: String? = null, restoreOrder: List<String> = emptyList(),
    ) {
        if (tabs.none { it.id == tabId && !it.isIncognito }) return
        viewModelScope.launch {
            // Under the write lock, from the database: two quick taps each see the other's result, not a stale list.
            val event = tabWrites.withLock {
                db.withTransaction {
                    val list = freshNormalTabs()
                    val tab = list.firstOrNull { it.id == tabId } ?: return@withTransaction null
                    if (tab.isPinned == pinned) return@withTransaction null
                    val ordered = if (restoreOrder.isEmpty()) withPinned(list, tabId, pinned)
                    else list.sortedBy { t -> restoreOrder.indexOf(t.id).let { if (it < 0) Int.MAX_VALUE else it } }
                    val group = if (pinned) groups.value.firstOrNull { it.id == tab.parentId } else null
                    tabDao.setTabPinned(tabId, pinned)
                    if (pinned) tabDao.setTabParent(tabId, null)
                    else if (regroupId != null && storedGroups.value.any { it.id == regroupId }) tabDao.setTabParent(tabId, regroupId)
                    ordered.forEachIndexed { i, t -> tabDao.updateTabOrder(t.id, i) }
                    BrowserEvent.PinChanged(
                        tabId, tab.title.ifBlank { displayHost(tab.url) }, pinned, group?.id, group?.title,
                        undoable || group != null, list.map { it.id },
                    )
                }
            }
            if (announce && event != null) _events.tryEmit(event)
        }
    }

    /** Normal tabs as stored, in tab manager order (pinned first). Call inside the write lock. */
    private suspend fun freshNormalTabs(): List<Tab> = freshTabs().normal

    /** Every tab but private ones, as stored. Call inside the write lock. */
    private suspend fun freshTabs(): OpenTabs = splitEssentials(
        tabDao.allTabs().filter { !it.isIncognito && it.workspaceId == DEFAULT_WORKSPACE_ID }
            .sortedWith(compareBy<Tab> { it.sortOrder }.thenByDescending { it.lastAccessed }),
    )

    /** Unpins every pinned tab in [ids] in one write (selection mode); the first selected stays the first unpinned. */
    fun unpinTabs(ids: Set<String>) {
        if (tabs.none { it.id in ids && it.isPinned }) return
        viewModelScope.launch {
            val count = tabWrites.withLock {
                db.withTransaction {
                    var list = freshNormalTabs()
                    val targets = list.filter { it.id in ids && it.isPinned }.map { it.id }
                    targets.reversed().forEach { list = withPinned(list, it, false) }
                    targets.forEach { tabDao.setTabPinned(it, false) }
                    if (targets.isNotEmpty()) list.forEachIndexed { i, t -> tabDao.updateTabOrder(t.id, i) }
                    targets.size
                }
            }
            if (count > 0) _events.tryEmit(BrowserEvent.Message(
                getApplication<Application>().resources.getQuantityString(R.plurals.tabs_unpinned_count, count, count)))
        }
    }

    /** Undo for the pin snackbar: the opposite change, quietly, back in the group it left. */
    fun undoPin(event: BrowserEvent.PinChanged) =
        setPinned(
            event.tabId, !event.pinned, announce = false,
            regroupId = if (event.pinned) event.groupId else null, restoreOrder = event.previousOrder,
        )

    /** Moves [tabId] to [targetId]'s position within the same section (pinned or not). */
    fun moveTab(tabId: String, targetId: String) {
        if (tabId == targetId) return
        viewModelScope.launch {
            // One transaction, so the list observes a single reordering instead of one emission per row.
            tabWrites.withLock {
                db.withTransaction {
                    // The stored list, not the shown one: numbering only the visible tabs would mix up the hidden ones.
                    val list = freshNormalTabs()
                    val dragged = list.firstOrNull { it.id == tabId } ?: return@withTransaction
                    val target = list.firstOrNull { it.id == targetId } ?: return@withTransaction
                    reorderedTabs(list, dragged, target).forEachIndexed { i, t -> if (t.sortOrder != i) tabDao.updateTabOrder(t.id, i) }
                }
            }
        }
    }

    // ---------------------------------------------------------------------------------------------------------
    // Essentials (rules in Essentials.kt)
    // ---------------------------------------------------------------------------------------------------------

    /** Applies [change] to the stored tabs in one write, or nothing when it returns null. Returns the tabs before it. */
    private suspend fun changeEssentials(change: (OpenTabs) -> OpenTabs?): OpenTabs? = tabWrites.withLock {
        db.withTransaction {
            val before = freshTabs()
            val after = change(before) ?: return@withTransaction null
            val stored = before.all.associateBy { it.id }
            for (section in listOf(after.essentials, after.normal)) section.forEachIndexed { i, tab ->
                val old = stored.getValue(tab.id)
                if (tab != old) tabDao.setTabPlace(tab.id, tab.isEssential, tab.homeUrl, tab.isPinned, tab.parentId)
                if (i != old.sortOrder) tabDao.updateTabOrder(tab.id, i)
            }
            before
        }
    }

    private fun emitEssentialsChanged(tabId: String, before: OpenTabs?) {
        val all = before?.all ?: return
        _events.tryEmit(BrowserEvent.EssentialsChanged(all.first { it.id == tabId }, all.map { it.id }))
    }

    /** The page [tabId] shows now becomes its home page. */
    fun addEssential(tabId: String) {
        // An Essential must never close itself the way a tab opened for a download does.
        downloadTabCandidates.remove(tabId)
        val liveUrl = sessions[tabId]?.getUrl()
        val added = essentialIds.add(tabId)
        viewModelScope.launch {
            val before = changeEssentials { withEssential(it, tabId, liveUrl) }
            // A second tap changes nothing, and must not lift the guard the first one set.
            if (before == null && added) essentialIds -= tabId
            emitEssentialsChanged(tabId, before)
        }
    }

    /** Back to the normal tabs, open or not. */
    fun removeEssential(tabId: String) {
        viewModelScope.launch {
            val before = changeEssentials { withoutEssential(it, tabId) } ?: return@launch
            essentialIds -= tabId
            // Counts as used now, or "Close inactive tabs" could take a tile that was not opened for a while.
            tabDao.updateLastAccessed(tabId, System.currentTimeMillis())
            emitEssentialsChanged(tabId, before)
        }
    }

    fun undoEssential(event: BrowserEvent.EssentialsChanged) {
        val groupIds = storedGroups.value.mapTo(HashSet()) { it.id }
        val id = event.before.id
        if (event.before.isEssential) essentialIds += id
        viewModelScope.launch {
            val undone = changeEssentials { withEssentialUndone(it, event.before, event.order, groupIds) } != null
            if (undone != event.before.isEssential) essentialIds -= id
        }
    }

    /** [step] is -1 for earlier, 1 for later. */
    fun moveEssential(tabId: String, step: Int) {
        viewModelScope.launch { changeEssentials { movedEssential(it, tabId, step) } }
    }

    /** Opens the home page in the Essential's own tab, so Back returns to the page it was on. */
    fun openEssentialHome(tabId: String) {
        val tab = openTabs.value.essentials.firstOrNull { it.id == tabId } ?: return
        val home = tab.homeUrl ?: return
        // A tab with no page yet loads its address when shown: let that be the home page instead of loading twice.
        val cold = tabId !in sessions && tabId !in savedStates
        showTab(if (cold) tab.copy(url = home) else tab)
        if (!cold) loadUrl(home)
    }

    // ---------------------------------------------------------------------------------------------------------
    // Tab groups (Firefox-style; see TabGroups.kt)
    // ---------------------------------------------------------------------------------------------------------

    /** Puts [tabIds] in a new group. Firefox names it "Group N" unless the user typed a name. */
    fun createGroup(name: String, color: GroupColor, tabIds: Set<String>) {
        val ids = normalIds(tabIds)
        if (ids.isEmpty()) return
        val clean = name.trim().ifEmpty { nextGroupName(groups.value) }
        viewModelScope.launch {
            val group = TabFolder(
                workspaceId = DEFAULT_WORKSPACE_ID,
                title = clean,
                color = color.name,
                sortOrder = (storedGroups.value.maxOfOrNull { it.sortOrder } ?: -1) + 1,
            )
            db.withTransaction {
                folderDao.insertFolder(group)
                tabDao.setTabsParent(ids.toList(), group.id)
            }
            _events.tryEmit(BrowserEvent.Message(if (ids.size == 1) "Added to $clean" else "${ids.size} tabs added to $clean"))
        }
    }

    fun addToGroup(tabIds: Set<String>, groupId: String) {
        val ids = normalIds(tabIds)
        if (ids.isEmpty()) return
        val group = groups.value.firstOrNull { it.id == groupId } ?: return
        viewModelScope.launch {
            tabDao.setTabsParent(ids.toList(), groupId)
            _events.tryEmit(BrowserEvent.Message("Added to ${group.title}"))
        }
    }

    fun removeFromGroup(tabId: String) {
        if (normalTab(tabId) == null) return
        viewModelScope.launch { tabDao.setTabParent(tabId, null) }
    }

    fun editGroup(groupId: String, name: String, color: GroupColor) {
        if (groups.value.none { it.id == groupId }) return
        val clean = name.trim().ifEmpty { return }
        viewModelScope.launch { folderDao.setFolderInfo(groupId, clean, color.name) }
    }

    /** Keeps the tabs, without the group. */
    fun ungroup(groupId: String) {
        if (groups.value.none { it.id == groupId }) return
        viewModelScope.launch {
            db.withTransaction {
                tabDao.clearGroup(groupId)
                folderDao.deleteFolder(groupId)
            }
        }
    }

    /**
     * Closes the group's tabs, with Undo. The group row stays until the next start, so Undo brings the group back
     * with them; until then a group without tabs simply isn't shown. A hidden group: [deleteLockedGroup].
     */
    fun deleteGroup(groupId: String) {
        closeTabs(tabs.filter { it.parentId == groupId }.mapTo(HashSet()) { it.id })
    }

    /**
     * Locks the group, or locks it again when it is open. False without a passcode: the caller has one set first. True: it is
     * locked from now on, and being stored. If that fails the lock goes again and a message says so.
     */
    fun lockGroup(groupId: String): Boolean {
        if (!locks.state.value.hasPasscode || groups.value.none { it.id == groupId }) return false
        locks.lockGroup(groupId)
        locksChanged()
        viewModelScope.launch {
            // Closing the screen right after the tap must not cancel the write.
            val stored = withContext(NonCancellable) {
                try { folderDao.setFolderLocked(groupId, true) > 0 } catch (_: Exception) { false }
            }
            if (stored) return@launch
            locks.forgetGroupLock(groupId)
            locksChanged()
            _events.tryEmit(BrowserEvent.Message("Couldn't lock the group. Try again."))
        }
        return true
    }

    /** The group is open now, or [input] just opened it. False if a lock closed while [input] was checked. */
    private suspend fun opens(groupId: String, input: String): Boolean =
        groupId in locks.state.value.open || unlock(groupId, input) == PasscodeResult.OPENED

    /** Shows the tabs of a locked group until something locks it again. See [unlock]. */
    suspend fun unlockGroup(groupId: String, input: String): Boolean = opens(groupId, input)

    /** [deleteGroup] for a locked group. Needs the passcode, unless the group is open. */
    suspend fun deleteLockedGroup(groupId: String, input: String = ""): Boolean {
        if (!opens(groupId, input)) return false
        deleteGroup(groupId)
        return true
    }

    /**
     * Makes a locked group an ordinary one. Needs the passcode, unless the group is open. If the change
     * cannot be stored the group stays locked and a message says so.
     */
    suspend fun removeLock(groupId: String, input: String = ""): RemoveLockResult {
        if (!opens(groupId, input)) return RemoveLockResult.NOT_OPENED
        val result = removeGroupLock(groupId, folderDao, locks)
        if (result == RemoveLockResult.NOT_STORED) _events.tryEmit(BrowserEvent.Message(REMOVE_LOCK_FAILED))
        return result
    }

    /**
     * Opens a private tab that hides behind the passcode. False when nothing opened: there is no passcode, or the
     * locked private tabs are not open yet ([tryUnlockPrivate] first).
     */
    fun newLockedPrivateTab(onCreated: () -> Unit = {}): Boolean {
        val state = locks.state.value
        if (!state.hasPasscode || state.isPrivateHidden(locked = true)) return false
        createNewTab(isPrivate = true, lockedPrivate = true, onCreated = onCreated)
        return true
    }

    /** Makes open private tabs locked ones; their pages load again there, signed out. False without a passcode. */
    fun lockPrivateTabs(tabIds: Set<String>): Boolean {
        if (!locks.state.value.hasPasscode) return false
        movePrivate(tabIds, toLocked = true)
        locksChanged()
        return true
    }

    /** The way back, the same way. False while the locked tabs are hidden or "Lock all private tabs" is on. */
    fun unlockPrivateTabs(tabIds: Set<String>): Boolean {
        val state = locks.state.value
        if (state.lockAllPrivate || state.isPrivateHidden(locked = true)) return false
        movePrivate(tabIds, toLocked = false)
        locksChanged()
        return true
    }

    /** One-time move from workspaces to tab groups; does nothing once every tab is in the default list. */
    private suspend fun convertWorkspacesToGroups() {
        val plan = planGroupConversion(
            tabs = tabDao.allTabs(),
            workspaces = workspaceDao.getAllWorkspaces().first(),
            defaultId = DEFAULT_WORKSPACE_ID,
            newId = { java.util.UUID.randomUUID().toString() },
        )
        if (plan.isEmpty) return
        db.withTransaction {
            plan.groups.forEach { folderDao.insertFolder(it) }
            plan.moves.forEach { move ->
                tabDao.moveTabToWorkspace(move.tabId, DEFAULT_WORKSPACE_ID)
                tabDao.setTabParent(move.tabId, move.groupId)
                tabDao.updateTabOrder(move.tabId, move.sortOrder)
            }
            plan.workspacesToDelete.forEach { workspaceDao.deleteWorkspace(it) }
        }
    }

    // ---------------------------------------------------------------------------------------------------------
    // Page actions
    // ---------------------------------------------------------------------------------------------------------

    fun goBack() = _currentSession.value?.goBack()
    fun goForward() = _currentSession.value?.goForward()
    fun reload() = _currentSession.value?.reload()
    fun stop() = _currentSession.value?.stop()
    fun exitFullscreen() = _currentSession.value?.session?.exitFullScreen()
    fun toggleReaderView() { _currentSession.value?.toggleReaderView() }

    /** A session that hasn't reached its first page still reports the blank one; the tab already knows where it is going. */
    fun currentUrl(): String? = currentTab()?.let { tab ->
        sessions[tab.id]?.getUrl()?.takeUnless { it == NEW_TAB_URL } ?: tab.url.takeUnless { it == NEW_TAB_URL }
    }

    fun toggleBookmark() {
        val tab = currentTab() ?: return
        val url = currentUrl() ?: return
        viewModelScope.launch {
            bookmarkWrites.withLock {
                val change = bookmarkActions.star(url, tab.title.ifBlank { displayHost(url) }, tab.isIncognito, System.currentTimeMillis())
                if (!isHidden(tab)) _events.emit(change.copy(tab = tab)) // it names the page
            }
        }
    }

    /** Its page is behind a closed lock now, so nothing may show it. */
    fun hidesBookmark(change: BrowserEvent.BookmarkChanged): Boolean = change.tab?.let(::isHidden) == true

    /** The tab belongs to a lock, open or not, even when it has been closed since. */
    fun isLocked(tab: Tab): Boolean = locks.state.value.keyOf(anyTab(tab.id) ?: tab) != null

    fun undoBookmark(change: BrowserEvent.BookmarkChanged) {
        viewModelScope.launch { bookmarkWrites.withLock { bookmarkActions.undo(change) } }
    }

    // Folders on the star's sheet and the new tab's bookmark block
    val bookmarkFolders: StateFlow<List<BookmarkFolder>> = bookmarkDao.observeFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val newTabFolder: StateFlow<String> = prefState(PrefKeys.BOOKMARKS_NEWTAB_FOLDER, "")
    val newTabBookmarks: StateFlow<NewTabBookmarksData?> =
        combine(bookmarkDao.observeAll(), bookmarkFolders, newTabFolder) { all, folders, chosen -> newTabBookmarks(all, folders, chosen) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // Settings > Tabs > New tab page
    val newTabChoice: StateFlow<NewTabChoice> = prefs.observe(PrefKeys.NEW_TAB_PAGE, NewTabChoice.ESSENTIALS.pref).asFlow()
        .map(NewTabChoice::fromPref).stateIn(viewModelScope, SharingStarted.Eagerly, NewTabChoice.ESSENTIALS)
    val newTabBookmarksPage: StateFlow<NewTabBookmarksData?> =
        combine(bookmarkDao.observeAll(), bookmarkFolders, newTabFolder) { all, folders, chosen -> bookmarksPage(all, folders, chosen) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BookmarksPageLoading)

    fun editBookmark(url: String, title: String, folderId: String?, isPrivate: Boolean) {
        viewModelScope.launch { bookmarkWrites.withLock { bookmarkActions.edit(url, title, folderId, isPrivate) } }
    }

    /** [tab]: the one that showed the page, if any. */
    fun removeBookmark(url: String, isPrivate: Boolean, tab: Tab? = null) {
        viewModelScope.launch {
            bookmarkWrites.withLock {
                val change = bookmarkActions.remove(url, isPrivate)?.copy(tab = tab) ?: return@withLock
                if (!hidesBookmark(change)) _events.emit(change)
            }
        }
    }

    fun moveBookmark(url: String, folderId: String?) {
        viewModelScope.launch { bookmarkWrites.withLock { bookmarkActions.move(url, folderId)?.let { _events.emit(it) } } }
    }

    suspend fun createBookmarkFolder(name: String): BookmarkFolder? =
        bookmarkWrites.withLock { bookmarkDao.createFolder(name, System.currentTimeMillis()) }

    private val _pdfSaving = MutableStateFlow<PdfSaving?>(null)
    /** Set from the tap on Save as PDF until the page's PDF is handed to the download service, which has its own Cancel. */
    val pdfSaving: StateFlow<PdfSaving?> = _pdfSaving.asStateFlow()
    private var pdfJob: Job? = null

    /** Stops the PDF being made. Nothing is written to disk before the hand-over, so there is nothing to delete. */
    fun cancelPdf() {
        pdfJob?.cancel()
        pdfJob = null
        _pdfSaving.value = null
    }

    /** Saves the page as a PDF through the download service. Not for private tabs. */
    fun savePdf() {
        if (_pdfSaving.value != null) return
        val tab = currentTab() ?: return
        val session = sessions[tab.id] ?: return
        val url = currentUrl() ?: return
        val state = runtime.value[tab.id]
        if (!canSavePdf(true, tab.isIncognito, state?.crashed == true || state?.failed == true, isPdfUrl(url), state?.isLoading == true)) return
        val name = pdfFileName(tab.title, displayHost(url))
        val saving = PdfSaving(tab.id, name)
        _pdfSaving.value = saving
        pdfJob = viewModelScope.launch {
            try {
                val stream = try {
                    withTimeoutOrNull(PDF_SAVE_TIMEOUT_MS) { session.saveAsPdf().await() }
                } catch (error: Exception) {
                    if (error is CancellationException) throw error
                    null
                }
                if (stream == null) Downloads.report(DownloadResult.Failed(if (hidesDownload(tab)) PRIVATE_FILE_LABEL else name))
                else Downloads.start(getApplication<ZenBrowserApp>(),
                    DownloadOffer(Downloads.newId(), name, "application/pdf", null, stream, tab, secret = hidesDownload(tab)))
            } finally {
                if (_pdfSaving.value === saving) _pdfSaving.value = null
            }
        }
    }

    /** Hosts that keep the desktop layout. Private and locked tabs read it and never write. */
    private val desktopSites = MutableStateFlow("")
    init {
        // Kept current by hand too (toggle, startup), so a reload or restore never reads the value from before the write.
        viewModelScope.launch { prefs.observe(PrefKeys.DESKTOP_SITES, "").asFlow().collect { desktopSites.value = it } }
    }
    /** A desktop choice made in a private or locked tab: tab id to host and mode. Lives in memory, for that tab only. */
    private val secretDesktop = HashMap<String, Pair<String, Boolean>>()

    fun toggleDesktopMode() {
        val tab = currentTab() ?: return
        val session = sessions[tab.id] ?: return
        val enabled = !session.isDesktopMode()
        val host = siteKey(currentUrl())
        if (shouldSaveDesktopChoice(tab.isIncognito || isLocked(tab), host)) {
            secretDesktop.remove(tab.id) // from before its lock was removed: it would win over this choice
            val saved = desktopSitesWith(parseDesktopSites(desktopSites.value), host!!, enabled).joinToString("\n")
            desktopSites.value = saved
            viewModelScope.launch { prefs.update(PrefKeys.DESKTOP_SITES, saved) }
        } else if (host != null) secretDesktop[tab.id] = host to enabled
        session.setDesktopMode(enabled)
        updateRuntime(tab.id) { it.copy(desktopMode = enabled) }
    }

    /** Glance has no tab row or runtime entry: same remembered layout as a tab, nothing to record. */
    private fun glanceDesktopFor(session: ZenGeckoSession, url: String) {
        val host = siteKey(url) ?: return
        val desired = desiredDesktop(parseDesktopSites(desktopSites.value), host, null)
        if (desired != session.isDesktopMode()) session.setDesktopMode(desired, reload = false)
    }

    /** Before a top-level load, and when a page's location is reported (back/forward cache): the site's remembered layout. */
    private fun applyDesktopFor(tabId: String, url: String, session: ZenGeckoSession? = sessions[tabId]) {
        if (session == null) return
        val host = siteKey(url) ?: return
        val override = secretDesktop[tabId]?.takeIf { it.first == host }?.second
        val desired = desiredDesktop(parseDesktopSites(desktopSites.value), host, override)
        val change = desktopAfterLocation(desired, session.isDesktopMode()) ?: return
        session.setDesktopMode(change, reload = false)
        updateRuntime(tabId) { it.copy(desktopMode = change) }
    }

    // ---------------------------------------------------------------------------------------------------------
    // Sessions
    // ---------------------------------------------------------------------------------------------------------

    private fun newSession(tab: Tab) = ZenGeckoSession(
        context = getApplication(),
        tabId = tab.id,
        isIncognito = tab.isIncognito,
        userAgent = tab.userAgent,
        historyRecorder = historyRecorderFor { tab.id }.takeUnless { tab.isIncognito },
        contextId = contextIdFor(tab),
        sitePermissions = sitePermissions.getOrPut(tab.id) { SitePermissionState() },
    )

    private fun sessionFor(tab: Tab): ZenGeckoSession {
        sessions[tab.id]?.let { return it }
        if (adoptedGlances[tab.id]?.session?.let { glanceStillAdoptable(it.contextId, contextIdFor(tab), it.alive) } == false) {
            discardAdoptedGlance(tab.id)
        }
        val adopted = adoptedGlances.remove(tab.id)
        val session = adopted?.session ?: earlySession.take(tab.id) ?: newSession(tab)
        session.setBrowserVisible(browserVisible)
        if (tab.isIncognito) {
            // The new private session is open before the temporary cookie keeper closes.
            privateCookieKeeper?.destroy()
            privateCookieKeeper = null
        }
        val navigation = wireSession(tab, session)
        // No generated password in a locked tab, open or hidden (a private tab is refused by the session itself).
        session.generatedPasswordsAllowed = { anyTab(tab.id)?.let { locks.state.value.keyOf(it) == null } == true }
        session.allowExtensionInstall = locks.state.value.mayInstallFrom(anyTab(tab.id) ?: tab)
        sessions[tab.id] = session
        if (adopted != null) {
            // The page is already showing: no load, no restore. The new listeners start from what the card knew.
            session.onKilled = null
            updateRuntime(tab.id) {
                it.copy(
                    progress = adopted.progress, canGoBack = session.canGoBack(), canGoForward = session.canGoForward(),
                    security = session.security, trackersBlocked = session.trackerCount,
                    desktopMode = session.isDesktopMode(), hasShownPage = true,
                )
            }
            session.getUrl()?.let(navigation::onLocationChange)
            session.getTitle()?.let(navigation::onTitleChange)
            return session
        }
        val saved = savedStates.remove(tab.id)
        // A restored or recovered session starts mobile; give the site its remembered layout before it loads.
        if (tab.url != NEW_TAB_URL) applyDesktopFor(tab.id, tab.url, session)
        when {
            saved != null -> session.restoreState(saved)
            tab.url != NEW_TAB_URL -> session.loadUrl(tab.url)
        }
        return session
    }

    /** Every listener a tab's session needs, for a new session and for a Glance page a tab takes over. */
    private fun wireSession(tab: Tab, session: ZenGeckoSession): ZenGeckoSession.NavigationListener {
        val navigation = listenerFor(tab)
        session.navigationListener = navigation
        session.selectionSearchListener = { text ->
            if (_currentTabId.value == tab.id) {
                selectionSearchUrl(text, searchEngine.value, searchCustomTemplate.value)?.let { url ->
                    createNewTab(url, isPrivate = tab.isIncognito, afterTabId = tab.id)
                }
            }
        }
        session.contentListener = object : ZenGeckoSession.ContentListener {
            override fun onFullscreenChange(fullscreen: Boolean) {
                if (_currentTabId.value == tab.id) _fullscreen.value = fullscreen
            }

            override fun onContextMenu(context: LinkContext) {
                if (_currentTabId.value == tab.id) _linkContext.value = context
            }
            override fun onPermissionBlocked(host: String, permission: SitePermission, page: Long) {
                val state = sitePermissions[tab.id] ?: return
                if (_currentTabId.value == tab.id && state.shouldNotify(host, permission))
                    _events.tryEmit(BrowserEvent.PermissionBlocked(PermissionNotice(tab.id, host, permission, page)))
            }
            override fun onAndroidPermissionsRequest(permissions: List<String>, result: (Boolean) -> Unit) {
                if (_currentTabId.value != tab.id) { result(false); return }
                val page = sitePermissions[tab.id]?.page
                requestAndroid(permissions) { granted ->
                    result(_currentTabId.value == tab.id && sitePermissions[tab.id]?.page == page && permissions.all { granted[it] == true })
                }
            }
            override fun onDownloadFailed() { _events.tryEmit(BrowserEvent.Message("Download failed")) }
        }
        session.promptListener = object : ZenGeckoSession.PromptListener {
            override fun onPrompt(prompt: PagePrompt) {
                pendingPagePrompts[tab.id] = pendingPagePrompts[tab.id].orEmpty() + prompt
                refreshPagePrompt()
            }

            override fun onPromptDismissed(prompt: PagePrompt) {
                val remaining = pendingPagePrompts[tab.id].orEmpty().filterNot { it === prompt }
                if (remaining.isEmpty()) pendingPagePrompts.remove(tab.id) else pendingPagePrompts[tab.id] = remaining
                refreshPagePrompt()
            }

            override fun onPromptUpdated(previous: PagePrompt, updated: PagePrompt) {
                pendingPagePrompts[tab.id] = pendingPagePrompts[tab.id].orEmpty().map { if (it === previous) updated else it }
                refreshPagePrompt()
            }
        }
        session.progressListener = object : ZenGeckoSession.ProgressListener {
            override fun onProgress(progress: Float) {
                updateRuntime(tab.id) { if (it.progress == null) it else it.copy(progress = progress.toInt().coerceIn(0, 100)) }
            }
        }
        session.downloadListener = object : ZenGeckoSession.DownloadListener {
            override fun onDownloadRequest(request: WebResponse, fromNavigation: Boolean) {
                offerDownload(tab, session, request, fromNavigation)
            }
        }
        return navigation
    }

    // Capture the mode too: late callbacks after a private tab closes must never fall through to Room.
    private fun listenerFor(tab: Tab) = object : ZenGeckoSession.NavigationListener {
        private val tabId = tab.id
        private var lastUrl: String? = null

        override fun onLocationChange(url: String) {
            lastUrl = url
            applyDesktopFor(tabId, url)
            val now = System.currentTimeMillis()
            if (tab.isIncognito) updatePrivateTab(tabId) { it.copy(url = url, lastAccessed = now) }
            else viewModelScope.launch { tabDao.setTabUrl(tabId, url, now) }
        }

        override fun onTitleChange(title: String) {
            // A page without a <title> must not keep the previous page's title.
            val shown = tabTitleFor(title, lastUrl) ?: return
            if (tab.isIncognito) updatePrivateTab(tabId) { it.copy(title = shown) }
            else viewModelScope.launch { tabDao.setTabTitle(tabId, shown) }
        }

        override fun onLoadRequest(request: GeckoSession.NavigationDelegate.LoadRequest): Boolean {
            return when (classifyLink(request.uri)) {
                LinkTarget.WEB -> {
                    // A link for a new window loads in another session; this tab keeps its layout.
                    if (request.target != GeckoSession.NavigationDelegate.TARGET_WINDOW_NEW) applyDesktopFor(tabId, request.uri)
                    false
                }
                LinkTarget.BLOCKED -> true
                LinkTarget.EXTERNAL_APP -> {
                    // Only a tap by the user may leave the browser; pages can't launch apps on their own.
                    if (request.hasUserGesture && _currentTabId.value == tabId) {
                        val link = externalLinkFor(request.uri)
                        viewModelScope.launch {
                            val setting = OpenLinksInApps.fromPref(prefs.get(PrefKeys.OPEN_LINKS_IN_APPS, OpenLinksInApps.ASK.pref))
                            when (val decision = decideAppLink(
                                setting, request.hasUserGesture, _currentTabId.value == tabId,
                                link?.fallbackUrl, link?.intent?.dataString,
                            )) {
                                AppLinkDecision.Ignore -> Unit
                                AppLinkDecision.Ask, AppLinkDecision.OpenApp -> if (link != null) {
                                    val host = currentTab()?.url?.let(::displayHost).orEmpty()
                                    _events.emit(BrowserEvent.OpenExternal(link, host, ask = decision == AppLinkDecision.Ask))
                                }
                                is AppLinkDecision.LoadWeb -> sessions[tabId]?.loadUrl(decision.url)
                                AppLinkDecision.NoWebPage -> _events.emit(BrowserEvent.Message("No web page for this link"))
                            }
                        }
                    }
                    true
                }
            }
        }

        override fun onPageStart(url: String) {
            if (_currentTabId.value == tabId) {
                dismissLinkContext()
                if (_findOpen.value) closeFind()
            }
            updateRuntime(tabId) { it.copy(progress = 0, security = null) }
        }

        override fun onPageStop(success: Boolean) {
            updateRuntime(tabId) { it.copy(progress = null) }
            // Refresh the tab manager picture once the page has had a moment to paint.
            if (success && !tab.isIncognito) viewModelScope.launch {
                delay(THUMBNAIL_DELAY_MS)
                if (_currentTabId.value == tabId) captureThumbnail()
            }
        }

        override fun onHistoryChange(canGoBack: Boolean, canGoForward: Boolean) {
            updateRuntime(tabId) { it.copy(canGoBack = canGoBack || it.readerView, canGoForward = canGoForward) }
        }

        override fun onReaderChange(readerable: Boolean, active: Boolean) {
            updateRuntime(tabId) { it.copy(readerable = readerable, readerView = active,
                canGoBack = active || sessions[tabId]?.canGoBack() == true) }
        }

        override fun onReaderFailed() {
            if (_currentTabId.value == tabId) _events.tryEmit(BrowserEvent.Message("This page can't be shown in reader view"))
        }

        override fun onFirstContentfulPaint() {
            updateRuntime(tabId) { it.copy(hasShownPage = true) }
            downloadTabCandidates.remove(tabId)
        }

        override fun onLoadFailed(failed: Boolean) {
            updateRuntime(tabId) { it.copy(failed = failed) }
        }

        override fun onSecurityChange(security: SiteSecurity) {
            updateRuntime(tabId) { it.copy(security = security) }
        }

        override fun onTrackersBlocked(count: Int) {
            updateRuntime(tabId) { it.copy(trackersBlocked = count) }
        }

        override fun onCrashChange(crashed: Boolean) {
            updateRuntime(tabId) { it.copy(crashed = crashed) }
        }
    }

    private inline fun updateRuntime(tabId: String, crossinline change: (TabRuntime) -> TabRuntime) {
        runtime.update { map -> map + (tabId to change(map[tabId] ?: TabRuntime())) }
    }

    private fun playingSessionIds(): Set<String> = sessions.entries.filter { it.value.isPlayingMedia }.mapTo(HashSet()) { it.key }

    /** Suspends the least recently used hidden sessions beyond the memory budget, excluding playback. */
    private fun trimSessions() {
        val current = _currentTabId.value
        val excess = sessionsOverBudget(sessions.size, glanceSession != null, maxLiveSessions)
        if (excess <= 0) return
        suspendableSessionIds(sessions.keys.toList(), current, _privateTabs.value.mapTo(HashSet()) { it.id }, playingSessionIds())
            .filterNot { it in pendingPagePrompts }
            .take(excess).forEach { id ->
                val session = sessions.remove(id) ?: return@forEach
                session.saveState()?.let { savedStates[id] = it }
                session.destroy()
                runtime.update { map -> map[id]?.let { map + (id to it.copy(progress = null)) } ?: map }
            }
    }

    fun trimThumbnails() = thumbnails.trimMemory()

    /** Keep playback, the visible session, and a private cookie keeper through memory pressure. */
    fun onTrimMemory() {
        earlySession.keepOnly(null)
        closeGlance()
        val current = _currentTabId.value
        suspendableSessionIds(sessions.keys.toList(), current, _privateTabs.value.mapTo(HashSet()) { it.id }, playingSessionIds())
            .filterNot { it in pendingPagePrompts }.forEach { id ->
                sessions.remove(id)?.let { session ->
                    session.saveState()?.let { savedStates[id] = it }
                    session.destroy()
                }
            }
    }

    // ---------------------------------------------------------------------------------------------------------
    // Downloads
    // ---------------------------------------------------------------------------------------------------------

    /** A download of [tab], which may have closed or been locked since, must not be named or stored. */
    private fun hidesDownload(tab: Tab): Boolean = tab.isIncognito || isLocked(tab)

    private fun offerDownload(wired: Tab, session: ZenGeckoSession, response: WebResponse, fromNavigation: Boolean) {
        val tab = anyTab(wired.id) ?: wired // its group can have changed since the session was made
        val tabId = tab.id
        val body = response.body
        if (body == null) {
            _events.tryEmit(BrowserEvent.Message("Download failed"))
            return
        }
        if (isHidden(tab)) { runCatching { body.close() }; return } // arrived after its tab was locked
        val headers = response.headers
        fun header(name: String) = headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
        val name = resolveDownloadName(response.uri, header("Content-Disposition"), header("Content-Type"), Downloads.mimeLookup)
        val offer = DownloadOffer(
            Downloads.newId(), name.fileName, name.mimeType, downloadSize(headers), body, tab, hidesDownload(tab),
            session.fetchFlags, response.uri, downloadValidator(headers),
        )
        // A newer download replaces an unanswered prompt; the old response is dropped.
        _downloadOffer.getAndUpdate { offer }?.discard()
        downloadOfferTab = tab
        if (sessions[tabId] === session && shouldCloseDownloadTab(
                openedForUrl = tabId in downloadTabCandidates,
                canGoBack = session.canGoBack(),
                hasShownPage = runtime.value[tabId]?.hasShownPage == true,
                fromNavigation = fromNavigation,
            )
        ) {
            // The response belongs to the offer now; don't add an empty download tab to Recently closed.
            closeTabsInternal(setOf(tabId), rememberClosed = false, returnToPrevious = true, justOpened = tab)
        }
    }

    /** The user tapped Download: stream the response to the Downloads folder. */
    fun confirmDownload() {
        val offer = _downloadOffer.getAndUpdate { null } ?: return
        if (downloadOfferTab?.let(::isHidden) == true) { offer.discard(); return }
        offer.secret = offer.secret || downloadOfferTab?.let(::hidesDownload) == true // locked and opened again since
        Downloads.start(getApplication(), offer)
        _events.tryEmit(BrowserEvent.Message("Downloading ${offer.label()}…"))
    }

    fun cancelDownload() {
        _downloadOffer.getAndUpdate { null }?.discard()
    }

    override fun onCleared() {
        super.onCleared()
        getApplication<ZenBrowserApp>().privateSummary.value = PrivateSummary()
        cancelDownload()
        closeGlance()
        adoptedGlances.keys.toList().forEach(::discardAdoptedGlance)
        thumbnails.trimMemory() // the store outlives this screen
        earlySession.keepOnly(null)
        sessions.values.forEach { it.destroy() }
        sessions.clear()
        sitePermissions.clear()
        secretDesktop.clear()
        androidRequests.clear()
        _androidPermissionRequest.value = null
        pendingPagePrompts.clear()
        _launchedPagePrompt.value = null
        refreshPagePrompt()
        privateCookieKeeper?.destroy()
        privateCookieKeeper = null
    }
}

/**
 * The visible new-tab page counts as one even before a persistent tab exists. Saved blank tabs count normally.
 * An Essential on screen is not one of the tabs, so then the count can be 0.
 */
internal fun visibleTabCount(tabs: List<Tab>, onEssential: Boolean = false): Int =
    if (onEssential) tabs.size else tabs.size.coerceAtLeast(1)

/** The page's title, or its host when the page has none; null when there's nothing to show yet. */
internal fun tabTitleFor(title: String, url: String?): String? = when {
    title.isNotBlank() -> title
    url.isNullOrBlank() -> null
    else -> displayHost(url).ifBlank { null }
}

/** A "Blank" new tab is a page to look at, so the keyboard stays closed. Private tabs have their own page, and whoever comes from the home screen wants to type. */
internal fun newTabOpensKeyboard(choice: NewTabChoice, isPrivate: Boolean, fromLauncher: Boolean): Boolean =
    choice != NewTabChoice.BLANK || isPrivate || fromLauncher

/** Only a fresh tab's initial document download may remove the tab; explicit Save link/image never does. */
internal fun shouldCloseDownloadTab(
    openedForUrl: Boolean,
    canGoBack: Boolean,
    hasShownPage: Boolean,
    fromNavigation: Boolean,
): Boolean = openedForUrl && !canGoBack && !hasShownPage && fromNavigation

/**
 * Sidebar order after dragging [dragged] onto [target]: the tab takes the target's place within its own section
 * (pinned tabs stay above the others). Pure, so it is unit-tested. Pass every stored tab when the result is
 * numbered: the tabs of a hidden group keep their place among the others.
 */
fun reorderedTabs(list: List<Tab>, dragged: Tab, target: Tab): List<Tab> {
    if (dragged.isPinned != target.isPinned || dragged.id == target.id) return list
    val section = list.filter { it.isPinned == dragged.isPinned }.toMutableList()
    val to = section.indexOfFirst { it.id == target.id }
    section.removeAll { it.id == dragged.id }
    section.add(to.coerceIn(0, section.size), dragged)
    val pinned = if (dragged.isPinned) section else list.filter { it.isPinned }
    val others = if (dragged.isPinned) list.filter { !it.isPinned } else section
    return pinned + others
}

/** A page history string from Room; a damaged one gives null, and the tab reopens at its address. */
internal fun parseSessionState(value: String?): GeckoSession.SessionState? =
    if (value == null) null else try { GeckoSession.SessionState.fromString(value) } catch (_: Exception) { null }
