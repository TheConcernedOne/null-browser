@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.ui.ExperimentalComposeUiApi::class
)

package app.zen.browser.ui.main

import android.content.ClipData
import android.content.Intent
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.TextField
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.DragAndDropTransferData
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.viewinterop.AndroidView
import app.zen.browser.model.SplitLayout
import app.zen.browser.ui.settings.SettingsActivity
import android.os.Bundle
import android.view.WindowInsets
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.BottomAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import app.zen.browser.gecko.ZenGeckoSession
import app.zen.browser.model.SplitViewState
import app.zen.browser.model.Tab
import app.zen.browser.model.TabFolder
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.draganddrop.dragAndDropSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                ZenBrowserTheme {
                    BrowserScreen(viewModel = viewModel)
                }
            }
        }

        // Handle intent URL
        intent?.data?.let { uri ->
            viewModel.createNewTab(uri.toString())
        }
    }

    private fun enableEdgeToEdge() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setStatusBarColor(Color.Transparent.toArgb())
        window.setNavigationBarColor(Color.Transparent.toArgb())
    }
}

@Composable
fun ZenBrowserTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme {
        content()
    }
}

@Composable
fun BrowserScreen(viewModel: MainViewModel) {
    val currentWorkspaceId by viewModel.currentWorkspaceId.observeAsState("default")
    val currentTabId by viewModel.currentTabId.observeAsState()
    val tabs by viewModel.tabs.observeAsState(emptyList())
    val folders by viewModel.folders.observeAsState(emptyList())
    val workspaces by viewModel.workspaces.observeAsState(emptyList())
    val isCompactMode by viewModel.isCompactMode.observeAsState(false)
    val sidebarVisible by viewModel.sidebarVisible.observeAsState(true)
    val toolbarVisible by viewModel.toolbarVisible.observeAsState(true)
    val splitViewState by viewModel.splitViewState.observeAsState(SplitViewState())
    val isIncognito by viewModel.isIncognito.observeAsState(false)
    val glancePreview by viewModel.glancePreview.observeAsState()
    val tabContextMenu by viewModel.tabContextMenu.observeAsState()

    val currentTab = tabs.find { it.id == currentTabId }
    val workspaceTabs = tabs.filter { it.workspaceId == currentWorkspaceId }
    val pinnedTabs = workspaceTabs.filter { it.isPinned }
    val regularTabs = workspaceTabs.filter { !it.isPinned }
    val currentSession = currentTab?.let { viewModel.getSession(it.id) }
    val canGoBack = currentTab?.canGoBack == true
    val canGoForward = currentTab?.canGoForward == true

    // Sidebar is a collapsed 56dp rail that stays in the layout; expanding slides a panel over the page.
    var sidebarExpanded by rememberSaveable { mutableStateOf(false) }
    // Hiding the sidebar (compact mode, toggle, vertical_tabs pref) also collapses the panel, so Back isn't swallowed.
    LaunchedEffect(sidebarVisible) { if (!sidebarVisible) sidebarExpanded = false }

    val backAction = resolveBackAction(
        glanceOpen = glancePreview != null,
        tabMenuOpen = tabContextMenu != null,
        sidebarExpanded = sidebarVisible && sidebarExpanded,
        canGoBack = canGoBack
    )
    androidx.activity.compose.BackHandler(enabled = backAction != BackAction.EXIT) {
        when (backAction) {
            BackAction.DISMISS_GLANCE -> viewModel.dismissGlancePreview()
            BackAction.DISMISS_TAB_MENU -> viewModel.dismissTabContextMenu()
            BackAction.COLLAPSE_SIDEBAR -> sidebarExpanded = false
            BackAction.PAGE_BACK -> currentSession?.goBack()
            BackAction.EXIT -> Unit
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val panelWidth = minOf(280.dp, maxWidth * 0.82f)

        // Main content area: toolbar on top, then [rail | page], then the bottom bar (when there is no sidebar).
        Column(modifier = Modifier.fillMaxSize()) {
            if (toolbarVisible) {
                val progressMap by viewModel.loadProgress.observeAsState(emptyMap())
                val failedTabs by viewModel.failedTabs.observeAsState(emptySet())
                ZenToolbar(
                    viewModel = viewModel,
                    currentTab = currentTab,
                    canGoBack = canGoBack,
                    canGoForward = canGoForward,
                    isLoading = currentTab?.isLoading == true,
                    progress = progressMap[currentTab?.id] ?: 0,
                    loadFailed = currentTab?.id in failedTabs,
                    onBack = { currentSession?.goBack() },
                    onForward = { currentSession?.goForward() },
                    onReload = { currentSession?.reload() },
                    onStop = { currentSession?.stop() },
                    onUrlClick = { url ->
                        val session = viewModel.getCurrentSession()
                        if (session == null) viewModel.createNewTab(url) else session.loadUrl(url)
                    },
                    onNewTab = { viewModel.createNewTab() }
                )
            } else {
                Spacer(modifier = Modifier.statusBarsPadding())
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(if (sidebarVisible || isCompactMode) Modifier.navigationBarsPadding() else Modifier)
            ) {
                if (sidebarVisible) {
                    SidebarRail(
                        pinnedTabs = pinnedTabs,
                        regularTabs = regularTabs,
                        currentTabId = currentTabId,
                        onExpand = { sidebarExpanded = true },
                        onTabClick = { viewModel.selectTab(it) },
                        onNewTab = { viewModel.createNewTab() }
                    )
                }
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    currentSession?.let { session ->
                        GeckoViewContainer(session = session)
                    }
                }
            }

            // Bottom toolbar for mobile (alternative)
            if (!sidebarVisible && !isCompactMode) {
                BottomToolbar(
                    viewModel = viewModel,
                    currentTab = currentTab,
                    canGoBack = canGoBack,
                    canGoForward = canGoForward,
                    onBack = { currentSession?.goBack() },
                    onForward = { currentSession?.goForward() },
                    onReload = { currentSession?.reload() },
                    onNewTab = { viewModel.createNewTab() },
                    onTabSwitch = { /* Show tab switcher */ },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Expanded sidebar: scrim + sliding panel over the page.
        val scrimAlpha by animateFloatAsState(
            if (sidebarVisible && sidebarExpanded) 0.45f else 0f,
            tween(ZenMotion.ScrimMs, easing = ZenMotion.Settle),
            label = "sidebarScrim"
        )
        val panelOffset by animateDpAsState(
            if (sidebarVisible && sidebarExpanded) 0.dp else -panelWidth,
            ZenMotion.panel(),
            label = "sidebarOffset"
        )
        if (scrimAlpha > 0f || panelOffset > -panelWidth) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { sidebarExpanded = false }
            )
            var swipe by remember { mutableStateOf(0f) }
            VerticalTabsSidebar(
                viewModel = viewModel,
                pinnedTabs = pinnedTabs,
                regularTabs = regularTabs,
                folders = folders,
                currentTabId = currentTabId,
                onTabClick = { viewModel.selectTab(it); sidebarExpanded = false },
                onTabClose = { viewModel.closeTab(it) },
                onTabLongClick = { tabId -> viewModel.showGlancePreview(tabId) },
                onTabReorder = { tabId, newIndex -> viewModel.reorderTab(tabId, newIndex) },
                onCollapse = { sidebarExpanded = false },
                modifier = Modifier
                    .offset(x = panelOffset)
                    .width(panelWidth)
                    .fillMaxHeight()
                    .shadow(8.dp, RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp))
                    .clip(RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp))
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { swipe = 0f },
                            onDragEnd = { swipe = 0f }
                        ) { _, dx ->
                            swipe += dx
                            if (swipe < -48.dp.toPx()) {
                                swipe = 0f
                                sidebarExpanded = false
                            }
                        }
                    }
            )
        }

        // Split view overlay
        if (splitViewState.panes.size > 1) {
            SplitViewOverlay(
                viewModel = viewModel,
                state = splitViewState,
                onClose = { viewModel.updateSplitViewPanes(emptyList()) }
            )
        }

        // Glance preview overlay
        glancePreview?.let { preview ->
            GlancePreviewOverlay(
                preview = preview,
                onDismiss = { viewModel.dismissGlancePreview() },
                onOpenTab = { viewModel.selectTab(preview.tabId); viewModel.dismissGlancePreview() },
                onCloseTab = { viewModel.closeTab(preview.tabId); viewModel.dismissGlancePreview() },
                onOpenInNewTab = { /* Open in new tab */ viewModel.dismissGlancePreview() },
                onOpenInIncognito = { /* Open in incognito */ viewModel.dismissGlancePreview() }
            )
        }

        // Tab context menu overlay
        tabContextMenu?.let { menu ->
            TabContextMenuOverlay(
                tabId = menu.tabId,
                onDismiss = { viewModel.dismissTabContextMenu() },
                onCloseTab = { viewModel.closeTab(menu.tabId); viewModel.dismissTabContextMenu() },
                onPinTab = { viewModel.pinTab(menu.tabId, true); viewModel.dismissTabContextMenu() },
                onUnpinTab = { viewModel.pinTab(menu.tabId, false); viewModel.dismissTabContextMenu() },
                onDuplicateTab = { /* Duplicate tab */ viewModel.dismissTabContextMenu() },
                onMuteTab = { /* Mute tab */ viewModel.dismissTabContextMenu() },
                onBookmarkTab = { /* Bookmark tab */ viewModel.dismissTabContextMenu() },
                onCopyUrl = { /* Copy URL */ viewModel.dismissTabContextMenu() },
                onOpenInNewWindow = { /* Open in new window */ viewModel.dismissTabContextMenu() },
                onOpenInIncognito = { /* Open in incognito */ viewModel.dismissTabContextMenu() }
            )
        }
    }
}

