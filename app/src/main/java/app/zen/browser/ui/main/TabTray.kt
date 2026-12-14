@file:OptIn(ExperimentalMaterial3Api::class)

package app.zen.browser.ui.main

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.zen.browser.model.Tab
import app.zen.browser.ui.theme.ZenRadius
import app.zen.browser.ui.theme.ZenSize
import app.zen.browser.ui.theme.ZenSpacing
import app.zen.browser.ui.theme.ZenTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Everything the tab manager can ask the browser to do. */
class TabTrayActions(
    val onSelectTab: (String) -> Unit,
    val onCloseTab: (String) -> Unit,
    val onCloseTabs: (Set<String>) -> Unit,
    val onCloseAll: () -> Unit,
    val onNewTab: () -> Unit,
    val onMoveTab: (tabId: String, targetId: String) -> Unit,
    val onTabSettings: () -> Unit,
    val onDismiss: () -> Unit,
)

/**
 * The tab manager, modelled on Firefox for Android's: a full-screen page opened from the tab counter and closed
 * with Back. Tabs show as a grid of page pictures (or a list, in Settings). Tap to switch, swipe to close,
 * long-press to select several, long-press and drag to reorder. A floating bar holds the menu and New tab.
 */
@Composable
fun TabTray(
    tabs: List<Tab>,
    currentTabId: String?,
    gridView: Boolean,
    thumbnailVersions: Map<String, Long>,
    loadThumbnail: suspend (String) -> ImageBitmap?,
    actions: TabTrayActions,
    modifier: Modifier = Modifier,
    headerActions: @Composable RowScope.() -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    var selecting by remember { mutableStateOf(false) }
    var selection by remember { mutableStateOf(emptySet<String>()) }
    var confirmCloseAll by remember { mutableStateOf(false) }
    val drag = remember { TrayDrag() }
    val scope = rememberCoroutineScope()

    fun exitSelection() {
        selecting = false
        selection = emptySet()
    }

    LaunchedEffect(tabs) {
        val open = tabs.mapTo(HashSet()) { it.id }
        selection = selection.filterTo(HashSet()) { it in open }
        if (tabs.isEmpty()) exitSelection()
        if (drag.committed) drag.reset()
    }
    BackHandler(enabled = selecting) { exitSelection() }

    val callbacks = ItemCallbacks(
        onTap = { tab ->
            if (selecting) {
                selection = if (tab.id in selection) selection - tab.id else selection + tab.id
            } else {
                actions.onSelectTab(tab.id)
            }
        },
        onSelectStart = { tab ->
            selecting = true
            selection = selection + tab.id
        },
        onClose = { tab -> actions.onCloseTab(tab.id) },
        onMove = actions.onMoveTab,
        onDropped = { moved ->
            if (moved) {
                drag.committed = true
                // If the move is refused (nothing changes), don't leave the tab floating.
                scope.launch {
                    delay(DROP_TIMEOUT_MS)
                    if (drag.committed) drag.reset()
                }
            } else {
                drag.reset()
            }
        },
    )

    Surface(modifier.fillMaxSize(), color = colors.surface, contentColor = colors.onSurface) {
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            Column(Modifier.fillMaxSize()) {
                if (selecting) {
                    SelectionBar(
                        count = selection.size,
                        onDone = ::exitSelection,
                        onSelectAll = { selection = tabs.mapTo(HashSet()) { it.id } },
                        onClose = {
                            actions.onCloseTabs(selection)
                            exitSelection()
                        },
                    )
                } else {
                    TrayTopBar(count = tabs.size, onBack = actions.onDismiss, headerActions = headerActions)
                }
                when {
                    tabs.isEmpty() -> EmptyTray(Modifier.weight(1f))
                    gridView -> TabGrid(
                        tabs, currentTabId, selecting, selection, drag, thumbnailVersions, loadThumbnail, callbacks,
                        Modifier.weight(1f),
                    )
                    else -> TabList(tabs, currentTabId, selecting, selection, drag, callbacks, Modifier.weight(1f))
                }
            }
            if (!selecting) {
                TrayBottomBar(
                    hasTabs = tabs.isNotEmpty(),
                    onSelectTabs = { selecting = true },
                    onTabSettings = actions.onTabSettings,
                    onCloseAll = { confirmCloseAll = true },
                    onNewTab = actions.onNewTab,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }

    if (confirmCloseAll) {
        AlertDialog(
            onDismissRequest = { confirmCloseAll = false },
            title = { Text("Close all tabs?") },
            text = { Text("All ${tabs.size} tabs here will close. You can undo this right after.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmCloseAll = false
                    actions.onCloseAll()
                }) { Text("Close all", color = colors.error) }
            },
            dismissButton = { TextButton(onClick = { confirmCloseAll = false }) { Text("Cancel") } },
        )
    }
}

// -------------------------------------------------------------------------------------------------------------
// Bars
// -------------------------------------------------------------------------------------------------------------

@Composable
private fun TrayTopBar(count: Int, onBack: () -> Unit, headerActions: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(64.dp).padding(horizontal = ZenSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to page")
        }
        Text(
            if (count == 1) "1 tab" else "$count tabs",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f).padding(start = ZenSpacing.xs),
        )
        headerActions()
        Spacer(Modifier.width(ZenSpacing.s))
    }
}

