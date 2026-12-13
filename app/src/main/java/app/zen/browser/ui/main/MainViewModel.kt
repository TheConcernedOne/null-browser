package app.zen.browser.ui.main

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.asFlow
import kotlinx.coroutines.Job
import org.mozilla.geckoview.GeckoSession
import androidx.lifecycle.viewModelScope
import app.zen.browser.db.ZenDatabase
import app.zen.browser.gecko.ZenGeckoSession
import app.zen.browser.model.SplitViewState
import app.zen.browser.model.SplitLayout
import app.zen.browser.model.SplitPane
import app.zen.browser.model.Tab
import app.zen.browser.model.TabFolder
import app.zen.browser.model.Workspace
import app.zen.browser.prefs.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

@HiltViewModel
class MainViewModel @Inject constructor(
    application: Application,
    private val prefsRepository: PreferencesRepository
) : AndroidViewModel(application) {

    private val db = ZenDatabase.getInstance(application)

    // Current state
    private val _currentWorkspaceId = androidx.lifecycle.MutableLiveData<String>("default")
    val currentWorkspaceId: LiveData<String> = _currentWorkspaceId

    private val _currentTabId = androidx.lifecycle.MutableLiveData<String?>()
    val currentTabId: LiveData<String?> = _currentTabId

    private val _tabs = androidx.lifecycle.MutableLiveData<List<Tab>>(emptyList())
    val tabs: LiveData<List<Tab>> = _tabs

    private val _loadProgress = androidx.lifecycle.MutableLiveData<Map<String, Int>>(emptyMap())
    val loadProgress: LiveData<Map<String, Int>> = _loadProgress

    /** Tabs currently showing a load-error page (in memory only). */
    private val _failedTabs = androidx.lifecycle.MutableLiveData<Set<String>>(emptySet())
    val failedTabs: LiveData<Set<String>> = _failedTabs

    private val _folders = androidx.lifecycle.MutableLiveData<List<TabFolder>>(emptyList())
    val folders: LiveData<List<TabFolder>> = _folders

    private val _workspaces = androidx.lifecycle.MutableLiveData<List<Workspace>>(emptyList())
    val workspaces: LiveData<List<Workspace>> = _workspaces

    private val _splitViewState = androidx.lifecycle.MutableLiveData<SplitViewState>(SplitViewState())
    val splitViewState: LiveData<SplitViewState> = _splitViewState

    private val _isIncognito = androidx.lifecycle.MutableLiveData<Boolean>(false)
    val isIncognito: LiveData<Boolean> = _isIncognito

    private val _isCompactMode = androidx.lifecycle.MutableLiveData<Boolean>(false)
    val isCompactMode: LiveData<Boolean> = _isCompactMode

    private val _sidebarVisible = androidx.lifecycle.MutableLiveData<Boolean>(true)
    val sidebarVisible: LiveData<Boolean> = _sidebarVisible

    private val _toolbarVisible = androidx.lifecycle.MutableLiveData<Boolean>(true)
    val toolbarVisible: LiveData<Boolean> = _toolbarVisible

    val searchEngine: LiveData<String> = prefsRepository.observe("zen.general.search_engine", "duckduckgo")
    val searchCustomTemplate: LiveData<String> = prefsRepository.observe("zen.general.search_custom_template", "")

    // Tab context menu
    private val _tabContextMenu = androidx.lifecycle.MutableLiveData<TabContextMenu?>(null)
    val tabContextMenu: LiveData<TabContextMenu?> = _tabContextMenu

    data class TabContextMenu(
        val tabId: String,
        val x: Float,
        val y: Float
    )

    // Glance preview
    private val _glancePreview = androidx.lifecycle.MutableLiveData<GlancePreview?>(null)
    val glancePreview: LiveData<GlancePreview?> = _glancePreview

    data class GlancePreview(
        val tabId: String,
        val bitmap: Bitmap,
        val title: String,
        val url: String
    )

    // GeckoSession per tab
    private val sessions = mutableMapOf<String, ZenGeckoSession>()
    private var workspaceJob: Job? = null

    init {
        loadInitialData()
        observePrefs()
    }

    private fun loadInitialData() {
        loadWorkspaceTabs(_currentWorkspaceId.value ?: "default")
        viewModelScope.launch {
            db.workspaceDao().getAllWorkspaces().collect { workspaces ->
                _workspaces.value = workspaces
                if (workspaces.isNotEmpty() && workspaces.none { it.id == _currentWorkspaceId.value }) {
                    val workspaceId = workspaces.first().id
                    _currentWorkspaceId.value = workspaceId
                    loadWorkspaceTabs(workspaceId)
                }
            }
        }
    }

    private fun observePrefs() {
        viewModelScope.launch {
            prefsRepository.observe("zen.general.compact_mode", false)
                .asFlow()
                .distinctUntilChanged()
                .collect { enabled ->
                    _isCompactMode.postValue(enabled)
                    updateCompactModeUI(enabled)
                }
        }

        viewModelScope.launch {
            prefsRepository.observe("zen.general.vertical_tabs", true)
                .asFlow()
                .distinctUntilChanged()
                .collect { vertical ->
                    _sidebarVisible.postValue(vertical)
                }
        }
    }

    private fun loadWorkspaceTabs(workspaceId: String) {
        workspaceJob?.cancel()
        workspaceJob = viewModelScope.launch {
            combine(
                db.tabDao().getTabsByWorkspace(workspaceId),
                db.folderDao().getAllFolders(workspaceId)
            ) { tabs, folders -> tabs to folders }.collect { (tabs, folders) ->
                _tabs.value = tabs
                _folders.value = folders
                if (tabs.none { it.id == _currentTabId.value }) {
                    val active = tabs.firstOrNull { !it.isDiscarded } ?: tabs.firstOrNull()
                    active?.let(::getOrCreateSession)
                    _currentTabId.value = active?.id
                }
            }
        }
    }

    fun onWorkspaceSelected(workspaceId: String) {
        _currentWorkspaceId.postValue(workspaceId)
        loadWorkspaceTabs(workspaceId)
        viewModelScope.launch {
            db.workspaceDao().updateLastAccessed(workspaceId, System.currentTimeMillis())
        }
    }

    fun createNewTab(url: String = "about:blank", workspaceId: String? = null, isIncognito: Boolean = false): Tab {
        val targetWorkspace = workspaceId ?: _currentWorkspaceId.value ?: "default"
        val tab = Tab(
            workspaceId = targetWorkspace,
            url = url,
            isIncognito = isIncognito,
            sortOrder = getNextSortOrder(targetWorkspace),
        )
        viewModelScope.launch {
            db.tabDao().insertTab(tab)
            _tabs.value = _tabs.value?.plus(tab) ?: listOf(tab)
            if (_currentTabId.value == null) {
                selectTab(tab.id)
            }
        }
        return tab
    }

    fun selectTab(tabId: String) {
        val tab = _tabs.value?.find { it.id == tabId } ?: return
        getOrCreateSession(tab)
        _currentTabId.value = tabId
        viewModelScope.launch {
            db.tabDao().updateLastAccessed(tabId, System.currentTimeMillis())
        }
    }

    fun closeTab(tabId: String) {
        val tabs = _tabs.value?.toMutableList() ?: return
        val index = tabs.indexOfFirst { it.id == tabId }
        if (index == -1) return

        val closedTab = tabs.removeAt(index)
        sessions[tabId]?.destroy()
        sessions.remove(tabId)
        _loadProgress.value = _loadProgress.value.orEmpty() - tabId

        viewModelScope.launch {
            db.tabDao().deleteTab(tabId)
        }

        _tabs.postValue(tabs)

        // Select next tab based on preference
        if (_currentTabId.value == tabId) {
            val behavior = getCloseTabBehavior()
            when (behavior) {
                "select_previous" -> {
                    val newIndex = if (index > 0) index - 1 else 0
                    tabs.getOrNull(newIndex)?.let { selectTab(it.id) }
                }
                "select_next" -> {
                    tabs.getOrNull(index)?.let { selectTab(it.id) }
                }
                "close_window" -> {
                    if (tabs.isEmpty()) {
                        _currentTabId.postValue(null)
                    }
                }
            }
        }
    }

    fun updateTabUrl(tabId: String, url: String) {
        _tabs.value?.find { it.id == tabId }?.let { tab ->
            val updated = tab.copy(url = url, lastAccessed = System.currentTimeMillis())
            _tabs.value = _tabs.value?.map { if (it.id == tabId) updated else it }
            viewModelScope.launch {
                db.tabDao().setTabUrl(tabId, url, updated.lastAccessed)
            }
        }
    }

    fun updateTabTitle(tabId: String, title: String) {
        _tabs.value?.find { it.id == tabId }?.let { tab ->
            val updated = tab.copy(title = title)
            _tabs.value = _tabs.value?.map { if (it.id == tabId) updated else it }
            viewModelScope.launch {
                db.tabDao().setTabTitle(tabId, title)
            }
        }
    }

    fun updateTabFavicon(tabId: String, faviconUrl: String) {
        _tabs.value?.find { it.id == tabId }?.let { tab ->
            val updated = tab.copy(faviconUrl = faviconUrl)
            _tabs.value = _tabs.value?.map { if (it.id == tabId) updated else it }
            viewModelScope.launch {
                db.tabDao().setTabFavicon(tabId, faviconUrl)
            }
        }
    }

    fun getOrCreateSession(tab: Tab): ZenGeckoSession {
        return sessions.getOrPut(tab.id) {
            ZenGeckoSession(
                context = getApplication(),
                tabId = tab.id,
                isIncognito = tab.isIncognito,
                userAgent = tab.userAgent,
            ).apply {
                navigationListener = object : ZenGeckoSession.NavigationListener {
                    override fun onLocationChange(url: String) {
                        updateTabUrl(tab.id, url)
                    }

                    override fun onTitleChange(title: String) {
                        updateTabTitle(tab.id, title)
                    }

                    override fun onLoadRequest(request: GeckoSession.NavigationDelegate.LoadRequest): Boolean {
                        return false
                    }

                    override fun onPageStart(url: String) {
                        _loadProgress.value = _loadProgress.value.orEmpty() + (tab.id to 0)
                        updateTabLoading(tab.id, true)
                    }

                    override fun onPageStop(success: Boolean) {
                        updateTabLoading(tab.id, false)
                        _loadProgress.value = _loadProgress.value.orEmpty() - tab.id
                    }

                    override fun onHistoryChange(canGoBack: Boolean, canGoForward: Boolean) {
                        updateNavigationState(tab.id, canGoBack, canGoForward)
                    }

                    override fun onLoadFailed(failed: Boolean) {
                        val current = _failedTabs.value.orEmpty()
                        if ((tab.id in current) != failed) {
                            _failedTabs.value = if (failed) current + tab.id else current - tab.id
                        }
                    }
                }

                contentListener = object : ZenGeckoSession.ContentListener {
                    override fun onFullscreenChange(fullscreen: Boolean) {
                        // Handle fullscreen
                    }

                    override fun onPermissionRequest(request: GeckoSession.PermissionDelegate.ContentPermission) {
                        // Handle permissions
                    }
                }

                progressListener = object : ZenGeckoSession.ProgressListener {
                    override fun onProgress(progress: Float) {
                        val current = _loadProgress.value.orEmpty()
                        // Ignore late callbacks after a load ended or the tab closed.
                        if (tab.id !in current) return
                        _loadProgress.value = current + (tab.id to progress.toInt().coerceIn(0, 100))
                    }
                }

                if (tab.url != "about:blank") {
                    loadUrl(tab.url)
                }
            }
        }
    }

    fun getSession(tabId: String): ZenGeckoSession? = sessions[tabId]

    fun getCurrentSession(): ZenGeckoSession? {
        _currentTabId.value?.let { return sessions[it] }
        return null
    }

    fun updateTabLoading(tabId: String, loading: Boolean) {
        _tabs.value?.find { it.id == tabId }?.let { tab ->
            val updated = tab.copy(isLoading = loading)
            _tabs.value = _tabs.value?.map { if (it.id == tabId) updated else it }
            viewModelScope.launch {
                db.tabDao().setTabLoading(tabId, loading)
            }
        }
    }

    fun updateNavigationState(tabId: String, canGoBack: Boolean, canGoForward: Boolean) {
        _tabs.value?.find { it.id == tabId }?.let { tab ->
            val updated = tab.copy(canGoBack = canGoBack, canGoForward = canGoForward)
            _tabs.value = _tabs.value?.map { if (it.id == tabId) updated else it }
            viewModelScope.launch {
                db.tabDao().updateNavigationState(tabId, canGoBack, canGoForward)
            }
        }
    }

    fun updateScrollPosition(tabId: String, x: Int, y: Int) {
        _tabs.value?.find { it.id == tabId }?.let { tab ->
            val updated = tab.copy(scrollX = x, scrollY = y)
            _tabs.value = _tabs.value?.map { if (it.id == tabId) updated else it }
            viewModelScope.launch {
                db.tabDao().updateScrollPosition(tabId, x, y)
            }
        }
    }

    fun pinTab(tabId: String, pinned: Boolean) {
        _tabs.value?.find { it.id == tabId }?.let { tab ->
            val updated = tab.copy(isPinned = pinned)
            _tabs.value = _tabs.value?.map { if (it.id == tabId) updated else it }
            viewModelScope.launch {
                db.tabDao().updateTab(tab.copy(isPinned = pinned))
            }
        }
    }

    fun moveTabToWorkspace(tabId: String, workspaceId: String) {
        _tabs.value?.find { it.id == tabId }?.let { tab ->
            val updated = tab.copy(workspaceId = workspaceId)
            _tabs.value = _tabs.value?.map { if (it.id == tabId) updated else it }
            viewModelScope.launch {
                db.tabDao().moveTabToWorkspace(tabId, workspaceId)
            }
        }
    }

    fun createWorkspace(name: String, icon: String? = null, color: String? = null): Workspace {
        val workspace = Workspace(
            id = java.util.UUID.randomUUID().toString(),
            name = name,
            icon = icon,
            color = color,
            sortOrder = (_workspaces.value?.size ?: 0),
        )
        viewModelScope.launch {
            db.workspaceDao().insertWorkspace(workspace)
            _workspaces.value = _workspaces.value?.plus(workspace) ?: listOf(workspace)
        }
        return workspace
    }

    fun deleteWorkspace(workspaceId: String) {
        if (workspaceId == "default") return // Can't delete default
        viewModelScope.launch {
            db.workspaceDao().deleteWorkspace(workspaceId)
            db.tabDao().deleteTabsByWorkspace(workspaceId)
            _workspaces.value = _workspaces.value?.filter { it.id != workspaceId }
            if (_currentWorkspaceId.value == workspaceId) {
                _workspaces.value?.firstOrNull()?.let { onWorkspaceSelected(it.id) }
            }
        }
    }

    fun reorderTabs(tabIds: List<String>) {
        viewModelScope.launch {
            tabIds.forEachIndexed { index, id ->
                db.tabDao().updateTabOrder(id, index)
            }
            // Update local list
            val tabs = _tabs.value?.toMutableList() ?: return@launch
            val reordered = tabIds.mapNotNull { id -> tabs.find { it.id == id } }
            _tabs.postValue(reordered)
        }
    }

    fun setSplitViewLayout(layout: SplitLayout) {
        val current = _splitViewState.value ?: SplitViewState()
        val updated = current.copy(layout = layout)
        _splitViewState.postValue(updated)
        saveSplitViewState(updated)
    }

    fun updateSplitViewPanes(panes: List<SplitPane>) {
        val current = _splitViewState.value ?: SplitViewState()
        val updated = current.copy(panes = panes)
        _splitViewState.postValue(updated)
        saveSplitViewState(updated)
    }

    fun setActiveSplitPane(index: Int) {
        val current = _splitViewState.value ?: SplitViewState()
        val updated = current.copy(activePaneIndex = index)
        _splitViewState.postValue(updated)
    }

    private fun saveSplitViewState(state: SplitViewState) {
        viewModelScope.launch {
            val json = Json.encodeToString(SplitViewState.serializer(), state)
            _currentWorkspaceId.value?.let { workspaceId ->
                db.workspaceDao().updateWorkspaceSettings(workspaceId, json)
            }
        }
    }

    fun toggleCompactMode() {
        val newValue = !(_isCompactMode.value ?: false)
        _isCompactMode.postValue(newValue)
        updateCompactModeUI(newValue)
        viewModelScope.launch {
            prefsRepository.update("zen.general.compact_mode", newValue)
        }
    }

    fun toggleSidebar() {
        val newValue = !(_sidebarVisible.value ?: true)
        _sidebarVisible.postValue(newValue)
        viewModelScope.launch {
            prefsRepository.update("zen.general.vertical_tabs", newValue)
        }
    }

    fun setFolderExpanded(folderId: String, expanded: Boolean) {
        viewModelScope.launch { db.folderDao().setFolderExpanded(folderId, expanded) }
    }

    fun setIncognito(enabled: Boolean) {
        _isIncognito.postValue(enabled)
    }

    private fun updateCompactModeUI(enabled: Boolean) {
        if (enabled) {
            // Auto-hide toolbar and sidebar based on prefs
            viewModelScope.launch {
                val autoHideToolbar = prefsRepository.observe("zen.compact.auto_hide_toolbar", true).value ?: true
                val autoHideSidebar = prefsRepository.observe("zen.compact.auto_hide_sidebar", false).value ?: false
                _toolbarVisible.postValue(!autoHideToolbar)
                _sidebarVisible.postValue(!autoHideSidebar)
            }
        } else {
            _toolbarVisible.postValue(true)
            // Restore the user's vertical-tabs choice rather than forcing the sidebar on.
            viewModelScope.launch {
                _sidebarVisible.postValue(prefsRepository.observe("zen.general.vertical_tabs", true).asFlow().first())
            }
        }
    }

    private fun getNextSortOrder(workspaceId: String): Int {
        return (_tabs.value?.filter { it.workspaceId == workspaceId }?.maxByOrNull { it.sortOrder }?.sortOrder ?: -1) + 1
    }

    private fun getCloseTabBehavior(): String {
        return try {
            prefsRepository.observe("zen.tabs.close_behavior", "select_previous").value ?: "select_previous"
        } catch (e: Exception) {
            "select_previous"
        }
    }

    fun showTabContextMenu(tabId: String) {
        _tabContextMenu.postValue(TabContextMenu(tabId, 0f, 0f))
    }

    fun dismissTabContextMenu() {
        _tabContextMenu.postValue(null)
    }

    fun showGlancePreview(tabId: String) {
        val session = sessions[tabId]
        val tab = _tabs.value?.find { it.id == tabId }
        session?.captureBitmap { bitmap ->
            bitmap?.let { bmp ->
                tab?.let { t ->
                    _glancePreview.postValue(GlancePreview(tabId, bmp, t.title, t.url))
                }
            }
        }
    }

    fun dismissGlancePreview() {
        _glancePreview.postValue(null)
    }

    fun reorderTab(tabId: String, newIndex: Int) {
        val tabs = _tabs.value?.toMutableList() ?: return
        val currentIndex = tabs.indexOfFirst { it.id == tabId }
        if (currentIndex == -1 || currentIndex == newIndex) return

        val tab = tabs.removeAt(currentIndex)
        tabs.add(newIndex, tab)

        // Update sortOrder for all affected tabs
        viewModelScope.launch {
            tabs.forEachIndexed { index, t ->
                if (t.workspaceId == _currentWorkspaceId.value) {
                    db.tabDao().updateTabOrder(t.id, index)
                }
            }
            _tabs.postValue(tabs)
        }
    }

    override fun onCleared() {
        super.onCleared()
        sessions.values.forEach { it.destroy() }
        sessions.clear()
    }
}
