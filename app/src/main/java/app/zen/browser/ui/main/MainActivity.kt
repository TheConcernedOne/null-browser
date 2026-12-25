/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

@file:OptIn(ExperimentalMaterial3Api::class)

package app.zen.browser.ui.main

import androidx.compose.ui.input.pointer.pointerInput
import app.zen.browser.prefs.ToolbarMode
import app.zen.browser.prefs.effectiveToolbarMode
import app.zen.browser.ui.theme.ZenPrivateColorScheme
import app.zen.browser.ui.theme.ZenSnackbarHost
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import app.zen.browser.ui.theme.LocalZenChrome
import app.zen.browser.ui.theme.ZenPrivateChrome
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import android.Manifest
import android.app.Activity
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.util.Rational
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import app.zen.browser.service.DownloadResult
import app.zen.browser.service.Downloads
import app.zen.browser.service.MediaCommand
import app.zen.browser.service.MediaPlaybackService
import app.zen.browser.service.MediaPlaybackState
import app.zen.browser.service.pipAspectRatio
import app.zen.browser.gecko.blockedPermissionMessage
import app.zen.browser.service.formatFileSize
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import android.net.Uri
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import app.zen.browser.R
import app.zen.browser.onboarding.OnboardingViewModel
import app.zen.browser.ui.onboarding.WelcomeScreen
import app.zen.browser.model.Bookmark
import app.zen.browser.ui.bookmarks.BookmarksActivity
import app.zen.browser.ui.downloads.DownloadsActivity
import app.zen.browser.gecko.toolbarHiddenOffset
import app.zen.browser.gecko.PageSwipe
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.size
import androidx.compose.ui.layout.layout
import androidx.compose.material3.CircularProgressIndicator
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.areNavigationBarsVisible
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import app.zen.browser.ui.settings.SettingsActivity
import app.zen.browser.ZenBrowserApp
import app.zen.browser.gecko.UBLOCK_EXTENSION_ID
import app.zen.browser.ui.history.HistoryActivity
import app.zen.browser.ui.theme.ZenSpacing
import app.zen.browser.ui.theme.SystemBarIcons
import app.zen.browser.ui.theme.ZenTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private val onboardingViewModel: OnboardingViewModel by viewModels()
    private var pictureInPicture by mutableStateOf(false)
    private var pipTabId: String? = null
    private var pipCandidate: MediaPlaybackState? = null
    private var pipAllowed = false
    private var reportedLeaving = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pipAllowed = packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        lifecycleScope.launch {
            combine(viewModel.mediaPlayback.states, viewModel.currentTabId, viewModel.fullscreen) { states, tabId, fullscreen ->
                states[tabId]?.let { it.copy(fullscreen = it.fullscreen || fullscreen) }
            }.collect { state ->
                pipCandidate = state
                updatePipParams(state)
            }
        }
        lifecycleScope.launch {
            // Leaving the app locks everything, but the stopped window still holds its last frame, and Android may picture
            // it for Recents after that. So the flag only goes once the window draws again, without the locked tabs.
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.lockState.map { it.contentOpen }.distinctUntilChanged()
                    .collect { secure ->
                        if (secure) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
            }
        }
        setContent {
            ZenTheme {
                if (!pictureInPicture) ExtensionPromptUi((application as ZenBrowserApp).extensions)
                val markAnchor = remember { ZenMarkAnchor() }
                val mods by viewModel.mods.collectAsStateWithLifecycle()
                val clearing by viewModel.clearingOnStart.collectAsStateWithLifecycle()
                CompositionLocalProvider(LocalZenMarkAnchor provides markAnchor, LocalMods provides mods) {
                    Box(Modifier.fillMaxSize()) {
                        // Not drawn at all under the overlay: TalkBack and a keyboard reach what is only covered.
                        if (!clearing) BrowserScreen(viewModel, pictureInPicture)
                        ClearingOverlay(viewModel.clearingOnStart)
                        if (!pictureInPicture) WelcomeScreen(onboardingViewModel)
                    }
                }
            }
        }
        // A recreated activity (rotation, theme change) must not reopen the launch link.
        if (savedInstanceState == null) openFromIntent(intent)
    }

    // singleTask: links opened while Zen is running arrive here, not in onCreate.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openFromIntent(intent)
    }

    // Android may destroy this screen only after the next one started, so leaving is reported as soon as it is known.
    override fun onPause() {
        super.onPause()
        reportLeaving()
    }

    override fun onDestroy() {
        super.onDestroy()
        reportLeaving() // finished while already stopped: no onPause then
        if (reportedLeaving) (application as ZenBrowserApp).exitClear.clearIfPending()
    }

    /** Only when the user leaves: not for a rotation or a recreated activity, and not when Android reclaims it. */
    private fun reportLeaving() {
        if (!isFinishing || isChangingConfigurations || reportedLeaving) return
        reportedLeaving = true
        (application as ZenBrowserApp).exitClear.leave()
    }

    override fun onStart() {
        super.onStart()
        viewModel.setBrowserVisible(true)
    }

    override fun onStop() {
        // onPause also happens while PiP is visible; only onStop means the page has left the screen.
        if (pictureInPicture && !isChangingConfigurations) {
            pipTabId?.let { viewModel.mediaPlayback.command(it, MediaCommand.PAUSE) }
            viewModel.setPictureInPicture(false)
        }
        viewModel.setBrowserVisible(false)
        super.onStop()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT < 31 && pipEligible(pipCandidate)) {
            try {
                enterPictureInPictureMode(pipParams(pipCandidate))
            } catch (error: IllegalStateException) {
                Log.w("ZenMedia", "Picture-in-picture is unavailable", error)
            } catch (error: IllegalArgumentException) {
                Log.w("ZenMedia", "Picture-in-picture was rejected", error)
            }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pictureInPicture = isInPictureInPictureMode
        if (isInPictureInPictureMode) pipTabId = viewModel.currentTabId.value
        viewModel.setPictureInPicture(isInPictureInPictureMode)
        if (!isInPictureInPictureMode) {
            viewModel.exitFullscreen()
            pipTabId = null
        }
    }

    private fun pipEligible(state: MediaPlaybackState?): Boolean =
        pipAllowed && state?.playing == true && state.fullscreen && !isFinishing &&
            // Leaving the app closes every lock, so what is behind one cannot float over other apps.
            !viewModel.isLockedTab(state.tabId)

    private fun pipParams(state: MediaPlaybackState?): PictureInPictureParams {
        val ratio = pipAspectRatio(state?.videoWidth ?: 0, state?.videoHeight ?: 0)
        return PictureInPictureParams.Builder().setAspectRatio(Rational(ratio.width, ratio.height))
            .setActions(state?.let { listOf(MediaPlaybackService.pipAction(this, it)) } ?: emptyList())
            .apply {
                if (Build.VERSION.SDK_INT >= 31) {
                    setAutoEnterEnabled(pipEligible(state))
                    setSeamlessResizeEnabled(true)
                }
            }.build()
    }

    private fun updatePipParams(state: MediaPlaybackState?) {
        if (!pipAllowed) return
        try {
            setPictureInPictureParams(pipParams(state))
        } catch (error: IllegalStateException) {
            Log.w("ZenMedia", "Picture-in-picture parameters unavailable", error)
        } catch (error: IllegalArgumentException) {
            Log.w("ZenMedia", "Picture-in-picture parameters rejected", error)
        }
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        val response = trimResponse(level)
        if (response.dropThumbnails) viewModel.trimThumbnails()
        if (response.closeSessions) viewModel.onTrimMemory()
    }

    private fun openFromIntent(intent: Intent?) {
        if (intent?.action == MediaPlaybackService.ACTION_OPEN_TAB) {
            intent.getStringExtra(MediaPlaybackService.EXTRA_TAB_ID)?.let(viewModel::openMediaTab)
            return
        }
        if (intent?.action == ACTION_REPLAY_WELCOME) {
            lifecycleScope.launch {
                onboardingViewModel.awaitDecision()
                onboardingViewModel.replay()
            }
            return
        }
        shortcutRequest(intent?.action, intent?.flags ?: 0)?.let { request ->
            lifecycleScope.launch {
                onboardingViewModel.awaitDecision()
                when (request) {
                    ShortcutRequest.NewTab -> viewModel.createNewTab(fromLauncher = true)
                    ShortcutRequest.NewPrivateTab -> viewModel.requestPrivateTab()
                    else -> {
                        viewModel.awaitStartup()
                        viewModel.screenRequest.value = request
                    }
                }
            }
            return
        }
        if (intent?.action == Intent.ACTION_SEND || intent?.action == Intent.ACTION_PROCESS_TEXT) {
            openSharedText(intent)
            return
        }
        if (intent?.action != Intent.ACTION_VIEW) return
        val url = intent.dataString ?: return
        if (url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)) {
            lifecycleScope.launch {
                onboardingViewModel.awaitDecision()
                viewModel.createNewTab(url)
            }
        }
    }

    /** Share sheet and "Search with Zen": a link opens in a new tab, other text is searched. Never a private tab. */
    private fun openSharedText(intent: Intent) {
        // Reopening Zen from Recents replays the launch intent; it must not open the shared text again.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        // Another app controls the extras: a malformed one must not crash us.
        val target = runCatching {
            incomingIntentTarget(
                intent.action,
                intent.getCharSequenceExtra(Intent.EXTRA_TEXT),
                intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT),
            )
        }.getOrDefault(IncomingTarget.Ignore)
        if (target == IncomingTarget.Ignore) return
        lifecycleScope.launch {
            onboardingViewModel.awaitDecision()
            viewModel.openIncoming(target)
        }
    }

    companion object {
        /** Sent by Settings to show the Welcome screen again over the browser. */
        const val ACTION_REPLAY_WELCOME = "app.zen.browser.action.REPLAY_WELCOME"
    }
}