@Composable
private fun SelectionBar(count: Int, onDone: () -> Unit, onSelectAll: () -> Unit, onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(64.dp).padding(horizontal = ZenSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onDone) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Done selecting")
        }
        Text(
            if (count == 0) "Select tabs" else "$count selected",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f).padding(start = ZenSpacing.xs),
        )
        IconButton(onClick = onSelectAll) {
            Icon(Icons.Outlined.SelectAll, contentDescription = "Select all")
        }
        IconButton(onClick = onClose, enabled = count > 0) {
            Icon(Icons.Default.Close, contentDescription = "Close selected tabs")
        }
    }
}

@Composable
private fun TrayBottomBar(
    hasTabs: Boolean,
    onSelectTabs: () -> Unit,
    onTabSettings: () -> Unit,
    onCloseAll: () -> Unit,
    onNewTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = modifier.fillMaxWidth().padding(ZenSpacing.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(ZenRadius.pill),
            color = colors.surfaceContainerHigh,
            shadowElevation = 3.dp,
        ) {
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Tab manager menu")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Select tabs") },
                        leadingIcon = { Icon(Icons.Outlined.CheckBox, contentDescription = null) },
                        enabled = hasTabs,
                        onClick = { menuOpen = false; onSelectTabs() },
                    )
                    DropdownMenuItem(
                        text = { Text("Tab settings") },
                        leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                        onClick = { menuOpen = false; onTabSettings() },
                    )
                    DropdownMenuItem(
                        text = { Text("Close all tabs", color = if (hasTabs) colors.error else colors.onSurfaceVariant) },
                        leadingIcon = {
                            Icon(Icons.Outlined.DeleteSweep, contentDescription = null, tint = if (hasTabs) colors.error else colors.onSurfaceVariant)
                        },
                        enabled = hasTabs,
                        onClick = { menuOpen = false; onCloseAll() },
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        FloatingActionButton(onClick = onNewTab) {
            Icon(Icons.Default.Add, contentDescription = "New tab")
        }
    }
}