@Composable
fun GeckoViewContainer(session: ZenGeckoSession, modifier: Modifier = Modifier) {
    key(session) {
        AndroidView(
            factory = { org.mozilla.geckoview.GeckoView(it) },
            modifier = modifier.fillMaxSize(),
            onReset = null,
            onRelease = { view -> session.detachView(view) },
            update = { view -> session.attachView(view) }
        )
    }
}

@Composable
fun VerticalTabsSidebar(
    viewModel: MainViewModel,
    pinnedTabs: List<Tab>,
    regularTabs: List<Tab>,
    folders: List<TabFolder>,
    currentTabId: String?,
    onTabClick: (String) -> Unit,
    onTabClose: (String) -> Unit,
    onTabLongClick: (String) -> Unit,
    onTabReorder: (String, Int) -> Unit, // tabId, newIndex
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dragState = remember { mutableStateOf<DragState?>(null) }
    val rootTabs = regularTabs.filter { it.parentId == null }

    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        SidebarHeader(onCollapse = onCollapse, tabCount = pinnedTabs.size + regularTabs.size)

        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            // Pinned tabs section
            if (pinnedTabs.isNotEmpty()) {
                Text(
                    text = "PINNED",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp, 8.dp, 16.dp, 8.dp)
                )
                DraggableTabList(
                    tabs = pinnedTabs,
                    currentTabId = currentTabId,
                    isPinnedSection = true,
                    dragState = dragState,
                    onTabClick = onTabClick,
                    onTabClose = onTabClose,
                    onTabLongClick = onTabLongClick,
                    onTabReorder = onTabReorder
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 8.dp))
            }

            // Folders
            folders.filter { it.parentId == null }.forEach { folder ->
                FolderItem(
                    folder = folder,
                    folders = folders,
                    tabs = regularTabs,
                    currentTabId = currentTabId,
                    onTabClick = onTabClick,
                    onTabClose = onTabClose,
                    onFolderToggle = viewModel::setFolderExpanded
                )
            }

            // Regular tabs (not in folders)
            if (rootTabs.isNotEmpty() && folders.isEmpty()) {
                Text(
                    text = "TABS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp, 16.dp, 16.dp, 8.dp)
                )
            }
            DraggableTabList(
                tabs = rootTabs,
                currentTabId = currentTabId,
                isPinnedSection = false,
                dragState = dragState,
                onTabClick = onTabClick,
                onTabClose = onTabClose,
                onTabLongClick = onTabLongClick,
                onTabReorder = onTabReorder
            )
        }

        // New tab button at bottom
        IconButton(
            onClick = { viewModel.createNewTab(); onCollapse() },
            modifier = Modifier.padding(16.dp).fillMaxWidth()
        ) {
            Icon(imageVector = Icons.Default.Add, contentDescription = "New Tab")
        }
    }
}