@Composable
fun BrowserScreen(viewModel: MainViewModel, pictureInPicture: Boolean = false) {
    val context = LocalContext.current
    val extensions = (context.applicationContext as ZenBrowserApp).extensions
    val browserActions by extensions.browserActions.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val openTabs by viewModel.openTabs.collectAsStateWithLifecycle()
    // Filtered here too: groups and tabs are separate flows, and between the two a tab of a group that was just locked would
    // show on its own for a frame.
    val lockState by viewModel.lockState.collectAsStateWithLifecycle()
    val tabs = remember(openTabs, lockState) { lockState.visible(openTabs.normal) }
    // The same list until a tile really changes: every page load updates the tabs, and the tiles can sit that out.
    val essentials by remember { derivedStateOf(structuralEqualityPolicy()) { openTabs.tiles } }
    val shownPrivateTabs by viewModel.privateTabs.collectAsStateWithLifecycle()
    val privateTabs = remember(shownPrivateTabs, lockState) { lockState.visible(shownPrivateTabs) }
    val lockedGroups by viewModel.lockedGroups.collectAsStateWithLifecycle()
    val privateHidden by viewModel.privateHidden.collectAsStateWithLifecycle()
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val currentTabId by viewModel.currentTabId.collectAsStateWithLifecycle()
    val session by viewModel.currentSession.collectAsStateWithLifecycle()
    val glance by viewModel.glance.collectAsStateWithLifecycle()
    val glanceSession by viewModel.glanceSessionFlow.collectAsStateWithLifecycle()
    val translationsSupported by viewModel.translations.supported.collectAsStateWithLifecycle()
    val offerTranslation by viewModel.offerTranslation.collectAsStateWithLifecycle()
    val pageTranslation by (session?.translations?.state ?: remember {
        kotlinx.coroutines.flow.MutableStateFlow(app.zen.browser.gecko.PageTranslationState())
    }).collectAsStateWithLifecycle()
    var translationOpen by remember(session, pageTranslation.page) { mutableStateOf(false) }
    val runtime by viewModel.currentRuntime.collectAsStateWithLifecycle()
    val pageFullscreen by viewModel.fullscreen.collectAsStateWithLifecycle()
    val fullscreen = pageFullscreen || pictureInPicture
    val enginePref by viewModel.searchEngine.collectAsStateWithLifecycle()
    val customTemplate by viewModel.searchCustomTemplate.collectAsStateWithLifecycle()
    val androidAutofill by viewModel.androidAutofill.collectAsStateWithLifecycle()
    val position by viewModel.toolbarPosition.collectAsStateWithLifecycle()
    val toolbarModePref by viewModel.toolbarMode.collectAsStateWithLifecycle()
    val compactHintSeen by viewModel.compactHintSeen.collectAsStateWithLifecycle()
    val touchExploration = rememberTouchExploration()
    val toolbarMode = effectiveToolbarMode(ToolbarMode.fromPref(toolbarModePref), touchExploration)
    val hideToolbar = toolbarMode == ToolbarMode.SCROLL
    val fullscreenBrowsing = toolbarMode == ToolbarMode.COMPACT
    val tabSwipe by viewModel.tabSwipe.collectAsStateWithLifecycle()
    val mods = LocalMods.current
    val tabSwipeHint by viewModel.tabSwipeHint.collectAsStateWithLifecycle()
    val tabView by viewModel.tabView.collectAsStateWithLifecycle()
    val thumbnailVersions by viewModel.thumbnailVersions.collectAsStateWithLifecycle()
    val protection by viewModel.trackingProtection.collectAsStateWithLifecycle()
    val isBookmarked by viewModel.isBookmarked.collectAsStateWithLifecycle()
    val recentlyClosed by viewModel.recentlyClosed.collectAsStateWithLifecycle()

    val currentTab = findOpenTab(openTabs.all, privateTabs, currentTabId)
    val isPrivate = currentTab?.isIncognito == true
    val modeTabs = if (isPrivate) privateTabs else tabs
    val engine = SearchEngine.fromPref(enginePref)
    val scope = rememberCoroutineScope()
    var trayOpen by rememberSaveable { mutableStateOf(false) }
    var trayStartPrivate by remember { mutableStateOf(false) }

    fun closeTray() {
        trayOpen = false
    }
    val snackbar = remember { SnackbarHostState() }
    val addressFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var addressFocused by remember { mutableStateOf(false) }
    // Keyed on the tab too: a second new tab keeps the focus the field already had.
    LaunchedEffect(addressFocused, currentTabId) { if (addressFocused) viewModel.warmUpNewTab() }
    var siteInfoOpen by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var external by remember { mutableStateOf<BrowserEvent.OpenExternal?>(null) }
    var editingEssentials by remember { mutableStateOf(false) }
    var essentialMenuId by remember { mutableStateOf<String?>(null) }
    var addEssentialOpen by remember { mutableStateOf(false) }
    // Bookmark folders: the sheet behind "Change" and the long-press menu on the new tab
    // Survives a recreated activity (font size change); a private or locked one is never saved, so it cannot come back after a lock.
    var bookmarkEditing by rememberSaveable(stateSaver = remember(viewModel) { bookmarkChangedSaver(viewModel::isLocked) }) { mutableStateOf<BrowserEvent.BookmarkChanged?>(null) }
    var bookmarkMenu by remember { mutableStateOf<Bookmark?>(null) }
    val bookmarkFolders by viewModel.bookmarkFolders.collectAsStateWithLifecycle()
    val newTabBookmarks by viewModel.newTabBookmarks.collectAsStateWithLifecycle()
    val newTabChoice by viewModel.newTabChoice.collectAsStateWithLifecycle()
    val newTabBookmarksPage by viewModel.newTabBookmarksPage.collectAsStateWithLifecycle()
    val essentialActions = remember(viewModel, focusManager) {
        EssentialActions(
            onOpen = { id -> viewModel.selectTab(id); if (trayOpen) closeTray() },
            onMenu = { essentialMenuId = it },
            onEditingChange = { editing -> if (editing) focusManager.clearFocus(); editingEssentials = editing },
            onAdd = { focusManager.clearFocus(); addEssentialOpen = true },
        )
    }
    LaunchedEffect(currentTabId, trayOpen, essentials.isEmpty()) { editingEssentials = false }
    LaunchedEffect(addressFocused) { if (addressFocused) editingEssentials = false else viewModel.privateTabPending = false }
    val downloadOffer by viewModel.downloadOffer.collectAsStateWithLifecycle()
    val pagePrompt by viewModel.pagePrompt.collectAsStateWithLifecycle()
    val launchedPagePrompt by viewModel.launchedPagePrompt.collectAsStateWithLifecycle()
    val linkContext by viewModel.linkContext.collectAsStateWithLifecycle()
    val findOpen by viewModel.findOpen.collectAsStateWithLifecycle()
    val findResult by viewModel.findResult.collectAsStateWithLifecycle()
    var toolbarHeight by remember { mutableIntStateOf(0) }
    var toolbarHidden by remember { mutableFloatStateOf(0f) }
    var essentialsHeight by remember { mutableIntStateOf(0) }
    var pullProgress by remember { mutableFloatStateOf(0f) }
    // The tab tray sets its own while it is open.
    if (!trayOpen) SystemBarIcons(isPrivate)
    val needsToolbar = addressFocused || findOpen || menuOpen || trayOpen || runtime.crashed || session == null
    val forceToolbar = needsToolbar || runtime.isLoading
    val pageUrl = session?.getUrl() ?: currentTab?.url
    val immersivePage = fullscreenBrowsing && !fullscreen && !runtime.crashed && session != null &&
        !pageUrl.isNullOrBlank() && !pageUrl.substringBefore('#').equals(NEW_TAB_URL, ignoreCase = true)
    val extensionPopup by extensions.popup.collectAsStateWithLifecycle()
    val extensionPrompt by extensions.pendingPrompt.collectAsStateWithLifecycle()
    val extensionError by extensions.installError.collectAsStateWithLifecycle()
    val pinBrowsingChrome = needsToolbar || (runtime.isLoading && !runtime.hasShownPage) ||
        siteInfoOpen || translationOpen || linkContext != null ||
        extensionPopup != null || extensionPrompt != null || extensionError != null ||
        pagePrompt != null || downloadOffer != null || external != null || essentialMenuId != null || bookmarkEditing != null
    var lastReveal by remember(currentTabId, immersivePage, pinBrowsingChrome) { mutableStateOf<Long?>(null) }
    val hideBrowsingChrome = immersivePage && !pinBrowsingChrome && lastReveal == null
    LaunchedEffect(lastReveal) {
        if (lastReveal != null) {
            if (!compactHintSeen) viewModel.markCompactHintSeen()
            delay(BROWSING_CHROME_TIMEOUT_MS)
            lastReveal = null
        }
    }
    val animatedHidden = animateFloatAsState(
        when {
            hideBrowsingChrome -> toolbarHeight.toFloat()
            fullscreenBrowsing || forceToolbar || !hideToolbar || fullscreen -> 0f
            else -> toolbarHidden
        },
        ZenTheme.motion.fast(), label = "toolbarHidden")
    val effectiveHeight = if (fullscreen) 0 else toolbarHeight
    val visibleToolbar by remember(effectiveHeight, animatedHidden) {
        derivedStateOf { (effectiveHeight - animatedHidden.value.toInt()).coerceIn(0, effectiveHeight) }
    }
    LaunchedEffect(currentTabId, runtime.isLoading, position, hideToolbar, forceToolbar, immersivePage) {
        toolbarHidden = 0f
    }
    SitePermissionRequests(viewModel)
    var activePermissionNotice by remember { mutableStateOf<PermissionNotice?>(null) }
    // A lock closed: a message or dialog may belong to a tab that is hidden now. Collected like the events, so it is gone
    // before the screen is drawn again. The view model drops its own (link menu, find bar, prompts, download offer).
    LaunchedEffect(viewModel) {
        var before = viewModel.lockState.value
        viewModel.lockState.collect { state ->
            if (state.hidesMoreThan(before)) {
                snackbar.currentSnackbarData?.dismiss()
                activePermissionNotice = null
                bookmarkEditing = null
                bookmarkMenu = null
                siteInfoOpen = false
                external = null
            }
            before = state
        }
    }
    LaunchedEffect(currentTabId, runtime.isLoading) {
        activePermissionNotice?.takeUnless(viewModel::permissionNoticeCurrent)?.let {
            snackbar.currentSnackbarData?.dismiss()
            activePermissionNotice = null
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val historyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringExtra(HistoryActivity.EXTRA_URL)?.let { url ->
                if (result.data?.getBooleanExtra(BookmarksActivity.EXTRA_NEW_TAB, false) == true) {
                    val fromHistory = result.data?.hasExtra(HistoryActivity.EXTRA_PRIVATE_TAB) == true
                    viewModel.createNewTab(url,
                        select = !fromHistory,
                        isPrivate = if (fromHistory) result.data?.getBooleanExtra(HistoryActivity.EXTRA_PRIVATE_TAB, false) == true
                            else viewModel.currentTab()?.isIncognito == true,
                        announce = fromHistory,
                        openerId = if (fromHistory) null else viewModel.currentTabId.value,
                    )
                } else viewModel.loadUrl(url)
            }
        }
    }

    val screenRequest by viewModel.screenRequest.collectAsStateWithLifecycle()
    LaunchedEffect(screenRequest) {
        when (screenRequest) {
            ShortcutRequest.Bookmarks -> historyLauncher.launch(Intent(context, BookmarksActivity::class.java))
            ShortcutRequest.Downloads -> context.startActivity(Intent(context, DownloadsActivity::class.java))
            ShortcutRequest.FocusAddress, ShortcutRequest.NewPrivateTab -> {
                trayOpen = false
                viewModel.privateTabPending = screenRequest == ShortcutRequest.NewPrivateTab
                runCatching { addressFocus.requestFocus() }
            }
            else -> return@LaunchedEffect
        }
        viewModel.screenRequest.value = null
    }

    fun message(text: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(text)
        }
    }

    fun addToHomeScreen() {
        if (isPrivate) return
        val url = viewModel.currentUrl() ?: return
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            message("Your launcher doesn't support shortcuts")
            return
        }
        val title = currentTab?.title?.ifBlank { displayHost(url) } ?: displayHost(url)
        val shortcut = ShortcutInfoCompat.Builder(context, "page-${java.util.UUID.nameUUIDFromBytes(url.toByteArray(Charsets.UTF_8))}")
            .setShortLabel(title)
            .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
            .setIntent(Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = Uri.parse(url)
            })
            .build()
        if (!ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)) {
            message("Your launcher doesn't support shortcuts")
        }
    }

    val settingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringExtra(HistoryActivity.EXTRA_URL)?.let { url ->
                viewModel.createNewTab(url, isPrivate = false)
            }
        }
        if (result.resultCode == Activity.RESULT_OK &&
            result.data?.getBooleanExtra(SettingsActivity.EXTRA_CLOSE_ALL_TABS, false) == true
        ) {
            closeTray()
            siteInfoOpen = false
            focusManager.clearFocus()
            snackbar.currentSnackbarData?.dismiss()
            viewModel.deleteAllNormalTabs { success ->
                if (success) viewModel.lockAll()
                message(if (success) "Browsing data deleted" else "Couldn't delete open tabs. Try again.")
            }
        }
    }

    fun copyLink(url: String) {
        context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Link", url))
        // Android 13+ confirms clipboard writes itself.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) message("Link copied")
    }

    fun share(url: String, title: String?) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
            title?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
        }
        context.startActivity(Intent.createChooser(send, null))
    }

    fun openSettings(section: String? = null) = settingsLauncher.launch(
        Intent(context, SettingsActivity::class.java).apply {
            section?.let { putExtra(SettingsActivity.EXTRA_SECTION, it) }
        }
    )

    fun openExternal(event: BrowserEvent.OpenExternal) {
        try {
            context.startActivity(event.link.intent)
        } catch (_: ActivityNotFoundException) {
            event.link.fallbackUrl?.let(viewModel::loadUrl) ?: message("No app on this device can open that link")
        } catch (_: SecurityException) {
            message("That app can't be opened from a link")
        }
    }

    val pdfSaving by viewModel.pdfSaving.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is BrowserEvent.OpenExternal -> if (event.ask) external = event else openExternal(event)
                is BrowserEvent.Message -> message(event.text)
                is BrowserEvent.TabOpened -> scope.launch {
                    if (viewModel.isHiddenTab(event.tabId)) return@launch
                    snackbar.currentSnackbarData?.dismiss()
                    val result = snackbar.showSnackbar(if (event.isPrivate) "Opened in private tab" else "Opened in new tab",
                        actionLabel = "Switch", duration = SnackbarDuration.Long)
                    if (result == SnackbarResult.ActionPerformed) viewModel.selectTab(event.tabId)
                }
                is BrowserEvent.PermissionBlocked -> scope.launch {
                    if (viewModel.permissionNoticeCurrent(event.notice)) {
                        snackbar.currentSnackbarData?.dismiss()
                        activePermissionNotice = event.notice
                        val result = snackbar.showSnackbar(blockedPermissionMessage(event.notice.host, event.notice.permission),
                            actionLabel = viewModel.permissionActionLabel(event.notice), duration = SnackbarDuration.Long)
                        if (result == SnackbarResult.ActionPerformed) viewModel.allowPermission(event.notice)
                        if (activePermissionNotice == event.notice) activePermissionNotice = null
                    }
                }
                is BrowserEvent.TabClosed -> scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val result = snackbar.showSnackbar(
                        "Closed “${event.title}”", actionLabel = "Undo", duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.restoreClosedTab()
                }
                is BrowserEvent.TabsClosed -> scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val message = if (event.pinnedKept == 0) "Tabs closed: ${event.count}" else {
                        val res = context.resources
                        res.getQuantityString(R.plurals.tabs_closed_count, event.count, event.count) + ", " +
                            res.getQuantityString(R.plurals.pinned_stays_count, event.pinnedKept, event.pinnedKept)
                    }
                    val result = snackbar.showSnackbar(message, actionLabel = "Undo", duration = SnackbarDuration.Long)
                    if (result == SnackbarResult.ActionPerformed) viewModel.restoreClosedTab()
                }
                is BrowserEvent.PinChanged -> scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val message = when {
                        event.pinned && event.groupTitle != null -> context.getString(R.string.tab_pinned_from_group, event.groupTitle)
                        event.pinned -> context.getString(R.string.tab_pinned)
                        event.undoable -> context.getString(R.string.tab_unpinned_named, event.title)
                        else -> context.getString(R.string.tab_unpinned)
                    }
                    val result = snackbar.showSnackbar(
                        message, actionLabel = if (event.undoable) context.getString(R.string.pin_undo) else null,
                        duration = if (event.undoable) SnackbarDuration.Long else SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoPin(event)
                }
                is BrowserEvent.PinnedStayPut -> scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val result = snackbar.showSnackbar(
                        context.getString(R.string.pinned_stay_put), actionLabel = context.getString(R.string.pin_unpin),
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.unpinTabs(event.tabIds)
                }
                is BrowserEvent.EssentialsChanged -> scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val result = snackbar.showSnackbar(
                        context.getString(if (event.added) R.string.essentials_added else R.string.essentials_removed),
                        actionLabel = context.getString(R.string.pin_undo), duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoEssential(event)
                }
                is BrowserEvent.InactiveTabsClosed -> scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val result = snackbar.showSnackbar(
                        "Closed ${event.count} inactive tabs", actionLabel = "Undo", duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.restoreClosedTab()
                }
                is BrowserEvent.BookmarkChanged -> scope.launch {
                    if (viewModel.hidesBookmark(event)) return@launch
                    snackbar.currentSnackbarData?.dismiss()
                    val result = snackbar.showSnackbar(bookmarkMessage(context, event),
                        actionLabel = context.getString(if (event.added) R.string.bookmark_change else R.string.pin_undo),
                        duration = SnackbarDuration.Long)
                    if (result == SnackbarResult.ActionPerformed) { if (event.added) { if (!viewModel.hidesBookmark(event)) bookmarkEditing = event } else viewModel.undoBookmark(event) }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        Downloads.results.collect { result ->
            snackbar.currentSnackbarData?.dismiss()
            when (result) {
                is DownloadResult.Saved -> scope.launch {
                    val action = snackbar.showSnackbar(
                        "Saved to Downloads: ${result.fileName}", actionLabel = "Show", duration = SnackbarDuration.Long,
                    )
                    if (action == SnackbarResult.ActionPerformed) {
                        context.startActivity(Intent(context, DownloadsActivity::class.java))
                    }
                }
                is DownloadResult.Failed -> message("Download failed: ${result.fileName}")
            }
        }
    }

    BrowserSystemBars(fullscreen, immersivePage, hideBrowsingChrome && glance == null) {
        lastReveal = browsingChromeReveal(PageSwipe.UP, lastReveal, SystemClock.uptimeMillis())
    }

    val trayActions = TabTrayActions(
        onSelectTab = { id ->
            if (id != currentTabId) viewModel.onTrayPick(modeTabs.size)
            viewModel.selectTab(id)
            closeTray()
        },
        onCloseTab = viewModel::closeTab,
        onCloseTabs = viewModel::closeTabs,
        onCloseAll = { privateMode -> viewModel.closeAllTabs(privateMode) },
        onNewTab = { privateMode -> viewModel.createNewTab(isPrivate = privateMode, onCreated = ::closeTray) },
        onMoveTab = viewModel::moveTab,
        onSetPinned = { id, pinned -> viewModel.setPinned(id, pinned, undoable = true) },
        onUnpinTabs = viewModel::unpinTabs,
        onTabSettings = { openSettings(SettingsActivity.SECTION_TABS) },
        onDismiss = ::closeTray,
        onCreateGroup = viewModel::createGroup,
        onAddToGroup = viewModel::addToGroup,
        onRemoveFromGroup = viewModel::removeFromGroup,
        onEditGroup = viewModel::editGroup,
        onUngroup = viewModel::ungroup,
        onDeleteGroup = viewModel::deleteGroup,
        onRestoreClosedTab = { id -> viewModel.restoreClosedTab(id); closeTray() },
    )
    val trayLocks = TrayLocks(
        state = lockState,
        groups = lockedGroups,
        onLockGroup = viewModel::lockGroup,
        onUnlockGroup = viewModel::unlockGroup,
        onRemoveLock = viewModel::removeLock,
        onDeleteGroup = viewModel::deleteLockedGroup,
        onFirstPasscode = { viewModel.setFirstPasscode(it) },
        onLockTabs = viewModel::lockPrivateTabs,
        onUnlockTabs = { viewModel.unlockPrivateTabs(it) },
        onHidePrivate = viewModel::relockPrivate,
        onNewLockedTab = { viewModel.newLockedPrivateTab(onCreated = ::closeTray) },
    )
    val shownTabId = currentTabId // the tab the field was drawn for, not a newer one it does not show yet
    val toolbarActions = ToolbarActions(
        addressLoader = { viewModel.addressLoader(shownTabId) },
        onPrivatePasscode = { input ->
            val result = viewModel.tryUnlockPrivate(input)
            if (result == PasscodeResult.OPENED) {
                if (viewModel.privateTabPending) {
                    viewModel.privateTabPending = false
                    viewModel.createNewTab(isPrivate = true)
                } else {
                    trayStartPrivate = true
                    trayOpen = true
                }
            }
            result != PasscodeResult.WRONG
        },
        onBack = { viewModel.goBack() },
        onForward = { viewModel.goForward() },
        onReload = { viewModel.reload() },
        onStop = { viewModel.stop() },
        onShowTabs = {
            // Like Firefox: picture the page as it is now, so the grid shows it.
            viewModel.captureThumbnail()
            focusManager.clearFocus()
            trayStartPrivate = viewModel.currentTab()?.isIncognito == true
            trayOpen = true
        },
        onNewTab = { viewModel.createNewTab() },
        onNewPrivateTab = { viewModel.createNewTab(isPrivate = true) },
        onHistory = { historyLauncher.launch(Intent(context, HistoryActivity::class.java)) },
        onSiteInfo = { siteInfoOpen = true },
        onShare = { viewModel.currentUrl()?.let { share(it, currentTab?.title) } },
        onCopyLink = { viewModel.currentUrl()?.let(::copyLink) },
        onToggleDesktop = viewModel::toggleDesktopMode,
        onSavePdf = viewModel::savePdf,
        // The clear runs in onDestroy, after the sessions are closed, so no page can write new data during it.
        onQuit = { (context as? Activity)?.finishAndRemoveTask() },
        onSettings = { openSettings() },
        onFind = { focusManager.clearFocus(); viewModel.openFind() },
        onToggleBookmark = viewModel::toggleBookmark,
        onTogglePin = { currentTab?.let { viewModel.setPinned(it.id, !it.isPinned) } },
        onToggleEssential = {
            currentTab?.let { if (it.isEssential) viewModel.removeEssential(it.id) else viewModel.addEssential(it.id) }
        },
        onEssentialHome = { currentTab?.let { viewModel.openEssentialHome(it.id) } },
        onBookmarks = { historyLauncher.launch(Intent(context, BookmarksActivity::class.java)) },
        onAddToHomeScreen = ::addToHomeScreen,
        onDownloads = { context.startActivity(Intent(context, DownloadsActivity::class.java)) },
        onMenuVisibilityChange = { menuOpen = it; if (it) toolbarHidden = 0f },
        onUblock = { session?.let { extensions.clickBrowserAction(UBLOCK_EXTENSION_ID, it.session) } },
        onTranslate = { translationOpen = true; session?.translations?.dismissOffer() },
        onReader = viewModel::toggleReaderView,
    )

    // A Surface, not a plain background: it sets the content colour, so text and icons that don't pick a
    // colour themselves follow the theme instead of defaulting to black.
    // The Zen ground covers the whole window, under the status bar too; the page floats on it as a card.
    Surface(color = colors.background, contentColor = colors.onSurface) {
    CompositionLocalProvider(LocalZenChrome provides if (isPrivate) ZenPrivateChrome else LocalZenChrome.current) {
    Box(Modifier.fillMaxSize().zenGround().then(if (glance != null) Modifier.clearAndSetSemantics {} else Modifier)) {
        val back = resolveBackAction(
            fullscreen = fullscreen,
            tabsPanelOpen = trayOpen,
            addressFocused = addressFocused,
            canGoBack = session != null && runtime.canGoBack,
            editingEssentials = editingEssentials,
            glanceOpen = glance != null,
        )
        val clearOnExit by viewModel.clearOnExit.collectAsStateWithLifecycle()
        // With Clear on exit on, backing out of the last screen closes Zen (the system would only hide it), so it can clear.
        BackHandler(enabled = back != BackAction.EXIT || clearOnExit) {
            when (back) {
                BackAction.GLANCE -> viewModel.glanceBack()
                BackAction.EXIT_FULLSCREEN -> viewModel.exitFullscreen()
                BackAction.LEAVE_EDIT -> editingEssentials = false
                BackAction.CLOSE_TABS_PANEL -> closeTray()
                BackAction.CLEAR_ADDRESS_FOCUS -> focusManager.clearFocus()
                BackAction.PAGE_BACK -> viewModel.goBack()
                BackAction.EXIT -> (context as? Activity)?.finishAndRemoveTask()
            }
        }

        val tablet = showsTabStrip(LocalConfiguration.current.smallestScreenWidthDp)
        // A derived flag, so the toolbar does not recompose on every frame of a hide-on-scroll.
        val toolbarAtRest by remember { derivedStateOf { animatedHidden.value == 0f } }
        // The tab manager's order, so a swipe lands where the tray would; none while private tabs are locked away.
        val swipeTabs = remember(modeTabs, groups, isPrivate, privateHidden) {
            if (isPrivate && privateHidden) emptyList() else swipeEntries(modeTabs, groups, isPrivate)
        }
        val toolbar: @Composable () -> Unit = {
            BrowserModeTheme(isPrivate) {
                if (findOpen) {
                    FindInPage(findResult, viewModel::find, viewModel::findNext, viewModel::closeFind)
                } else {
                    BrowserToolbar(
                        tab = currentTab,
                        runtime = runtime,
                        hasSession = session != null,
                        tabCount = visibleTabCount(modeTabs, onEssential = currentTab?.isEssential == true),
                        engine = engine,
                        customTemplate = customTemplate,
                        position = position,
                        showTabsButton = true,
                        focusRequester = addressFocus,
                        onFocusChange = { addressFocused = it },
                        actions = toolbarActions,
                        suggest = viewModel::suggestAddress,
                        lockState = lockState,
                        onSwitchTab = viewModel::selectTab,
                        isBookmarked = isBookmarked,
                        privateHidden = privateHidden,
                        ublockAction = browserActions[UBLOCK_EXTENSION_ID],
                        translationsSupported = translationsSupported,
                        showQuit = clearOnExit,
                        swipeTabs = swipeTabs,
                        swipeActive = { tabSwipe && !tablet && !fullscreen && toolbarAtRest },
                        swipeHint = tabSwipeHint,
                        onSwipeHintDismiss = viewModel::dismissTabSwipeHint,
                        essentials = essentials,
                        essentialActions = essentialActions,
                    )
                }
            }
        }
        val tabStrip: @Composable () -> Unit = {
            BrowserModeTheme(isPrivate) {
                TabStrip(
                    tabs = modeTabs,
                    groups = if (isPrivate) emptyList() else groups,
                    currentTabId = currentTabId,
                    onSelectTab = viewModel::selectTab,
                    onCloseTab = viewModel::closeTab,
                    onUnpinTab = { id -> viewModel.setPinned(id, false, undoable = true) },
                    onNewTab = { viewModel.createNewTab(isPrivate = isPrivate) },
                    essentials = if (isPrivate) emptyList() else essentials,
                    onEssentialMenu = essentialActions.onMenu,
                )
            }
        }
        val pageInsets = when {
            fullscreen -> Modifier
            immersivePage -> Modifier.displayCutoutPadding().imePadding()
            else -> Modifier.safeDrawingPadding()
        }
        // Behind the system bars in full-screen browsing; private icons are light, so the strip must be plum.
        val barStrip = if (isPrivate) ZenPrivateColorScheme.background else colors.background
        Column(Modifier.fillMaxSize().then(pageInsets)) {
                    if (!fullscreen && tablet && !immersivePage) tabStrip()
                    BrowserPageLayout(
                        position = position, hiddenPx = { animatedHidden.value },
                        onToolbarHeight = { toolbarHeight = it },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        toolbar = {
                            if (!fullscreen) {
                                val chromeInsets = if (immersivePage) {
                                    val edge = if (position == ToolbarPosition.TOP) WindowInsetsSides.Top else WindowInsetsSides.Bottom
                                    Modifier.background(barStrip).windowInsetsPadding(
                                        WindowInsets.systemBarsIgnoringVisibility.only(WindowInsetsSides.Horizontal + edge),
                                    )
                                } else Modifier
                                // Takes the touches between its buttons: in full-screen browsing it lies over the page.
                                Column(chromeInsets.pointerInput(Unit) {}) {
                                    if (immersivePage && tablet && position == ToolbarPosition.TOP) tabStrip()
                                    toolbar()
                                }
                            }
                        },
                        topOverlay = {
                            if (immersivePage && tablet && position == ToolbarPosition.BOTTOM) {
                                Box(
                                    Modifier.pointerInput(Unit) {}.background(barStrip).windowInsetsPadding(WindowInsets.systemBarsIgnoringVisibility.only(
                                        WindowInsetsSides.Horizontal + WindowInsetsSides.Top,
                                    )),
                                ) { tabStrip() }
                            }
                        },
                        page = {
                            PageCard(
                                framed = !fullscreen && !immersivePage,
                                progress = if (pictureInPicture) null else runtime.progress,
                                toolbarPosition = position,
                                bottomOcclusionPx = { visibleToolbar },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .fillMaxWidth()
                                    .then(
                                        if (fullscreen || immersivePage) Modifier
                                        else Modifier.padding(
                                            start = PageCardInset,
                                            end = PageCardInset,
                                            top = if (position == ToolbarPosition.BOTTOM) 4.dp else 0.dp,
                                            bottom = if (position == ToolbarPosition.TOP) PageCardInset else 0.dp,
                                        )
                                    )
                                    .background(colors.surface),
                            ) {
                                PageViewport(session, toolbarHeightPx = effectiveHeight, hiddenPx = { animatedHidden.value },
                                    pullEnabled = !runtime.isLoading && !runtime.crashed && !fullscreen && !trayOpen && mods.pullToRefresh,
                                    androidAutofill = androidAutofill,
                                    onScroll = { delta, atTop ->
                                        if (!fullscreenBrowsing) {
                                            toolbarHidden = toolbarHiddenOffset(toolbarHidden, delta, toolbarHeight.toFloat(),
                                                atTop, hideToolbar, forceToolbar)
                                        }
                                    },
                                    onPageGesture = if (immersivePage && !pinBrowsingChrome) { swipe ->
                                        lastReveal = browsingChromeReveal(swipe, lastReveal, SystemClock.uptimeMillis())
                                    } else null,
                                    onPull = { pullProgress = it }, onRefresh = { viewModel.reload() })
                                // The mode theme colours the private page's text and its (i), also when the app is light.
                                BrowserModeTheme(isPrivate) { when {
                                    session == null -> NewTabPage(
                                        recentTabs = if (isPrivate) emptyList() else tabs
                                            .filter { it.id != currentTabId && it.url != NEW_TAB_URL }
                                            .sortedByDescending { it.lastAccessed }
                                            .take(5),
                                        onOpenTab = viewModel::selectTab,
                                        essentials = if (openTabs.loaded) essentials else null,
                                        editingEssentials = editingEssentials,
                                        essentialActions = essentialActions,
                                        bottomSpace = with(LocalDensity.current) { effectiveHeight.toDp() },
                                        thumbAtBottom = position == ToolbarPosition.BOTTOM,
                                        onBottomSection = { essentialsHeight = it },
                                        isPrivate = isPrivate,
                                        bookmarks = if (isPrivate) null else newTabBookmarks,
                                        onOpenBookmark = viewModel::loadUrl,
                                        onAllBookmarks = { historyLauncher.launch(Intent(context, BookmarksActivity::class.java)) },
                                        onBookmarkMenu = { bookmarkMenu = it },
                                        choice = newTabChoice,
                                        bookmarksPage = newTabBookmarksPage,
                                        isLocked = currentTab?.let(lockState::keyOf) == PRIVATE_LOCK,
                                    )
                                    runtime.crashed -> CrashedPage(onReload = { viewModel.reload() })
                                } }
                                CompactHandle(
                                    visible = hideBrowsingChrome && glance == null,
                                    atBottom = position == ToolbarPosition.BOTTOM,
                                    firstUse = !compactHintSeen,
                                    isPrivate = isPrivate,
                                    onReveal = { lastReveal = SystemClock.uptimeMillis() },
                                )
                                if (pullProgress > 0f) {
                                    Surface(shape = androidx.compose.foundation.shape.CircleShape,
                                        modifier = Modifier.align(Alignment.TopCenter).padding(ZenSpacing.l)) {
                                        CircularProgressIndicator(progress = { pullProgress.coerceIn(0f, 1f) },
                                            modifier = Modifier.padding(ZenSpacing.s).size(32.dp))
                                    }
                                }
                                // Above the Essentials, or it hides the tile that was just added.
                                val aboveEssentials = !isPrivate && session == null && position == ToolbarPosition.BOTTOM && !addressFocused
                                if (!trayOpen && !pictureInPicture) Column(Modifier.align(Alignment.BottomCenter)
                                    .layout { message, constraints ->
                                        val placed = message.measure(constraints)
                                        layout(placed.width, placed.height) {
                                            placed.place(0, -messageLift(visibleToolbar, if (aboveEssentials) essentialsHeight else 0,
                                                constraints.maxHeight, placed.height))
                                        }
                                    }, horizontalAlignment = Alignment.CenterHorizontally) {
                                    ZenSnackbarHost(snackbar)
                                    if (pdfSaving != null) BrowserModeTheme(isPrivate) { SavePdfBar(viewModel::cancelPdf) }
                                }
                            }
                        },
                    )
        }
        // A private page may bleed under the status bar, whose icons are light: keep plum behind them, over the page.
        if (isPrivate) Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(barStrip))

        // The tab manager covers the whole screen, as in Firefox. The page stays composed underneath, so
        // returning to it is instant.
        val motion = ZenTheme.motion
        AnimatedVisibility(
            visible = trayOpen && !fullscreen,
            enter = slideInVertically(motion.emphasized()) { it / 8 } + fadeIn(motion.standard()),
            exit = slideOutVertically(motion.exit()) { it / 8 } + fadeOut(motion.exit()),
        ) {
            Box(Modifier.fillMaxSize()) {
                TabTray(
                    normalTabs = tabs,
                    privateTabs = privateTabs,
                    groups = groups,
                    currentTabId = currentTabId,
                    gridView = tabView != "list",
                    thumbnailVersions = thumbnailVersions,
                    loadThumbnail = viewModel::thumbnail,
                    actions = trayActions,
                    locks = trayLocks,
                    startPrivate = trayStartPrivate || isPrivate,
                    privateHidden = privateHidden,
                    recentlyClosed = recentlyClosed,
                    essentials = essentials,
                    editingEssentials = editingEssentials,
                    essentialActions = essentialActions,
                )
                ZenSnackbarHost(
                    snackbar,
                    Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 88.dp),
                )
            }
        }
        if (translationsSupported && offerTranslation && pageTranslation.offer && !translationOpen &&
            !trayOpen && !addressFocused && !menuOpen && !fullscreen &&
            pageTranslation.detectedLanguage?.let {
                !app.zen.browser.gecko.sameTranslationLanguage(it, java.util.Locale.getDefault().toLanguageTag())
            } == true) {
            BrowserModeTheme(isPrivate) {
                TranslationOffer(
                    onTranslate = { session?.translations?.dismissOffer(); translationOpen = true },
                    onDismiss = { session?.translations?.dismissOffer() },
                    modifier = Modifier.align(Alignment.BottomCenter).safeDrawingPadding()
                        .padding(horizontal = ZenSpacing.m).padding(bottom = 88.dp),
                )
            }
        }
    }
    }
    }

    if (pictureInPicture) return

    if (siteInfoOpen) {
        val url = viewModel.currentUrl()
        if (url != null) {
            SiteInfoSheet(
                url = url,
                runtime = runtime,
                protectionLabel = protection.label,
                onOpenSettings = { siteInfoOpen = false; openSettings() },
                onDismiss = { siteInfoOpen = false },
            )
        } else {
            LaunchedEffect(Unit) { siteInfoOpen = false }
        }
    }

    BrowserModeTheme(isPrivate) {
        if (translationOpen && translationsSupported) session?.let {
            TranslationSheet(it.translations, viewModel.translations, onDismiss = { translationOpen = false })
        }
        ExtensionPopupUi(extensions)
        PagePromptUi(pagePrompt, launchedPagePrompt, viewModel::markPagePromptLaunched, viewModel::pagePromptReturned, viewModel::pagePromptById, onPasswordSaved = {
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                val result = snackbar.showSnackbar(context.getString(R.string.password_saved), context.getString(R.string.password_view), duration = SnackbarDuration.Long)
                if (result == SnackbarResult.ActionPerformed) openSettings("PASSWORDS")
            }
        })
        linkContext?.let { item ->
            // A page opened from a locked tab stays behind a lock, so its private tab is a locked one.
            LinkContextMenu(item, isPrivate,
                privateHidden = viewModel.hidesPrivateTabFrom(currentTabId),
                onOpen = { url, private ->
                    viewModel.createNewTab(url, select = false, isPrivate = private, announce = true, openerId = currentTabId)
                },
                onGlance = viewModel::openGlance,
                onCopy = ::copyLink, onShare = { share(it, item.title) },
                onDownload = viewModel::downloadContextUrl, onDismiss = viewModel::dismissLinkContext)
        }
        glance?.let { GlanceCard(it, glanceSession, viewModel::closeGlance, viewModel::glanceToTab) }
    }

    // A private tab can open from outside, such as the media notification: normal tabs must not stay on screen.
    LaunchedEffect(isPrivate) {
        if (isPrivate) {
            essentialMenuId = null
            bookmarkMenu = null
            addEssentialOpen = false
        }
    }
    essentialMenuId?.let { id ->
        val index = essentials.indexOfFirst { it.id == id }
        if (index < 0) LaunchedEffect(Unit) { essentialMenuId = null }
        else EssentialMenu(
            tile = essentials[index],
            index = index,
            count = essentials.size,
            onHome = {
                essentialMenuId = null
                focusManager.clearFocus()
                viewModel.openEssentialHome(id)
                if (trayOpen) closeTray()
            },
            onMove = { step -> viewModel.moveEssential(id, step) },
            onRemove = { essentialMenuId = null; viewModel.removeEssential(id) },
            onDismiss = { essentialMenuId = null },
        )
    }

    bookmarkEditing?.takeUnless(viewModel::hidesBookmark)?.let { saved ->
        BrowserModeTheme(saved.isPrivate) {
            BookmarkSheet(saved.bookmark, bookmarkFolders, keep = { mayKeepBookmark(saved, viewModel::isLocked) }, onCreateFolder = viewModel::createBookmarkFolder,
                onDone = { title, folderId -> bookmarkEditing = null; viewModel.editBookmark(saved.bookmark.url, title, folderId, saved.isPrivate) },
                onRemove = { bookmarkEditing = null; viewModel.removeBookmark(saved.bookmark.url, saved.isPrivate, saved.tab) })
        }
    }
    bookmarkMenu?.let { bookmark ->
        BookmarkRowMenu(bookmark, bookmarkFolders, onCreateFolder = viewModel::createBookmarkFolder,
            onOpenNewTab = { viewModel.createNewTab(bookmark.url, select = false, announce = true) },
            onCopy = { copyLink(bookmark.url) },
            onMove = { folderId -> bookmarkMenu = null; viewModel.moveBookmark(bookmark.url, folderId) },
            onDelete = { viewModel.removeBookmark(bookmark.url, isPrivate = false) },
            onDismiss = { bookmarkMenu = null })
    }

    if (addEssentialOpen) AddEssentialSheet(
        tabs = remember(tabs) { essentialCandidates(tabs) },
        onPick = { id -> addEssentialOpen = false; viewModel.addEssential(id) },
        onDismiss = { addEssentialOpen = false },
    )

    downloadOffer?.let { offer ->
        AlertDialog(
            onDismissRequest = viewModel::cancelDownload,
            title = { Text("Download file?") },
            text = { Text(offer.size?.let { "${offer.fileName} (${formatFileSize(it)})" } ?: offer.fileName) },
            confirmButton = {
                TextButton(onClick = {
                    // Android 13+: ask for notifications the first time, for progress and "tap to open".
                    // Refused or not, the file is saved; the snackbar offers Open.
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    viewModel.confirmDownload()
                }) { Text("Download") }
            },
            dismissButton = { TextButton(onClick = viewModel::cancelDownload) { Text("Cancel") } },
        )
    }

    external?.let { event ->
        AlertDialog(
            onDismissRequest = { external = null },
            title = { Text("Open in another app?") },
            text = {
                Text(
                    if (event.host.isNotEmpty()) "${event.host} wants to open a link outside Pocket Zen."
                    else "This link opens outside Pocket Zen."
                )
            },
            confirmButton = { TextButton(onClick = { external = null; openExternal(event) }) { Text("Open") } },
            dismissButton = { TextButton(onClick = { external = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun BrowserSystemBars(
    pageFullscreen: Boolean,
    immersivePage: Boolean,
    hidden: Boolean,
    onEdgeReveal: () -> Unit,
) {
    val view = LocalView.current
    DisposableEffect(view, pageFullscreen, immersivePage, hidden) {
        view.context.findActivity()?.window?.let { window ->
            val controller = WindowCompat.getInsetsController(window, view)
            val systemBars = WindowInsetsCompat.Type.systemBars()
            when {
                pageFullscreen -> {
                    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(systemBars)
                }
                immersivePage -> {
                    // Report edge reveals in the window insets so the address bar can follow them.
                    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
                    val bars = WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars()
                    if (hidden) controller.hide(bars) else controller.show(bars)
                }
                else -> controller.show(systemBars)
            }
        }
        onDispose { }
    }
    if (hidden) {
        val navigationBarsVisible = WindowInsets.areNavigationBarsVisible
        val imeVisible = WindowInsets.isImeVisible
        var sawHiddenNavigationBar by remember(imeVisible) { mutableStateOf(false) }
        LaunchedEffect(navigationBarsVisible, imeVisible) {
            if (!imeVisible) {
                if (!navigationBarsVisible) sawHiddenNavigationBar = true
                else if (sawHiddenNavigationBar) onEdgeReveal()
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
