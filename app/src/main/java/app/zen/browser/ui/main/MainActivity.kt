@file:OptIn(ExperimentalMaterial3Api::class)

package app.zen.browser.ui.main

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.zen.browser.ui.settings.SettingsActivity
import app.zen.browser.ui.theme.ZenSize
import app.zen.browser.ui.theme.ZenTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ZenTheme { BrowserScreen(viewModel) } }
        // A recreated activity (rotation, theme change) must not reopen the launch link.
        if (savedInstanceState == null) openFromIntent(intent)
    }

    // singleTask: links opened while Zen is running arrive here, not in onCreate.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openFromIntent(intent)
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        val low = level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
        if (low) viewModel.onTrimMemory()
    }

    private fun openFromIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val url = intent.dataString ?: return
        if (url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)) {
            viewModel.createNewTab(url)
        }
    }
}

@Composable
fun BrowserScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val tabs by viewModel.tabs.collectAsStateWithLifecycle()
    val workspaces by viewModel.workspaces.collectAsStateWithLifecycle()
    val workspaceId by viewModel.currentWorkspaceId.collectAsStateWithLifecycle()
    val currentTabId by viewModel.currentTabId.collectAsStateWithLifecycle()
    val session by viewModel.currentSession.collectAsStateWithLifecycle()
    val runtime by viewModel.currentRuntime.collectAsStateWithLifecycle()
    val fullscreen by viewModel.fullscreen.collectAsStateWithLifecycle()
    val enginePref by viewModel.searchEngine.collectAsStateWithLifecycle()
    val customTemplate by viewModel.searchCustomTemplate.collectAsStateWithLifecycle()
    val position by viewModel.toolbarPosition.collectAsStateWithLifecycle()
    val verticalTabs by viewModel.verticalTabs.collectAsStateWithLifecycle()
    val protection by viewModel.trackingProtection.collectAsStateWithLifecycle()

    val currentTab = tabs.firstOrNull { it.id == currentTabId }
    val engine = SearchEngine.fromPref(enginePref)
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val snackbar = remember { SnackbarHostState() }
    val addressFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var addressFocused by remember { mutableStateOf(false) }
    var siteInfoOpen by remember { mutableStateOf(false) }
    var external by remember { mutableStateOf<BrowserEvent.OpenExternal?>(null) }

    fun message(text: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(text)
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

    fun openSettings() = context.startActivity(Intent(context, SettingsActivity::class.java))

    fun openExternal(event: BrowserEvent.OpenExternal) {
        try {
            context.startActivity(event.link.intent)
        } catch (_: ActivityNotFoundException) {
            event.link.fallbackUrl?.let(viewModel::loadUrl) ?: message("No app on this device can open that link")
        } catch (_: SecurityException) {
            message("That app can't be opened from a link")
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is BrowserEvent.OpenExternal -> external = event
                is BrowserEvent.Message -> message(event.text)
                is BrowserEvent.TabClosed -> scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val result = snackbar.showSnackbar(
                        "Closed “${event.title}”", actionLabel = "Undo", duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.restoreClosedTab()
                }
                BrowserEvent.FocusAddress -> runCatching { addressFocus.requestFocus() }
            }
        }
    }

    // Page fullscreen (video): hide the system bars too; a swipe from the edge shows them briefly.
    val view = LocalView.current
    DisposableEffect(fullscreen) {
        view.context.findActivity()?.window?.let { window ->
            val controller = WindowCompat.getInsetsController(window, view)
            if (fullscreen) {
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose { }
    }

    val tabsActions = TabsPanelActions(
        onSelectTab = { id -> viewModel.selectTab(id); scope.launch { drawerState.close() } },
        onCloseTab = viewModel::closeTab,
        onNewTab = { scope.launch { drawerState.close() }; viewModel.createNewTab() },
        onMoveTab = viewModel::moveTab,
        onPin = viewModel::setPinned,
        onDuplicate = viewModel::duplicateTab,
        onCopyLink = ::copyLink,
        onMoveToWorkspace = viewModel::moveTabToWorkspace,
        onSelectWorkspace = viewModel::selectWorkspace,
        onCreateWorkspace = viewModel::createWorkspace,
        onRenameWorkspace = viewModel::renameWorkspace,
        onDeleteWorkspace = viewModel::deleteWorkspace,
    )
    val toolbarActions = ToolbarActions(
        onNavigate = viewModel::loadUrl,
        onBack = { viewModel.goBack() },
        onForward = { viewModel.goForward() },
        onReload = { viewModel.reload() },
        onStop = { viewModel.stop() },
        onShowTabs = { scope.launch { drawerState.open() } },
        onNewTab = { viewModel.createNewTab() },
        onSiteInfo = { siteInfoOpen = true },
        onShare = { viewModel.currentUrl()?.let { share(it, currentTab?.title) } },
        onCopyLink = { viewModel.currentUrl()?.let(::copyLink) },
        onToggleDesktop = viewModel::toggleDesktopMode,
        onSettings = ::openSettings,
    )

    // A Surface, not a plain background: it sets the content colour, so text and icons that don't pick a
    // colour themselves follow the theme instead of defaulting to black.
    Surface(color = colors.surfaceContainer, contentColor = colors.onSurface) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val persistent = verticalTabs && !fullscreen && maxWidth >= ZenSize.persistentSidebarMinWidth
        LaunchedEffect(persistent) { if (persistent) drawerState.snapTo(DrawerValue.Closed) }
        val drawerWidth = minOf(ZenSize.sidebar, maxWidth * 0.85f)
        val drawerOpen = drawerState.targetValue == DrawerValue.Open

        val back = resolveBackAction(
            fullscreen = fullscreen,
            tabsPanelOpen = !persistent && drawerOpen,
            addressFocused = addressFocused,
            canGoBack = session != null && runtime.canGoBack,
        )
        BackHandler(enabled = back != BackAction.EXIT) {
            when (back) {
                BackAction.EXIT_FULLSCREEN -> viewModel.exitFullscreen()
                BackAction.CLOSE_TABS_PANEL -> scope.launch { drawerState.close() }
                BackAction.CLEAR_ADDRESS_FOCUS -> focusManager.clearFocus()
                BackAction.PAGE_BACK -> viewModel.goBack()
                BackAction.EXIT -> Unit
            }
        }

        val panel: @Composable (Modifier) -> Unit = { modifier ->
            TabsPanel(workspaces, workspaceId, tabs, currentTabId, tabsActions, modifier)
        }
        val toolbar: @Composable () -> Unit = {
            BrowserToolbar(
                tab = currentTab,
                runtime = runtime,
                hasSession = session != null,
                tabCount = tabs.size,
                engine = engine,
                customTemplate = customTemplate,
                position = position,
                showTabsButton = !persistent,
                focusRequester = addressFocus,
                onFocusChange = { addressFocused = it },
                actions = toolbarActions,
            )
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            // Edge swipes belong to the page; the drawer opens from the tab button and closes by swipe or scrim.
            gesturesEnabled = drawerOpen,
            drawerContent = {
                if (!persistent) {
                    ModalDrawerSheet(modifier = Modifier.width(drawerWidth), drawerContainerColor = colors.surfaceContainerLow) {
                        panel(Modifier)
                    }
                }
            },
        ) {
            Row(Modifier.fillMaxSize().then(if (fullscreen) Modifier else Modifier.safeDrawingPadding())) {
                if (persistent) {
                    Surface(color = colors.surfaceContainerLow, modifier = Modifier.width(ZenSize.sidebar).fillMaxHeight()) {
                        panel(Modifier)
                    }
                    VerticalDivider(color = colors.outlineVariant)
                }
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    if (!fullscreen && position == ToolbarPosition.TOP) toolbar()
                    Box(Modifier.weight(1f).fillMaxWidth().background(colors.surface)) {
                        PageViewport(session)
                        when {
                            session == null -> NewTabPage(
                                workspace = workspaces.firstOrNull { it.id == workspaceId },
                                recentTabs = tabs
                                    .filter { it.id != currentTabId && it.url != NEW_TAB_URL }
                                    .sortedByDescending { it.lastAccessed }
                                    .take(5),
                                engineLabel = engine.label,
                                onSearch = { runCatching { addressFocus.requestFocus() } },
                                onOpenTab = viewModel::selectTab,
                            )
                            runtime.crashed -> CrashedPage(onReload = { viewModel.reload() })
                        }
                        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
                    }
                    if (!fullscreen && position == ToolbarPosition.BOTTOM) toolbar()
                }
            }
        }
    }
    }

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

    external?.let { event ->
        AlertDialog(
            onDismissRequest = { external = null },
            title = { Text("Open in another app?") },
            text = {
                Text(
                    if (event.host.isNotEmpty()) "${event.host} wants to open a link outside Zen."
                    else "This link opens outside Zen."
                )
            },
            confirmButton = { TextButton(onClick = { external = null; openExternal(event) }) { Text("Open") } },
            dismissButton = { TextButton(onClick = { external = null }) { Text("Cancel") } },
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