data class DragState(
    val draggedTabId: String,
    val draggedTabIndex: Int,
    val isPinnedSection: Boolean
)

@Composable
fun DraggableTabList(
    tabs: List<Tab>,
    currentTabId: String?,
    isPinnedSection: Boolean,
    dragState: androidx.compose.runtime.MutableState<DragState?>,
    onTabClick: (String) -> Unit,
    onTabClose: (String) -> Unit,
    onTabLongClick: (String) -> Unit,
    onTabReorder: (String, Int) -> Unit
) {
    // Tabs present when the list first composes (panel opening) appear at once; only later additions grow in.
    val initialTabIds = remember { tabs.map { it.id }.toSet() }
    androidx.compose.foundation.layout.Column {
        tabs.forEachIndexed { index, tab ->
            key(tab.id) {
                AnimatedTabEntry(onClosed = { onTabClose(tab.id) }, animateIn = tab.id !in initialTabIds) { requestClose ->
                    DraggableTabItem(
                        tab = tab,
                        index = index,
                        currentTabId = currentTabId,
                        isPinned = isPinnedSection,
                        dragState = dragState,
                        tabs = tabs,
                        onTabClick = onTabClick,
                        onTabClose = { requestClose() },
                        onTabLongClick = onTabLongClick,
                        onTabReorder = onTabReorder
                    )
                }
            }
        }
    }
}

