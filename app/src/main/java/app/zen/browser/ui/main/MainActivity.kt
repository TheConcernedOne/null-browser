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
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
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

    Box(modifier = Modifier.fillMaxSize()) {
        // Main content area
        Box(modifier = Modifier.fillMaxSize()) {
            // Web content
            currentSession?.let { session ->
                GeckoViewContainer(session = session)
            }

            // Toolbar (top)
            if (toolbarVisible) {
                BrowserToolbar(
                    viewModel = viewModel,
                    currentTab = currentTab,
                    onUrlClick = { url ->
                        val session = viewModel.getCurrentSession()
                        if (session == null) viewModel.createNewTab(url) else session.loadUrl(url)
                    },
                    onNewTab = { viewModel.createNewTab() },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Sidebar (left - vertical tabs)
            if (sidebarVisible) {
                VerticalTabsSidebar(
                    viewModel = viewModel,
                    pinnedTabs = pinnedTabs,
                    regularTabs = regularTabs,
                    folders = folders,
                    currentTabId = currentTabId,
                    onTabClick = { viewModel.selectTab(it) },
                    onTabClose = { viewModel.closeTab(it) },
                    onTabLongClick = { tabId -> viewModel.showGlancePreview(tabId) },
                    onTabReorder = { tabId, newIndex -> viewModel.reorderTab(tabId, newIndex) },
                    modifier = Modifier.width(280.dp).fillMaxHeight()
                )
            }

            // Bottom toolbar for mobile (alternative)
            if (!sidebarVisible && !isCompactMode) {
                BottomToolbar(
                    viewModel = viewModel,
                    currentTab = currentTab,
                    onBack = { currentSession?.goBack() },
                    onForward = { currentSession?.goForward() },
                    onReload = { currentSession?.reload() },
                    onNewTab = { viewModel.createNewTab() },
                    onTabSwitch = { /* Show tab switcher */ },
                    modifier = Modifier.fillMaxWidth()
                )
            }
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
fun BrowserToolbar(
    viewModel: MainViewModel,
    currentTab: Tab?,
    onUrlClick: (String) -> Unit,
    onNewTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var address by remember(currentTab?.id, currentTab?.url) {
        mutableStateOf(currentTab?.url.orEmpty().takeUnless { it == "about:blank" }.orEmpty())
    }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current

    androidx.compose.material3.TopAppBar(
        modifier = modifier.fillMaxWidth().padding(top = 16.dp),
        title = {
            TextField(
                value = address,
                onValueChange = { address = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Enter a web address") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = {
                    val input = address.trim()
                    if (input.isNotEmpty() && input.none(Char::isWhitespace)) {
                        val uri = android.net.Uri.parse(if ("://" in input) input else "https://$input")
                        if (uri.scheme?.lowercase() in setOf("https", "http") && !uri.host.isNullOrEmpty()) {
                            keyboard?.hide()
                            onUrlClick(uri.toString())
                        }
                    }
                })
            )
        },
        navigationIcon = {
            androidx.compose.material3.IconButton(onClick = { onNewTab() }) {
                androidx.compose.material3.Icon(
                    imageVector = androidx.compose.material.icons.Icons.Default.Add,
                    contentDescription = "New Tab"
                )
            }
        },
        actions = {
            androidx.compose.material3.IconButton(onClick = { context.startActivity(Intent(context, SettingsActivity::class.java)) }) {
                androidx.compose.material3.Icon(
                    imageVector = androidx.compose.material.icons.Icons.Default.Menu,
                    contentDescription = "Settings"
                )
            }
        },
        colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
            containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerLow
        )
    )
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
    modifier: Modifier = Modifier
) {
    val dragState = remember { mutableStateOf<DragState?>(null) }
    val allTabs = remember { pinnedTabs + regularTabs.filter { it.parentId == null } }

    androidx.compose.foundation.layout.Column(modifier = modifier
        .background(androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainer)
    ) {
        // Pinned tabs section
        if (pinnedTabs.isNotEmpty()) {
            androidx.compose.material3.Text(
                text = "PINNED",
                style = MaterialTheme.typography.labelSmall,
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp, 16.dp, 16.dp, 8.dp)
            )
            DraggableTabList(
                tabs = pinnedTabs,
                currentTabId = currentTabId,
                isPinnedSection = true,
                dragState = dragState,
                onTabClick = onTabClick,
                onTabClose = onTabClose,
                onTabLongClick = onTabLongClick,
                onTabReorder = { tabId, newIndex ->
                    onTabReorder(tabId, newIndex)
                }
            )
            androidx.compose.material3.HorizontalDivider(
                modifier = Modifier.padding(horizontal = 8.dp)
            )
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
                onFolderToggle = { /* Toggle folder expansion */ }
            )
        }

        // Regular tabs (not in folders)
        val rootTabs = regularTabs.filter { it.parentId == null }
        if (rootTabs.isNotEmpty() && folders.isEmpty()) {
            androidx.compose.material3.Text(
                text = "TABS",
                style = MaterialTheme.typography.labelSmall,
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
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
            onTabReorder = { tabId, newIndex ->
                onTabReorder(tabId, newIndex)
            }
        )

        androidx.compose.foundation.layout.Spacer(modifier = Modifier.weight(1f))

        // New tab button at bottom
        androidx.compose.material3.IconButton(
            onClick = { viewModel.createNewTab() },
            modifier = Modifier.padding(16.dp).fillMaxWidth()
        ) {
            androidx.compose.material3.Icon(
                imageVector = androidx.compose.material.icons.Icons.Default.Add,
                contentDescription = "New Tab"
            )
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
    androidx.compose.foundation.layout.Column {
        tabs.forEachIndexed { index, tab ->
            DraggableTabItem(
                tab = tab,
                index = index,
                currentTabId = currentTabId,
                isPinned = isPinnedSection,
                dragState = dragState,
                tabs = tabs,
                onTabClick = onTabClick,
                onTabClose = onTabClose,
                onTabLongClick = onTabLongClick,
                onTabReorder = onTabReorder
            )
        }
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

    val containerColor = when {
        isDragging -> colors.primaryContainer.copy(alpha = 0.5f)
        isSelected -> colors.primaryContainer
        else -> colors.surfaceContainer
    }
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
            .combinedClickable(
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
    onFolderToggle: () -> Unit
) {
    val childFolders = folders.filter { it.parentId == folder.id }
    val childTabs = tabs.filter { it.parentId == folder.id }
    val isExpanded = folder.isExpanded

    androidx.compose.foundation.layout.Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        // Folder header
        androidx.compose.material3.Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .combinedClickable(onClick = onFolderToggle),
            color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.padding(12.dp, 8.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
            ) {
                androidx.compose.material3.Icon(
                    imageVector = if (isExpanded)
                        androidx.compose.material.icons.Icons.Default.ExpandLess
                    else
                        androidx.compose.material.icons.Icons.Default.ExpandMore,
                    contentDescription = "Toggle folder",
                    tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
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
        if (isExpanded) {
            childFolders.forEach { childFolder ->
                FolderItem(
                    folder = childFolder,
                    folders = folders,
                    tabs = tabs,
                    currentTabId = currentTabId,
                    onTabClick = onTabClick,
                    onTabClose = onTabClose,
                    onFolderToggle = { /* Toggle */ }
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

@Composable
fun BottomToolbar(
    viewModel: MainViewModel,
    currentTab: Tab?,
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
            androidx.compose.material3.IconButton(onClick = onBack) {
                androidx.compose.material3.Icon(
                    imageVector = androidx.compose.material.icons.Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
                )
            }
            androidx.compose.material3.IconButton(onClick = onForward) {
                androidx.compose.material3.Icon(
                    imageVector = androidx.compose.material.icons.Icons.Default.ArrowForward,
                    contentDescription = "Forward",
                    tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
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