@Composable
private fun EmptyTray(modifier: Modifier = Modifier) {
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = ZenSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = if (landscape) Arrangement.Center else Arrangement.Top,
    ) {
        if (!landscape) Spacer(Modifier.height(EMPTY_TOP_SPACE))
        Icon(
            Icons.Outlined.Tab,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(ZenSpacing.l))
        Text(
            "Create a new tab to start searching",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

// -------------------------------------------------------------------------------------------------------------
// Grid and list
// -------------------------------------------------------------------------------------------------------------

private class ItemCallbacks(
    val onTap: (Tab) -> Unit,
    val onSelectStart: (Tab) -> Unit,
    val onClose: (Tab) -> Unit,
    val onMove: (tabId: String, targetId: String) -> Unit,
    val onDropped: (moved: Boolean) -> Unit,
)

/** The tab being dragged. It is drawn at [start] + [offset] until the new order arrives. */
private class TrayDrag {
    var id by mutableStateOf<String?>(null)
    var start by mutableStateOf(Offset.Zero)
    var offset by mutableStateOf(Offset.Zero)
    var committed = false

    fun reset() {
        id = null
        offset = Offset.Zero
        committed = false
    }
}

private class ItemBounds(val key: Any, val rect: Rect)

/** Grid columns, as Firefox lays them out: by orientation and width. */
internal fun trayColumns(widthDp: Int, landscape: Boolean): Int = if (landscape) {
    when {
        widthDp >= 1280 -> 5
        widthDp >= 917 -> 4
        else -> 3
    }
} else {
    when {
        widthDp >= 800 -> 4
        widthDp >= 480 -> 3
        else -> 2
    }
}

@Composable
private fun TabGrid(
    tabs: List<Tab>,
    currentTabId: String?,
    selecting: Boolean,
    selection: Set<String>,
    drag: TrayDrag,
    thumbnailVersions: Map<String, Long>,
    loadThumbnail: suspend (String) -> ImageBitmap?,
    callbacks: ItemCallbacks,
    modifier: Modifier,
) {
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val state = rememberLazyGridState()
    val motion = ZenTheme.motion
    LaunchedEffect(Unit) {
        tabs.indexOfFirst { it.id == currentTabId }.takeIf { it >= 0 }?.let { state.scrollToItem(it) }
    }
    val bounds = {
        state.layoutInfo.visibleItemsInfo.map {
            ItemBounds(
                it.key,
                Rect(Offset(it.offset.x.toFloat(), it.offset.y.toFloat()), Size(it.size.width.toFloat(), it.size.height.toFloat())),
            )
        }
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(trayColumns(maxWidth.value.toInt(), landscape)),
            state = state,
            contentPadding = PaddingValues(start = ZenSpacing.l, end = ZenSpacing.l, top = ZenSpacing.xs, bottom = BOTTOM_BAR_SPACE),
            horizontalArrangement = Arrangement.spacedBy(ZenSpacing.m),
            verticalArrangement = Arrangement.spacedBy(ZenSpacing.m),
            modifier = Modifier.fillMaxSize(),
        ) {
            itemsIndexed(tabs, key = { _, t -> t.id }) { index, tab ->
                TrayItem(
                    tab = tab,
                    index = index,
                    tabs = tabs,
                    current = tab.id == currentTabId,
                    selecting = selecting,
                    checked = tab.id in selection,
                    drag = drag,
                    bounds = bounds,
                    callbacks = callbacks,
                    modifier = Modifier.animateItem(
                        fadeInSpec = motion.standard(),
                        placementSpec = if (tab.id == drag.id) null else motion.standard(),
                        fadeOutSpec = motion.exit(),
                    ),
                ) { itemModifier ->
                    GridCard(
                        tab = tab,
                        current = tab.id == currentTabId,
                        selecting = selecting,
                        checked = tab.id in selection,
                        thumbnailVersion = thumbnailVersions[tab.id],
                        loadThumbnail = loadThumbnail,
                        landscape = landscape,
                        onClose = { callbacks.onClose(tab) },
                        modifier = itemModifier,
                    )
                }
            }
        }
    }
}

@Composable
private fun TabList(
    tabs: List<Tab>,
    currentTabId: String?,
    selecting: Boolean,
    selection: Set<String>,
    drag: TrayDrag,
    callbacks: ItemCallbacks,
    modifier: Modifier,
) {
    val state = rememberLazyListState()
    val motion = ZenTheme.motion
    LaunchedEffect(Unit) {
        tabs.indexOfFirst { it.id == currentTabId }.takeIf { it >= 0 }?.let { state.scrollToItem(it) }
    }
    val bounds = {
        state.layoutInfo.visibleItemsInfo.map {
            ItemBounds(it.key, Rect(Offset(0f, it.offset.toFloat()), Size(Float.MAX_VALUE / 4, it.size.toFloat())))
        }
    }
    LazyColumn(
        state = state,
        contentPadding = PaddingValues(start = ZenSpacing.m, end = ZenSpacing.m, top = ZenSpacing.xs, bottom = BOTTOM_BAR_SPACE),
        verticalArrangement = Arrangement.spacedBy(ZenSpacing.xs),
        modifier = modifier.fillMaxWidth(),
    ) {
        itemsIndexed(tabs, key = { _, t -> t.id }) { index, tab ->
            TrayItem(
                tab = tab,
                index = index,
                tabs = tabs,
                current = tab.id == currentTabId,
                selecting = selecting,
                checked = tab.id in selection,
                drag = drag,
                bounds = bounds,
                callbacks = callbacks,
                modifier = Modifier.animateItem(
                    fadeInSpec = motion.standard(),
                    placementSpec = if (tab.id == drag.id) null else motion.standard(),
                    fadeOutSpec = motion.exit(),
                ),
            ) { itemModifier ->
                ListRow(
                    tab = tab,
                    current = tab.id == currentTabId,
                    selecting = selecting,
                    checked = tab.id in selection,
                    onClose = { callbacks.onClose(tab) },
                    modifier = itemModifier,
                )
            }
        }
    }
}

/**
 * One tab in the grid or list, with the gestures both share: tap, swipe to close, long-press to select, and
 * long-press then drag to reorder. TalkBack gets the same actions by name.
 */
@Composable
private fun TrayItem(
    tab: Tab,
    index: Int,
    tabs: List<Tab>,
    current: Boolean,
    selecting: Boolean,
    checked: Boolean,
    drag: TrayDrag,
    bounds: () -> List<ItemBounds>,
    callbacks: ItemCallbacks,
    modifier: Modifier,
    content: @Composable (Modifier) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val dragging = drag.id == tab.id
    // Plain remember, not the saveable default: the grid keeps saved state per tab id, so a tab brought back
    // by Undo would otherwise return already swiped away and close itself again.
    val swipe = remember(tab.id) { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, positionalThreshold = { it * 0.4f }) }

    val gestures = Modifier.pointerInput(tab.id) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val longPress = awaitLongPressOrCancellation(down.id)
            if (longPress == null) {
                // Released before the long-press timeout without anyone (scrolling, swiping) taking the gesture.
                val up = currentEvent.changes.firstOrNull { it.id == down.id }
                if (up != null && up.changedToUp() && !up.isConsumed) {
                    up.consume()
                    callbacks.onTap(tab)
                }
                return@awaitEachGesture
            }
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            val mine = bounds().firstOrNull { it.key == tab.id } ?: return@awaitEachGesture
            drag.id = tab.id
            drag.start = mine.rect.topLeft
            drag.offset = Offset.Zero
            var travelled = 0f
            drag(longPress.id) { change ->
                val delta = change.positionChange()
                travelled += delta.getDistance()
                drag.offset += delta
                change.consume()
            }
            if (travelled < viewConfiguration.touchSlop) {
                drag.reset()
                callbacks.onSelectStart(tab)
                return@awaitEachGesture
            }
            val all = bounds()
            val size = all.firstOrNull { it.key == tab.id }?.rect?.size ?: mine.rect.size
            val center = drag.start + drag.offset + Offset(size.width / 2f, size.height / 2f)
            val target = all.firstOrNull { it.key != tab.id && it.rect.contains(center) }?.key as? String
            if (target != null) callbacks.onMove(tab.id, target)
            callbacks.onDropped(target != null)
        }
    }

    val semantics = Modifier.semantics(mergeDescendants = true) {
        role = if (selecting) Role.Checkbox else Role.Button
        selected = if (selecting) checked else current
        if (current && !selecting) stateDescription = "Current tab"
        onClick(label = if (selecting) "Select" else "Switch to tab") { callbacks.onTap(tab); true }
        onLongClick(label = "Select tabs") { callbacks.onSelectStart(tab); true }
        customActions = buildList {
            if (index > 0) add(CustomAccessibilityAction("Move earlier") { callbacks.onMove(tab.id, tabs[index - 1].id); true })
            if (index < tabs.lastIndex) add(CustomAccessibilityAction("Move later") { callbacks.onMove(tab.id, tabs[index + 1].id); true })
            add(CustomAccessibilityAction("Close tab") { callbacks.onClose(tab); true })
        }
    }

    SwipeToDismissBox(
        state = swipe,
        backgroundContent = {},
        modifier = modifier
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer {
                if (dragging) {
                    // Drawn where the finger is, relative to wherever the list currently lays this tab out.
                    val now = bounds().firstOrNull { it.key == tab.id }?.rect?.topLeft ?: drag.start
                    val shift = drag.start + drag.offset - now
                    translationX = shift.x
                    translationY = shift.y
                    scaleX = 1.04f
                    scaleY = 1.04f
                    shadowElevation = 8.dp.toPx()
                }
            },
        gesturesEnabled = !selecting && drag.id == null,
        onDismiss = { callbacks.onClose(tab) },
    ) {
        content(gestures.then(semantics))
    }
}