/**
 * New tabs grow in and fade in; closing plays the reverse and only then removes the tab, so the
 * list never jumps. Mobile-oriented: short, ease-out, no overshoot.
 */
@Composable
fun AnimatedTabEntry(
    onClosed: () -> Unit,
    animateIn: Boolean = true,
    content: @Composable (requestClose: () -> Unit) -> Unit
) {
    // animateIn = false for tabs already present when the panel opens, so the list doesn't replay its grow-in.
    val visible = remember { MutableTransitionState(!animateIn).apply { targetState = true } }
    LaunchedEffect(visible.targetState, visible.currentState) {
        if (!visible.targetState && !visible.currentState) onClosed()
    }
    AnimatedVisibility(
        visibleState = visible,
        enter = expandVertically(ZenMotion.tab()) + fadeIn(ZenMotion.tab()),
        exit = shrinkVertically(tween(ZenMotion.TabExitMs, easing = ZenMotion.Settle)) +
            fadeOut(tween(ZenMotion.TabExitMs)) + slideOutHorizontally(tween(ZenMotion.TabExitMs, easing = ZenMotion.Settle)) { -it / 3 }
    ) {
        content { visible.targetState = false }
    }
}

@Composable
fun DraggableTabItem(
    tab: Tab,
    index: Int,
    currentTabId: String?,
    isPinned: Boolean,
    dragState: androidx.compose.runtime.MutableState<DragState?>,
    tabs: List<Tab>,
    onTabClick: (String) -> Unit,
    onTabClose: (String) -> Unit,
    onTabLongClick: (String) -> Unit,
    onTabReorder: (String, Int) -> Unit
) {
    val isSelected = tab.id == currentTabId
    val isDragging = dragState.value?.draggedTabId == tab.id
    val colors = androidx.compose.material3.MaterialTheme.colorScheme

    val targetContainer = when {
        isDragging -> colors.primaryContainer.copy(alpha = 0.5f)
        isSelected -> colors.primaryContainer
        else -> colors.surfaceContainer
    }
    val containerColor by animateColorAsState(
        targetContainer,
        tween(ZenMotion.ColorMs, easing = ZenMotion.Settle),
        label = "tabContainer"
    )
    val pressSource = remember { MutableInteractionSource() }
    val pressed by pressSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) 0.97f else 1f, tween(120, easing = ZenMotion.Settle), label = "tabPress")
    val contentColor = when {
        isSelected -> colors.onPrimaryContainer
        else -> colors.onSurface
    }

    var isHovered by remember { mutableStateOf(false) }
    val dropTarget = remember(tab.id, index, onTabReorder) {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) { isHovered = true }
            override fun onExited(event: DragAndDropEvent) { isHovered = false }
            override fun onEnded(event: DragAndDropEvent) {
                isHovered = false
                dragState.value = null
            }

            override fun onDrop(event: DragAndDropEvent): Boolean {
                val source = event.toAndroidDragEvent().localState as? DragState ?: return false
                if (source.isPinnedSection != isPinned || source.draggedTabId == tab.id) return false
                if (tabs.none { it.id == source.draggedTabId }) return false
                onTabReorder(source.draggedTabId, index)
                return true
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .combinedClickable(
                interactionSource = pressSource,
                indication = null,
                onClick = { onTabClick(tab.id) },
                onLongClick = { onTabLongClick(tab.id) }
            )
            .dragAndDropTarget(
                shouldStartDragAndDrop = { event ->
                    val source = event.toAndroidDragEvent().localState as? DragState
                    source?.isPinnedSection == isPinned && tabs.any { it.id == source?.draggedTabId }
                },
                target = dropTarget
            )
    ) {
        androidx.compose.material3.Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp, 8.dp)
                .graphicsLayer {
                    if (isDragging) {
                        alpha = 0.8f
                        scaleX = 1.02f
                        scaleY = 1.02f
                        shadowElevation = 8.dp.toPx()
                    }
                },
            color = containerColor,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
        ) {
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Default.DragIndicator,
                    contentDescription = "Drag to reorder",
                    tint = contentColor.copy(alpha = 0.5f),
                    // Compose 1.13: the transferData overload starts the drag on long press,
                    // replacing the removed DragAndDropSourceScope.startTransfer block (brief 005).
                    modifier = Modifier.size(20.dp).dragAndDropSource(transferData = { _ ->
                        val source = DragState(tab.id, index, isPinned)
                        dragState.value = source
                        DragAndDropTransferData(
                            clipData = ClipData.newPlainText("tab", tab.id),
                            localState = source
                        )
                    })
                )

                // Favicon
                tab.faviconUrl?.let { url ->
                    androidx.compose.foundation.Image(
                        painter = androidx.compose.ui.res.painterResource(id = android.R.drawable.ic_menu_info_details),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                } ?: androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(20.dp))

                // Title
                androidx.compose.material3.Text(
                    text = tab.title,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    color = contentColor,
                    modifier = Modifier.weight(1f)
                )

                // Close button (hidden for pinned)
                if (!isPinned) {
                    androidx.compose.material3.IconButton(
                        onClick = { onTabClose(tab.id) },
                        modifier = Modifier.size(24.dp)
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = androidx.compose.material.icons.Icons.Default.Close,
                            contentDescription = "Close tab",
                            tint = contentColor.copy(alpha = 0.7f)
                        )
                    }
                } else {
                    androidx.compose.material3.Icon(
                        imageVector = androidx.compose.material.icons.Icons.Default.PushPin,
                        contentDescription = "Pinned",
                        tint = contentColor.copy(alpha = 0.5f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Drop indicator line
        if (isHovered && dragState.value?.draggedTabId != tab.id) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(colors.primary),
            )
        }
    }
}

@Composable
fun FolderItem(
    folder: TabFolder,
    folders: List<TabFolder>,
    tabs: List<Tab>,
    currentTabId: String?,
    onTabClick: (String) -> Unit,
    onTabClose: (String) -> Unit,
    onFolderToggle: (folderId: String, expanded: Boolean) -> Unit
) {
    val childFolders = folders.filter { it.parentId == folder.id }
    val childTabs = tabs.filter { it.parentId == folder.id }
    // Local state animates at once; onFolderToggle persists it, and the DB value re-seeds it on the next open.
    var isExpanded by remember(folder.id, folder.isExpanded) { mutableStateOf(folder.isExpanded) }
    val chevron by animateFloatAsState(if (isExpanded) 180f else 0f, ZenMotion.tab(), label = "folderChevron")

    androidx.compose.foundation.layout.Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        // Folder header
        androidx.compose.material3.Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .combinedClickable(onClick = { isExpanded = !isExpanded; onFolderToggle(folder.id, isExpanded) }),
            color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.padding(12.dp, 8.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
            ) {
                androidx.compose.material3.Icon(
                    imageVector = androidx.compose.material.icons.Icons.Default.ExpandMore,
                    contentDescription = "Toggle folder",
                    tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.graphicsLayer { rotationZ = chevron }
                )
                folder.icon?.let { iconName ->
                    // Render custom icon
                }
                androidx.compose.material3.Text(
                    text = folder.title,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                androidx.compose.material3.Text(
                    text = "${childTabs.size + childFolders.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Folder contents
        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(ZenMotion.tab()) + fadeIn(ZenMotion.tab()),
            exit = shrinkVertically(tween(ZenMotion.TabExitMs, easing = ZenMotion.Settle)) + fadeOut(tween(ZenMotion.TabExitMs))
        ) {
          Column {
            childFolders.forEach { childFolder ->
                FolderItem(
                    folder = childFolder,
                    folders = folders,
                    tabs = tabs,
                    currentTabId = currentTabId,
                    onTabClick = onTabClick,
                    onTabClose = onTabClose,
                    onFolderToggle = onFolderToggle
                )
            }
            childTabs.forEach { tab ->
                DraggableTabItem(
                    tab = tab,
                    index = 0,
                    currentTabId = currentTabId,
                    isPinned = false,
                    dragState = androidx.compose.runtime.mutableStateOf(null),
                    tabs = listOf(tab),
                    onTabClick = onTabClick,
                    onTabClose = onTabClose,
                    onTabLongClick = { tabId -> /* Context menu */ },
                    onTabReorder = { _, _ -> }
                )
            }
          }
        }
    }
}

@Composable
fun BottomToolbar(
    viewModel: MainViewModel,
    currentTab: Tab?,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onNewTab: () -> Unit,
    onTabSwitch: () -> Unit,
    modifier: Modifier = Modifier
) {
    androidx.compose.material3.BottomAppBar(
        modifier = modifier,
        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            androidx.compose.material3.IconButton(onClick = onBack, enabled = canGoBack) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back"
                )
            }
            androidx.compose.material3.IconButton(onClick = onForward, enabled = canGoForward) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Forward"
                )
            }
            androidx.compose.material3.IconButton(onClick = onReload) {
                androidx.compose.material3.Icon(
                    imageVector = androidx.compose.material.icons.Icons.Default.Refresh,
                    contentDescription = "Reload",
                    tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
                )
            }
            androidx.compose.material3.IconButton(onClick = onTabSwitch) {
                androidx.compose.material3.Icon(
                    imageVector = androidx.compose.material.icons.Icons.Default.Tab,
                    contentDescription = "Tabs",
                    tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
                )
            }
            androidx.compose.material3.IconButton(onClick = onNewTab) {
                androidx.compose.material3.Icon(
                    imageVector = androidx.compose.material.icons.Icons.Default.Add,
                    contentDescription = "New Tab",
                    tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun SplitViewOverlay(
    viewModel: MainViewModel,
    state: SplitViewState,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(androidx.compose.material3.MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
    ) {
        // Split view implementation
        when (state.layout) {
            SplitLayout.HORIZONTAL -> {
                androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxSize()) {
                    state.panes.forEachIndexed { index, pane ->
                        pane.tabId?.let { tabId ->
                            viewModel.getSession(tabId)?.let { session ->
                                GeckoViewContainer(
                                    session = session,
                                    modifier = Modifier.fillMaxHeight().weight(pane.weight.coerceAtLeast(0.01f))
                                )
                            }
                        }
                    }
                }
            }
            SplitLayout.VERTICAL -> {
                androidx.compose.foundation.layout.Column(modifier = Modifier.fillMaxSize()) {
                    state.panes.forEachIndexed { index, pane ->
                        pane.tabId?.let { tabId ->
                            viewModel.getSession(tabId)?.let { session ->
                                GeckoViewContainer(
                                    session = session,
                                    modifier = Modifier.fillMaxWidth().weight(pane.weight.coerceAtLeast(0.01f))
                                )
                            }
                        }
                    }
                }
            }
            SplitLayout.GRID_2X2 -> {
                // Grid implementation
            }
            SplitLayout.GRID_3X1 -> {
                // Grid implementation
            }
        }

        // Close button
        androidx.compose.material3.IconButton(
            onClick = onClose,
            modifier = Modifier
                .align(androidx.compose.ui.Alignment.TopEnd)
                .padding(16.dp)
        ) {
            androidx.compose.material3.Icon(
                imageVector = androidx.compose.material.icons.Icons.Default.Close,
                contentDescription = "Exit split view"
            )
        }
    }
}

@Composable
fun GlancePreviewOverlay(
    preview: MainViewModel.GlancePreview,
    onDismiss: () -> Unit,
    onOpenTab: () -> Unit,
    onCloseTab: () -> Unit,
    onOpenInNewTab: () -> Unit,
    onOpenInIncognito: () -> Unit
) {
    val colors = androidx.compose.material3.MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .combinedClickable(onClick = onDismiss)
    ) {
        Box(
            modifier = Modifier
                .size(360.dp, 240.dp)
                .align(androidx.compose.ui.Alignment.Center)
                .background(colors.surface)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                .shadow(4.dp, RoundedCornerShape(12.dp))
        ) {
            androidx.compose.foundation.layout.Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
            ) {
                // Preview image
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                ) {
                    androidx.compose.foundation.Image(
                        bitmap = preview.bitmap.asImageBitmap(),
                        contentDescription = preview.title,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Preview info and actions
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.padding(16.dp).fillMaxWidth()
                ) {
                    androidx.compose.material3.Text(
                        text = preview.title,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface,
                        modifier = Modifier.fillMaxWidth()
                    )
                    androidx.compose.material3.Text(
                        text = preview.url,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    )

                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(12.dp))

                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                    ) {
                        androidx.compose.material3.Button(
                            onClick = onOpenTab,
                            modifier = Modifier.weight(1f)
                        ) {
                            androidx.compose.material3.Text("Open")
                        }
                        androidx.compose.material3.OutlinedButton(
                            onClick = onOpenInNewTab,
                            modifier = Modifier.weight(1f)
                        ) {
                            androidx.compose.material3.Text("New Tab")
                        }
                        androidx.compose.material3.OutlinedButton(
                            onClick = onOpenInIncognito,
                            modifier = Modifier.weight(1f)
                        ) {
                            androidx.compose.material3.Text("Incognito")
                        }
                        androidx.compose.material3.IconButton(
                            onClick = onCloseTab
                        ) {
                            androidx.compose.material3.Icon(
                                imageVector = androidx.compose.material.icons.Icons.Default.Close,
                                contentDescription = "Close tab",
                                tint = colors.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TabContextMenuOverlay(
    tabId: String,
    onDismiss: () -> Unit,
    onCloseTab: () -> Unit,
    onPinTab: () -> Unit,
    onUnpinTab: () -> Unit,
    onDuplicateTab: () -> Unit,
    onMuteTab: () -> Unit,
    onBookmarkTab: () -> Unit,
    onCopyUrl: () -> Unit,
    onOpenInNewWindow: () -> Unit,
    onOpenInIncognito: () -> Unit
) {
    val colors = androidx.compose.material3.MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .combinedClickable(onClick = onDismiss)
    ) {
        androidx.compose.material3.Surface(
            modifier = Modifier
                .width(280.dp)
                .align(androidx.compose.ui.Alignment.CenterStart)
                .padding(16.dp)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                .shadow(4.dp, RoundedCornerShape(12.dp)),
            color = colors.surfaceContainer
        ) {
            androidx.compose.foundation.layout.Column(
                modifier = Modifier.padding(8.dp).fillMaxWidth()
            ) {
                ContextMenuItem(
                    title = "Close Tab",
                    icon = androidx.compose.material.icons.Icons.Default.Close,
                    onClick = onCloseTab,
                    isDestructive = true
                )
                androidx.compose.material3.HorizontalDivider()
                ContextMenuItem(
                    title = "Pin Tab",
                    icon = androidx.compose.material.icons.Icons.Default.PushPin,
                    onClick = onPinTab
                )
                ContextMenuItem(
                    title = "Unpin Tab",
                    icon = androidx.compose.material.icons.Icons.Default.PushPin,
                    onClick = onUnpinTab
                )
                ContextMenuItem(
                    title = "Duplicate Tab",
                    icon = androidx.compose.material.icons.Icons.Default.ContentCopy,
                    onClick = onDuplicateTab
                )
                androidx.compose.material3.HorizontalDivider()
                ContextMenuItem(
                    title = "Mute Tab",
                    icon = androidx.compose.material.icons.Icons.Default.VolumeOff,
                    onClick = onMuteTab
                )
                ContextMenuItem(
                    title = "Bookmark Tab",
                    icon = androidx.compose.material.icons.Icons.Default.BookmarkAdd,
                    onClick = onBookmarkTab
                )
                ContextMenuItem(
                    title = "Copy URL",
                    icon = androidx.compose.material.icons.Icons.Default.ContentCopy,
                    onClick = onCopyUrl
                )
                androidx.compose.material3.HorizontalDivider()
                ContextMenuItem(
                    title = "Open in New Window",
                    icon = androidx.compose.material.icons.Icons.Default.OpenInNew,
                    onClick = onOpenInNewWindow
                )
                ContextMenuItem(
                    title = "Open in Incognito",
                    icon = androidx.compose.material.icons.Icons.Default.PrivacyTip,
                    onClick = onOpenInIncognito
                )
            }
        }
    }
}

@Composable
fun ContextMenuItem(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    isDestructive: Boolean = false
) {
    val colors = androidx.compose.material3.MaterialTheme.colorScheme
    val textColor = if (isDestructive) colors.error else colors.onSurface

    androidx.compose.material3.ListItem(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .combinedClickable(onClick = onClick),
        leadingContent = {
            androidx.compose.material3.Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textColor
            )
        },
        headlineContent = {
            androidx.compose.material3.Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = textColor
            )
        }
    )
}