@Composable
private fun GridCard(
    tab: Tab,
    current: Boolean,
    selecting: Boolean,
    checked: Boolean,
    thumbnailVersion: Long?,
    loadThumbnail: suspend (String) -> ImageBitmap?,
    landscape: Boolean,
    onClose: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(ZenRadius.l)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (checked) colors.secondaryContainer else colors.surfaceContainerHigh)
            .then(if (current) Modifier.border(CURRENT_BORDER, colors.primary, shape) else Modifier),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(40.dp).padding(start = ZenSpacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TabAvatar(tab, selected = false, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(ZenSpacing.s))
            Text(
                tab.title,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TrailingControl(tab, selecting, checked, onClose)
        }
        Thumbnail(
            tab = tab,
            version = thumbnailVersion,
            load = loadThumbnail,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(if (landscape) 1f else 0.8f)
                .padding(start = ZenSpacing.xs, end = ZenSpacing.xs, bottom = ZenSpacing.xs)
                .clip(RoundedCornerShape(ZenRadius.m)),
        )
    }
}

@Composable
private fun ListRow(
    tab: Tab,
    current: Boolean,
    selecting: Boolean,
    checked: Boolean,
    onClose: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(ZenRadius.l)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(shape)
            .background(
                when {
                    checked -> colors.secondaryContainer
                    current -> colors.surfaceContainerHighest
                    else -> colors.surfaceContainerLow
                }
            )
            .then(if (current) Modifier.border(CURRENT_BORDER, colors.primary, shape) else Modifier)
            .padding(start = ZenSpacing.m, top = ZenSpacing.s, bottom = ZenSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TabAvatar(tab, selected = current)
        Spacer(Modifier.width(ZenSpacing.m))
        Column(Modifier.weight(1f)) {
            Text(
                tab.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val host = if (tab.url == NEW_TAB_URL) "" else displayHost(tab.url)
            if (host.isNotEmpty()) {
                Text(
                    host,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        TrailingControl(tab, selecting, checked, onClose)
    }
}

@Composable
private fun TrailingControl(tab: Tab, selecting: Boolean, checked: Boolean, onClose: () -> Unit) {
    if (selecting) {
        Box(Modifier.size(ZenSize.touchTarget), contentAlignment = Alignment.Center) {
            Icon(
                if (checked) Icons.Default.CheckCircle else Icons.Outlined.Circle,
                contentDescription = null,
                tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        IconButton(onClick = onClose) {
            Icon(Icons.Default.Close, contentDescription = "Close ${tab.title}", modifier = Modifier.size(ZenSize.iconSmall))
        }
    }
}

/** The page as the user last saw it, or the site's letter when there's no picture yet. */
@Composable
private fun Thumbnail(tab: Tab, version: Long?, load: suspend (String) -> ImageBitmap?, modifier: Modifier) {
    val image by produceState<ImageBitmap?>(null, tab.id, version) { value = load(tab.id) }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerLowest), contentAlignment = Alignment.Center) {
        val bitmap = image
        if (bitmap != null && tab.url != NEW_TAB_URL) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            TabAvatar(tab, selected = false, modifier = Modifier.size(36.dp))
        }
    }
}

// -------------------------------------------------------------------------------------------------------------
// Tab avatar
// -------------------------------------------------------------------------------------------------------------

/** Initial-letter avatar with a colour derived from the site, so tabs are recognisable without fetching icons. */
@Composable
fun TabAvatar(tab: Tab, selected: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    val source = if (tab.url == NEW_TAB_URL) tab.title else avatarHost(displayHost(tab.url)).ifEmpty { tab.title }
    val letter = source.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "•"
    val hue = ((source.lowercase().hashCode().toLong() and 0xFFFFFFFFL) % 360).toFloat()
    val background = if (selected) colors.primary else Color.hsl(hue, 0.45f, if (dark) 0.32f else 0.86f)
    val content = when {
        selected -> colors.onPrimary
        dark -> Color(0xFFF1EFF4)
        else -> Color(0xFF1B1B21)
    }
    // Fixed size: the avatar is decorative and must not overflow at large font scales.
    val fontSize = with(LocalDensity.current) { 13.dp.toSp() }
    Box(
        modifier = modifier
            .size(ZenSize.favicon)
            .clip(CircleShape)
            .background(background)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Text(letter, color = content, fontSize = fontSize, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * The part of a host that names the site, for the avatar letter: "en.wikipedia.org" and "m.wikipedia.org"
 * both become "wikipedia.org". Drops www/m/mobile and two-letter language labels while more than two remain.
 */
internal fun avatarHost(host: String): String {
    var labels = host.lowercase().split('.').filter { it.isNotEmpty() }
    while (labels.size > 2 && (labels.first() in avatarPrefixes || labels.first().length == 2)) labels = labels.drop(1)
    return labels.joinToString(".")
}

private val avatarPrefixes = setOf("www", "m", "mobile")

private val CURRENT_BORDER = 2.dp
private val BOTTOM_BAR_SPACE = 96.dp
private val EMPTY_TOP_SPACE = 190.dp
private const val DROP_TIMEOUT_MS = 1_000L
