/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

@file:OptIn(ExperimentalMaterial3Api::class)

package app.zen.browser.ui.main

import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.TextAutoSize
import app.zen.browser.ui.theme.ZenMenu
import app.zen.browser.ui.theme.SystemBarIcons
import app.zen.browser.model.TabFolder
import app.zen.browser.R
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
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
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.zen.browser.model.Tab
import app.zen.browser.ui.theme.ZenRadius
import app.zen.browser.ui.theme.ZenSize
import app.zen.browser.ui.theme.ZenSpacing
import app.zen.browser.ui.theme.LocalZenBaseChrome
import app.zen.browser.ui.theme.LocalZenChrome
import app.zen.browser.ui.theme.ZenPrivateColorScheme
import app.zen.browser.ui.theme.ZenPrivateChrome
import app.zen.browser.ui.theme.GlassSource
import app.zen.browser.ui.theme.InfoButton
import app.zen.browser.ui.theme.ZenBottomSheet
import app.zen.browser.ui.theme.ZenButton
import app.zen.browser.ui.theme.ZenSegmented
import app.zen.browser.ui.theme.ZenTextField
import app.zen.browser.ui.theme.ZenTheme
import app.zen.browser.ui.theme.glassSource
import app.zen.browser.ui.theme.rememberGlassSource
import app.zen.browser.ui.theme.selectionRing
import app.zen.browser.ui.theme.zenGlass
import app.zen.browser.ui.theme.zenCard
import app.zen.browser.ui.theme.zenRaised
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Retain whole groups when any member matches, preserving group actions and tab order. */
internal fun filterTrayEntries(entries: List<TrayEntry>, query: String): List<TrayEntry> {
    val term = query.trim()
    fun matches(tab: Tab) = tab.title.contains(term, ignoreCase = true) || tab.url.contains(term, ignoreCase = true)
    return if (term.isEmpty()) entries else entries.filter {
        when (it) {
            is TrayEntry.Single -> matches(it.tab)
            is TrayEntry.Group -> it.tabs.any(::matches)
            is TrayEntry.Locked -> false // its tabs may match, and that must not show
        }
    }
}

/** Everything the tab manager can ask the browser to do. */
class TabTrayActions(
    val onSelectTab: (String) -> Unit,
    val onCloseTab: (String) -> Unit,
    val onCloseTabs: (Set<String>) -> Unit,
    val onCloseAll: (isPrivate: Boolean) -> Unit,
    val onNewTab: (isPrivate: Boolean) -> Unit,
    val onMoveTab: (tabId: String, targetId: String) -> Unit,
    val onSetPinned: (tabId: String, pinned: Boolean) -> Unit = { _, _ -> },
    val onUnpinTabs: (Set<String>) -> Unit = {},
    val onTabSettings: () -> Unit,
    val onDismiss: () -> Unit,
    val onCreateGroup: (name: String, color: GroupColor, tabIds: Set<String>) -> Unit,
    val onAddToGroup: (tabIds: Set<String>, groupId: String) -> Unit,
    val onRemoveFromGroup: (tabId: String) -> Unit,
    val onEditGroup: (groupId: String, name: String, color: GroupColor) -> Unit,
    val onUngroup: (groupId: String) -> Unit,
    val onDeleteGroup: (groupId: String) -> Unit,
    val onRestoreClosedTab: (String) -> Unit,
)

/**
 * The tab manager, modelled on Firefox for Android's: a full-screen page opened from the tab counter and closed
 * with Back. Tabs show as a grid of page pictures (or a list, in Settings). Tap to switch, swipe to close,
 * long-press to select several, long-press and drag to reorder. A floating bar holds the menu and New tab.
 * Tab groups show as one card; tapping it opens the group's tabs in a sheet. Selected tabs can be added to a group,
 * and dropping a dragged tab on a group card adds it there. Essentials sit above the tabs and scroll with them.
 * How locked groups and tabs look is in LockSheets.kt.
 */
@Composable
fun TabTray(
    normalTabs: List<Tab>,
    privateTabs: List<Tab>,
    groups: List<TabFolder>,
    currentTabId: String?,
    gridView: Boolean,
    thumbnailVersions: Map<String, Long>,
    loadThumbnail: suspend (String) -> ImageBitmap?,
    actions: TabTrayActions,
    locks: TrayLocks,
    recentlyClosed: List<Tab> = emptyList(),
    startPrivate: Boolean = privateTabs.any { it.id == currentTabId },
    privateHidden: Boolean = false,
    essentials: List<EssentialTile> = emptyList(),
    editingEssentials: Boolean = false,
    essentialActions: EssentialActions,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    var requestedPrivate by remember(privateHidden, startPrivate) { mutableStateOf(startPrivate && !privateHidden) }
    val privateMode = !privateHidden && requestedPrivate
    val revealed = privateMode && locks.privateRevealed
    val tabs = when {
        revealed -> privateTabs.partition { !locks.isLocked(it) }.let { (ordinary, locked) -> ordinary + locked }
        privateMode -> privateTabs
        else -> normalTabs
    }
    var searching by remember(privateHidden) { mutableStateOf(false) }
    var query by remember(privateHidden) { mutableStateOf("") }
    val searchFocus = remember { FocusRequester() }
    LaunchedEffect(searching) { if (searching) searchFocus.requestFocus() }
    var selecting by remember(privateMode) { mutableStateOf(false) }
    var selection by remember(privateMode) { mutableStateOf(emptySet<String>()) }
    var confirmCloseAll by remember(privateMode) { mutableStateOf(false) }
    var openGroupId by rememberSaveable(privateMode) { mutableStateOf<String?>(null) }
    var groupDialog by remember(privateMode) { mutableStateOf<GroupDialog?>(null) }
    var recentlyClosedOpen by remember(privateMode) { mutableStateOf(false) }
    var lockPrompt by remember(privateMode) { mutableStateOf<LockPrompt?>(null) }
    val drag = remember(privateMode) { TrayDrag() }
    SystemBarIcons(privateMode)
    // The grid is the only thing the bottom bar frosts over.
    // A new one per mode: a recording of private tabs must not outlive the private tray.
    val glass = key(privateMode) { rememberGlassSource() }
    val scope = rememberCoroutineScope()
    val allEntries = remember(tabs, groups, locks.hiddenGroups, privateMode) {
        if (privateMode) tabs.map { TrayEntry.Single(it) } else trayEntries(tabs, groups, locks.hiddenGroups)
    }
    val entries = remember(allEntries, query) { filterTrayEntries(allEntries, query) }
    val sections = if (!revealed) null else {
        val ordinary = entries.count { it is TrayEntry.Single && !locks.isLocked(it.tab) }
        val none = ordinary == entries.size
        PrivateSections(ordinary, showLocked = !none || query.isBlank(), showEmpty = none && query.isBlank(), locks.onHidePrivate)
    }
    val tiles = remember(essentials, query, privateMode) { if (privateMode) emptyList() else filterEssentials(essentials, query) }
    // Edit mode is about the tiles: it ends when they leave the screen or tabs are being selected instead.
    LaunchedEffect(privateMode, selecting) { if (privateMode || selecting) essentialActions.onEditingChange(false) }
    val pinnedCount = if (privateMode) 0 else tabs.count { it.isPinned }
    val groupMenu = GroupMenuActions(
        onEdit = { group -> groupDialog = GroupDialog.Edit(group) },
        onUngroup = { group -> actions.onUngroup(group.id) },
        onDelete = { group -> actions.onDeleteGroup(group.id) },
        onLock = { group -> if (!locks.onLockGroup(group.id)) lockPrompt = LockPrompt.First(groupId = group.id) },
        // Open already, so it needs no passcode.
        onRemoveLock = { group -> scope.launch { locks.onRemoveLock(group.id, "") } },
        isOpenLocked = locks::isOpenLocked,
    )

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
    BackHandler(enabled = searching) { searching = false; query = "" }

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
        onUnpin = { tab -> actions.onSetPinned(tab.id, false) },
        onMove = { tabId, target ->
            // Dropped on a group card: join the group, as in Firefox. Otherwise take the target's place.
            if (!privateMode) {
                groupIdFromKey(target)?.let { actions.onAddToGroup(setOf(tabId), it) } ?: actions.onMoveTab(tabId, target)
            }
        },
        onOpenGroup = { group -> if (!selecting) openGroupId = group.id },
        groupMenu = groupMenu,
        lockedGroups = LockedGroupActions(
            onUnlock = { lockPrompt = LockPrompt.Passcode(it, LockPrompt.Then.OPEN) },
            onRemoveLock = { lockPrompt = LockPrompt.Passcode(it, LockPrompt.Then.REMOVE_LOCK) },
            onDelete = { lockPrompt = LockPrompt.Passcode(it, LockPrompt.Then.DELETE) },
        ),
        isLockedTab = { privateMode && locks.isLocked(it) },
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

    // The tray sits on the Zen ground, plum and in private colours only while the private section is open,
    // whichever kind of tab is current behind it.
    CompositionLocalProvider(LocalZenChrome provides if (privateMode) ZenPrivateChrome else LocalZenBaseChrome.current) {
    MaterialTheme(colorScheme = if (privateMode) ZenPrivateColorScheme else colors) {
    Surface(modifier.fillMaxSize(), color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface) {
        Box(Modifier.fillMaxSize().zenGround().safeDrawingPadding()) {
            Column(Modifier.fillMaxSize()) {
                if (selecting) {
                    // Locks them all if any is an ordinary tab. Pointless while every private tab is a locked one.
                    val unlocks = revealed && selection.isNotEmpty() && tabs.all { it.id !in selection || locks.isLocked(it) }
                    SelectionBar(
                        count = selection.size,
                        onDone = ::exitSelection,
                        onSelectAll = {
                            selection = entries.filterIsInstance<TrayEntry.Single>().mapTo(HashSet()) { it.tab.id }
                        },
                        onAddToGroup = if (privateMode) null else ({ groupDialog = GroupDialog.Pick(selection) }),
                        unlocks = unlocks,
                        onLock = if (!privateMode || locks.state.lockAllPrivate) null else ({
                            if (unlocks) locks.onUnlockTabs(selection)
                            else if (!locks.onLockTabs(selection)) lockPrompt = LockPrompt.First(tabIds = selection)
                            exitSelection()
                        }),
                        hasPinned = tabs.any { it.isPinned && it.id in selection },
                        onUnpin = {
                            actions.onUnpinTabs(selection)
                            exitSelection()
                        },
                        onClose = {
                            actions.onCloseTabs(selection)
                            exitSelection()
                        },
                    )
                } else {
                    TrayTopBar(count = tabs.size, isPrivate = privateMode,
                        onBack = { if (searching) { searching = false; query = "" } else actions.onDismiss() },
                        onSearch = { searching = !searching; query = "" })
                }
                if (searching) {
                    ZenTextField(value = query, onValueChange = { query = it },
                        label = "Search tabs",
                        trailingIcon = { IconButton(onClick = { searching = false; query = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Close search")
                        } },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = ZenSpacing.l).focusRequester(searchFocus))
                }
                CompositionLocalProvider(
                    LocalSaveableStateRegistry provides if (privateMode) null else LocalSaveableStateRegistry.current,
                ) {
                    key(privateMode) {
                        val lead: (@Composable () -> Unit)? = if (tiles.isEmpty()) null else {
                            {
                                Column {
                                    EssentialsSection(tiles, currentTabId, essentialActions, editing = editingEssentials, enabled = !selecting)
                                    if (entries.isNotEmpty()) SectionHeader(
                                        stringResource(R.string.tabs_heading), Modifier.padding(top = ZenSpacing.xs),
                                        // The cards' own spacing adds the rest.
                                        bottomSpace = if (gridView) 0.dp else ZenSpacing.xs,
                                    )
                                }
                            }
                        }
                        when {
                            tiles.isEmpty() && entries.isEmpty() && query.isNotBlank() -> Box(Modifier.weight(1f).fillMaxWidth().glassSource(glass), contentAlignment = Alignment.Center) {
                                Text("No tabs match", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            entries.isEmpty() && query.isBlank() && sections == null -> EmptyTray(
                                isPrivate = privateMode, lead = lead, sidePadding = if (gridView) ZenSpacing.l else ZenSpacing.m,
                                modifier = Modifier.weight(1f).glassSource(glass),
                            )
                            gridView -> TabGrid(
                                entries, currentTabId, selecting, selection, drag, thumbnailVersions, loadThumbnail, callbacks,
                                lead, sections, Modifier.weight(1f).glassSource(glass),
                            )
                            else -> TabList(entries, currentTabId, selecting, selection, drag, callbacks, lead, sections, Modifier.weight(1f).glassSource(glass))
                        }
                    }
                }
            }
            if (!selecting) {
                TrayBottomBar(
                    isPrivate = privateMode,
                    privateHidden = privateHidden,
                    glass = glass,
                    onModeChange = { requestedPrivate = it },
                    hasTabs = tabs.isNotEmpty(),
                    pinnedCount = pinnedCount,
                    totalCount = tabs.size,
                    onSelectTabs = { selecting = true },
                    onTabSettings = actions.onTabSettings,
                    onCloseAll = { confirmCloseAll = true },
                    onNewTab = { actions.onNewTab(privateMode) },
                    onNewLockedTab = locks.onNewLockedTab.takeIf { revealed && !locks.state.lockAllPrivate },
                    onRecentlyClosed = { recentlyClosedOpen = true },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
    }
    }

    if (recentlyClosedOpen && !privateMode) {
        ZenBottomSheet(onDismissRequest = { recentlyClosedOpen = false }) {
            Column(Modifier.fillMaxWidth().padding(bottom = ZenSpacing.l)) {
                Text("Recently closed", style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.m))
                if (recentlyClosed.isEmpty()) {
                    Text("No recently closed tabs", color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(ZenSpacing.l))
                } else {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 480.dp)) {
                        items(recentlyClosed, key = { it.id }) { tab ->
                            Column(Modifier.fillMaxWidth().heightIn(min = ZenSize.touchTarget)
                                .clickable {
                                    recentlyClosedOpen = false
                                    actions.onRestoreClosedTab(tab.id)
                                }.padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.m)) {
                                Text(tab.title.ifBlank { displayHost(tab.url) }, style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(tab.url, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmCloseAll) {
        AlertDialog(
            onDismissRequest = { confirmCloseAll = false },
            title = {
                Text(when {
                    privateMode -> "Close all private tabs?"
                    pinnedCount > 0 -> stringResource(R.string.close_all_unpinned_title)
                    else -> "Close all tabs?"
                })
            },
            text = {
                if (pinnedCount > 0 && !privateMode) {
                    Text(
                        pluralStringResource(R.plurals.close_all_will_close, tabs.size - pinnedCount, tabs.size - pinnedCount) + " " +
                            pluralStringResource(R.plurals.close_all_pinned_stay, pinnedCount, pinnedCount) + " " +
                            stringResource(R.string.undo_right_after),
                    )
                } else {
                    Text("All ${tabs.size} ${if (privateMode) "private tabs" else "tabs"} here will close. You can undo this right after.")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmCloseAll = false
                    actions.onCloseAll(privateMode)
                }) { Text("Close all", color = colors.error) }
            },
            dismissButton = { TextButton(onClick = { confirmCloseAll = false }) { Text("Cancel") } },
        )
    }

    // The open group's sheet follows the data: it closes by itself once the group has no tabs left.
    val openGroup = allEntries.filterIsInstance<TrayEntry.Group>().firstOrNull { it.group.id == openGroupId }
    LaunchedEffect(openGroup == null) { if (openGroup == null) openGroupId = null }
    openGroup?.let { entry ->
        GroupSheet(
            entry = entry,
            currentTabId = currentTabId,
            onSelectTab = { id -> openGroupId = null; actions.onSelectTab(id) },
            onCloseTab = actions.onCloseTab,
            onRemoveFromGroup = actions.onRemoveFromGroup,
            menu = groupMenu,
            onDismiss = { openGroupId = null },
        )
    }
    lockPrompt?.let { prompt ->
        BrowserModeTheme(privateMode) { LockPromptUi(prompt, locks, onPrompt = { lockPrompt = it }, onOpened = { openGroupId = it }) }
    }

    when (val dialog = groupDialog) {
        null -> Unit
        is GroupDialog.Pick -> AddToGroupDialog(
            groups = entries.filterIsInstance<TrayEntry.Group>().map { it.group },
            onNewGroup = { groupDialog = GroupDialog.Create(dialog.tabIds) },
            onPick = { group ->
                actions.onAddToGroup(dialog.tabIds, group.id)
                groupDialog = null
                exitSelection()
            },
            onDismiss = { groupDialog = null },
        )
        is GroupDialog.Create -> GroupEditDialog(
            title = "New tab group",
            confirmLabel = "Create",
            initialName = nextGroupName(groups),
            initialColor = GroupColor.Default,
            onConfirm = { name, color ->
                actions.onCreateGroup(name, color, dialog.tabIds)
                groupDialog = null
                exitSelection()
            },
            onDismiss = { groupDialog = null },
        )
        // It was locked while its name was being edited.
        is GroupDialog.Edit -> if (groups.none { it.id == dialog.group.id }) LaunchedEffect(Unit) { groupDialog = null } else GroupEditDialog(
            title = "Edit tab group",
            confirmLabel = "Save",
            initialName = dialog.group.title,
            initialColor = GroupColor.fromStored(dialog.group.color),
            onConfirm = { name, color ->
                actions.onEditGroup(dialog.group.id, name, color)
                groupDialog = null
            },
            onDismiss = { groupDialog = null },
        )
    }
}

private sealed interface GroupDialog {
    /** Choose a group (or a new one) for the selected tabs. */
    data class Pick(val tabIds: Set<String>) : GroupDialog
    data class Create(val tabIds: Set<String>) : GroupDialog
    data class Edit(val group: TabFolder) : GroupDialog
}

// -------------------------------------------------------------------------------------------------------------
// Bars
// -------------------------------------------------------------------------------------------------------------

@Composable
private fun TrayTopBar(count: Int, isPrivate: Boolean, onBack: () -> Unit, onSearch: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(64.dp).padding(horizontal = ZenSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to page")
        }
        Text(
            if (isPrivate) { if (count == 1) "1 private tab" else "$count private tabs" }
            else if (count == 1) "1 tab" else "$count tabs",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f).padding(start = ZenSpacing.xs),
        )
        IconButton(onClick = onSearch) { Icon(Icons.Default.Search, contentDescription = "Search tabs") }
    }
}

@Composable
private fun SelectionBar(
    count: Int,
    onDone: () -> Unit,
    onSelectAll: () -> Unit,
    onAddToGroup: (() -> Unit)?,
    /** Whether [onLock] makes the selected tabs ordinary ones instead. */
    unlocks: Boolean,
    onLock: (() -> Unit)?,
    hasPinned: Boolean,
    onUnpin: () -> Unit,
    onClose: () -> Unit,
) {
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
        if (onAddToGroup != null) IconButton(onClick = onAddToGroup, enabled = count > 0) {
            Icon(Icons.Outlined.CreateNewFolder, contentDescription = "Add to group")
        }
        if (onLock != null) IconButton(onClick = onLock, enabled = count > 0) {
            Icon(
                if (unlocks) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                contentDescription = if (unlocks) "Unlock selected tabs" else "Lock selected tabs",
            )
        }
        if (hasPinned) IconButton(onClick = onUnpin) {
            Icon(Icons.Outlined.PushPin, contentDescription = stringResource(R.string.unpin_selected_tabs))
        }
        IconButton(onClick = onClose, enabled = count > 0) {
            Icon(Icons.Default.Close, contentDescription = "Close selected tabs")
        }
    }
}

@Composable
private fun TrayBottomBar(
    isPrivate: Boolean,
    privateHidden: Boolean,
    glass: GlassSource,
    onModeChange: (Boolean) -> Unit,
    hasTabs: Boolean,
    pinnedCount: Int,
    totalCount: Int,
    onSelectTabs: () -> Unit,
    onTabSettings: () -> Unit,
    onCloseAll: () -> Unit,
    onNewTab: () -> Unit,
    /** Null unless the locked private tabs are showing. */
    onNewLockedTab: (() -> Unit)?,
    onRecentlyClosed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val allPinned = pinnedCount > 0 && totalCount == pinnedCount
    var menuOpen by remember(isPrivate) { mutableStateOf(false) }
    val roomForIcon = with(LocalConfiguration.current) { screenWidthDp / fontScale >= 340 }
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = ZenSpacing.m, vertical = ZenSpacing.l)
            .zenGlass(glass, RoundedCornerShape(ZenRadius.xl)).padding(ZenSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Default.MoreVert, contentDescription = "Tab manager menu")
            }
            ZenMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                if (!isPrivate) DropdownMenuItem(
                    text = { Text("Recently closed") },
                    leadingIcon = { Icon(Icons.Default.History, contentDescription = null) },
                    onClick = { menuOpen = false; onRecentlyClosed() },
                )
                if (onNewLockedTab != null) DropdownMenuItem(
                    text = { Text("New locked private tab") },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_private_locked), contentDescription = null, modifier = Modifier.size(ZenSize.icon)) },
                    onClick = { menuOpen = false; onNewLockedTab() },
                )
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
                // Pinned tabs stay, so with only pinned tabs left there is nothing to close (greyed, not hidden).
                val canCloseAll = hasTabs && (isPrivate || !allPinned)
                DropdownMenuItem(
                    text = {
                        Text(
                            when {
                                isPrivate -> "Close all private tabs"
                                pinnedCount > 0 -> stringResource(R.string.close_all_unpinned_tabs)
                                else -> "Close all tabs"
                            },
                            color = if (canCloseAll) colors.error else colors.onSurfaceVariant,
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = null, tint = if (canCloseAll) colors.error else colors.onSurfaceVariant)
                    },
                    enabled = canCloseAll,
                    onClick = { menuOpen = false; onCloseAll() },
                )
            }
        }

        if (privateHidden) {
            Text("Tabs", modifier = Modifier.weight(1f).padding(horizontal = ZenSpacing.s), textAlign = TextAlign.Center)
        } else ZenSegmented(
            options = listOf(false, true),
            selected = isPrivate,
            onSelect = onModeChange,
            modifier = Modifier.weight(1f).padding(horizontal = ZenSpacing.s),
            adaptive = false,
        ) { priv ->
            // Narrow screens and large text need the room for the word.
            if (priv && roomForIcon) Icon(painterResource(R.drawable.ic_private), contentDescription = null, modifier = Modifier.size(20.dp))
            Text(if (priv) "Private" else "Tabs", maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 14.sp))
        }
        ZenButton(onClick = onNewTab, main = true, shape = RoundedCornerShape(ZenRadius.l)) {
            Icon(Icons.Default.Add, contentDescription = if (isPrivate) "New private tab" else "New tab")
        }
    }
}

/** No tabs open. [lead] is the Essentials section, which can be there without any tabs. */
@Composable
private fun EmptyTray(isPrivate: Boolean, lead: (@Composable () -> Unit)?, sidePadding: Dp, modifier: Modifier = Modifier) {
    if (lead == null) return EmptyTrayMessage(isPrivate, topSpace = EMPTY_TOP_SPACE, modifier)
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = BOTTOM_BAR_SPACE)) {
        Box(Modifier.padding(start = sidePadding, end = sidePadding, top = ZenSpacing.xs)) { lead() }
        EmptyTrayMessage(isPrivate, topSpace = ZenSpacing.xxxl)
    }
}

@Composable
private fun EmptyTrayMessage(isPrivate: Boolean, topSpace: Dp, modifier: Modifier = Modifier) {
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val centred = landscape && topSpace == EMPTY_TOP_SPACE
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = ZenSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = if (centred) Arrangement.Center else Arrangement.Top,
    ) {
        if (!centred) Spacer(Modifier.height(topSpace))
        Icon(
            if (isPrivate) painterResource(R.drawable.ic_private) else rememberVectorPainter(Icons.Outlined.Tab),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(ZenSpacing.l))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (isPrivate) "No private tabs" else "No tabs",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (isPrivate) InfoButton("Private tabs aren't saved and don't keep history. They close when Pocket Zen is closed.", "private tabs")
        }
    }
}

// -------------------------------------------------------------------------------------------------------------
// Grid and list
// -------------------------------------------------------------------------------------------------------------

private class ItemCallbacks(
    val onTap: (Tab) -> Unit,
    val onSelectStart: (Tab) -> Unit,
    val onClose: (Tab) -> Unit,
    val onUnpin: (Tab) -> Unit,
    /** [target] is a tab id, or a group card's key (see [groupKey]). */
    val onMove: (tabId: String, target: String) -> Unit,
    val onDropped: (moved: Boolean) -> Unit,
    val onOpenGroup: (TabFolder) -> Unit,
    val groupMenu: GroupMenuActions,
    val lockedGroups: LockedGroupActions,
    /** A locked private tab, which only shows after the passcode. */
    val isLockedTab: (Tab) -> Boolean,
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

/** For TalkBack's "Move earlier/later": the tab next to entry [index], at the near edge of a group. */
private fun neighbourTab(entries: List<TrayEntry>, index: Int, earlier: Boolean): String? {
    // Tabs move only inside their own section: a pinned tab never trades places with an unpinned one.
    val pinned = (entries.getOrNull(index) as? TrayEntry.Single)?.tab?.isPinned == true
    return when (val next = entries.getOrNull(if (earlier) index - 1 else index + 1)) {
        is TrayEntry.Single -> next.tab.id.takeIf { next.tab.isPinned == pinned }
        is TrayEntry.Group -> if (pinned) null else if (earlier) next.tabs.first().id else next.tabs.last().id
        is TrayEntry.Locked, null -> null
    }
}

private fun currentIndex(entries: List<TrayEntry>, currentTabId: String?): Int = entries.indexOfFirst { entry ->
    when (entry) {
        is TrayEntry.Single -> entry.tab.id == currentTabId
        is TrayEntry.Group -> entry.tabs.any { it.id == currentTabId }
        is TrayEntry.Locked -> false
    }
}

@Composable
private fun TabGrid(
    entries: List<TrayEntry>,
    currentTabId: String?,
    selecting: Boolean,
    selection: Set<String>,
    drag: TrayDrag,
    thumbnailVersions: Map<String, Long>,
    loadThumbnail: suspend (String) -> ImageBitmap?,
    callbacks: ItemCallbacks,
    lead: (@Composable () -> Unit)?,
    sections: PrivateSections?,
    modifier: Modifier,
) {
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val state = rememberLazyGridState()
    val motion = ZenTheme.motion
    val bounds = {
        state.layoutInfo.visibleItemsInfo.map {
            ItemBounds(
                it.key,
                Rect(Offset(it.offset.x.toFloat(), it.offset.y.toFloat()), Size(it.size.width.toFloat(), it.size.height.toFloat())),
            )
        }
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val columns = trayColumns(maxWidth.value.toInt(), landscape)
        LaunchedEffect(Unit) {
            val index = currentIndex(entries, currentTabId)
            if (index < 0) return@LaunchedEffect
            // The empty cell after the pinned cards is an item of its own.
            val pinnedCards = entries.takeWhile { it is TrayEntry.Single && it.tab.isPinned }.size
            val gapItem = if (index >= pinnedCards && pinnedRowGap(pinnedCards, columns, entries.size) > 0) 1 else 0
            val item = index + gapItem + (sections?.headingsBefore(index) ?: 0) + if (lead == null) 0 else 1
            if (lead != null) {
                // Essentials stay in sight unless the current tab is below the screen.
                val info = snapshotFlow { state.layoutInfo }.first { it.visibleItemsInfo.isNotEmpty() }
                val end = info.visibleItemsInfo.firstOrNull { it.index == item }?.let { it.offset.y + it.size.height }
                if (end != null && end <= info.viewportEndOffset - info.afterContentPadding) return@LaunchedEffect
            }
            state.scrollToItem(item)
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = state,
            contentPadding = PaddingValues(start = ZenSpacing.l, end = ZenSpacing.l, top = ZenSpacing.xs, bottom = BOTTOM_BAR_SPACE),
            horizontalArrangement = Arrangement.spacedBy(ZenSpacing.m),
            verticalArrangement = Arrangement.spacedBy(ZenSpacing.m),
            modifier = Modifier.fillMaxSize(),
        ) {
            val pinnedEntries = entries.takeWhile { it is TrayEntry.Single && it.tab.isPinned }.size
            val gap = pinnedRowGap(pinnedEntries, columns, entries.size)
            val cell: @Composable LazyGridItemScope.(Int, TrayEntry) -> Unit = { index, entry ->
                val itemMotion = Modifier.animateItem(
                    fadeInSpec = motion.standard(),
                    placementSpec = if (entry.key == drag.id) null else motion.standard(),
                    fadeOutSpec = if (callbacks.behindLock(entry)) null else motion.exit(),
                )
                when (entry) {
                    is TrayEntry.Group -> GroupCard(
                        entry = entry,
                        current = entry.tabs.any { it.id == currentTabId },
                        selecting = selecting,
                        thumbnailVersions = thumbnailVersions,
                        loadThumbnail = loadThumbnail,
                        landscape = landscape,
                        onOpen = { callbacks.onOpenGroup(entry.group) },
                        menu = callbacks.groupMenu,
                        modifier = itemMotion,
                    )
                    is TrayEntry.Locked -> LockedGroupCard(entry.group, selecting, landscape, callbacks.lockedGroups, itemMotion)
                    is TrayEntry.Single -> {
                        val tab = entry.tab
                        TrayItem(
                            tab = tab,
                            earlierId = neighbourTab(entries, index, earlier = true),
                            laterId = neighbourTab(entries, index, earlier = false),
                            current = tab.id == currentTabId,
                            selecting = selecting,
                            checked = tab.id in selection,
                            drag = drag,
                            bounds = bounds,
                            callbacks = callbacks,
                            modifier = itemMotion,
                        ) { itemModifier ->
                            GridCard(
                                tab = tab,
                                current = tab.id == currentTabId,
                                selecting = selecting,
                                checked = tab.id in selection,
                                thumbnailVersion = thumbnailVersions[tab.id],
                                loadThumbnail = loadThumbnail,
                                landscape = landscape,
                                locked = callbacks.isLockedTab(tab),
                                onClose = { callbacks.onClose(tab) },
                                onUnpin = { callbacks.onUnpin(tab) },
                                modifier = itemModifier,
                            )
                        }
                    }
                }
            }
            // A number key: see [dropTarget].
            if (lead != null) item(key = 0, span = { GridItemSpan(maxLineSpan) }) { lead() }
            if (sections != null) {
                val heading: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
                if (sections.ordinary > 0) item(key = 1, span = heading) { SectionHeader("Private", bottomSpace = 0.dp) }
                itemsIndexed(entries.take(sections.ordinary), key = { _, e -> e.key }) { index, entry -> cell(index, entry) }
                if (sections.showLocked) item(key = 2, span = heading) { LockedTabsHeader(sections.onHide) }
                itemsIndexed(entries.drop(sections.ordinary), key = { _, e -> e.key }) { index, entry -> cell(sections.ordinary + index, entry) }
                if (sections.showEmpty) item(key = 3, span = heading) { NoLockedTabs() }
                return@LazyVerticalGrid
            }
            // Pinned cards first; an empty cell after the last one keeps them out of the unpinned cards' row.
            itemsIndexed(entries.take(pinnedEntries), key = { _, e -> e.key }) { index, entry -> cell(index, entry) }
            if (gap > 0) item(key = "pinned-gap", span = { GridItemSpan(gap) }) { Spacer(Modifier.height(0.dp)) }
            itemsIndexed(entries.drop(pinnedEntries), key = { _, e -> e.key }) { index, entry -> cell(pinnedEntries + index, entry) }
        }
    }
}

@Composable
private fun TabList(
    entries: List<TrayEntry>,
    currentTabId: String?,
    selecting: Boolean,
    selection: Set<String>,
    drag: TrayDrag,
    callbacks: ItemCallbacks,
    lead: (@Composable () -> Unit)?,
    sections: PrivateSections?,
    modifier: Modifier,
) {
    val state = rememberLazyListState()
    val motion = ZenTheme.motion
    LaunchedEffect(Unit) {
        val index = currentIndex(entries, currentTabId)
        if (index < 0) return@LaunchedEffect
        val item = index + (sections?.headingsBefore(index) ?: 0) + if (lead == null) 0 else 1
        if (lead != null) {
            val info = snapshotFlow { state.layoutInfo }.first { it.visibleItemsInfo.isNotEmpty() }
            val end = info.visibleItemsInfo.firstOrNull { it.index == item }?.let { it.offset + it.size }
            if (end != null && end <= info.viewportEndOffset - info.afterContentPadding) return@LaunchedEffect
        }
        state.scrollToItem(item)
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
        if (lead != null) item(key = 0) { lead() }
        val row: @Composable LazyItemScope.(Int, TrayEntry) -> Unit = { index, entry ->
            val itemMotion = Modifier.animateItem(
                fadeInSpec = motion.standard(),
                placementSpec = if (entry.key == drag.id) null else motion.standard(),
                fadeOutSpec = if (callbacks.behindLock(entry)) null else motion.exit(),
            )
            when (entry) {
                is TrayEntry.Group -> GroupRow(
                    entry = entry,
                    current = entry.tabs.any { it.id == currentTabId },
                    selecting = selecting,
                    onOpen = { callbacks.onOpenGroup(entry.group) },
                    menu = callbacks.groupMenu,
                    modifier = itemMotion,
                )
                is TrayEntry.Locked -> LockedGroupRow(entry.group, selecting, callbacks.lockedGroups, itemMotion)
                is TrayEntry.Single -> {
                    val tab = entry.tab
                    TrayItem(
                        tab = tab,
                        earlierId = neighbourTab(entries, index, earlier = true),
                        laterId = neighbourTab(entries, index, earlier = false),
                        current = tab.id == currentTabId,
                        selecting = selecting,
                        checked = tab.id in selection,
                        drag = drag,
                        bounds = bounds,
                        callbacks = callbacks,
                        modifier = itemMotion,
                    ) { itemModifier ->
                        ListRow(
                            tab = tab,
                            current = tab.id == currentTabId,
                            selecting = selecting,
                            checked = tab.id in selection,
                            locked = callbacks.isLockedTab(tab),
                            onClose = { callbacks.onClose(tab) },
                            onUnpin = { callbacks.onUnpin(tab) },
                            modifier = itemModifier,
                        )
                    }
                }
            }
        }
        if (sections == null) itemsIndexed(entries, key = { _, e -> e.key }) { index, entry -> row(index, entry) }
        else {
            if (sections.ordinary > 0) item(key = 1) { SectionHeader("Private", bottomSpace = 0.dp) }
            itemsIndexed(entries.take(sections.ordinary), key = { _, e -> e.key }) { index, entry -> row(index, entry) }
            if (sections.showLocked) item(key = 2) { LockedTabsHeader(sections.onHide) }
            itemsIndexed(entries.drop(sections.ordinary), key = { _, e -> e.key }) { index, entry -> row(sections.ordinary + index, entry) }
            if (sections.showEmpty) item(key = 3) { NoLockedTabs() }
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
    earlierId: String?,
    laterId: String?,
    current: Boolean,
    selecting: Boolean,
    checked: Boolean,
    drag: TrayDrag,
    bounds: () -> List<ItemBounds>,
    callbacks: ItemCallbacks,
    modifier: Modifier,
    content: @Composable (Modifier) -> Unit,
) {
    val haptics = modsHaptics()
    val dragging = drag.id == tab.id
    // Plain remember, not the saveable default: the grid keeps saved state per tab id, so a tab brought back
    // by Undo would otherwise return already swiped away and close itself again.
    val swipe = remember(tab.id) { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, positionalThreshold = { it * 0.4f }) }
    // A pinned tab does not swipe away: a swipe nudges it, and the close request ends in "Pinned tabs stay put".
    val nudge = remember(tab.id) { Animatable(0f) }
    val nudgePx = with(LocalDensity.current) { 18.dp.toPx() }
    val reduceMotion = ZenTheme.motion.reduced
    val scope = rememberCoroutineScope()
    val pinnedSwipe = if (tab.isPinned && !selecting) Modifier.pointerInput(tab.id) {
        var fired = false
        detectHorizontalDragGestures(onDragStart = { fired = false }) { _, dragAmount ->
            if (!fired) {
                fired = true
                callbacks.onClose(tab)
                if (!reduceMotion) scope.launch {
                    nudge.animateTo(if (dragAmount < 0) -nudgePx else nudgePx, tween(80))
                    nudge.animateTo(0f, tween(160))
                }
            }
        }
    } else Modifier

    // Private tabs keep their order, so a long press only selects.
    val gestures = if (tab.isIncognito) {
        Modifier.combinedClickable(onLongClick = { callbacks.onSelectStart(tab) }) { callbacks.onTap(tab) }
    } else Modifier.pointerInput(tab.id) {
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
            val target = all.firstOrNull { it.key != tab.id && it.rect.contains(center) }?.key.let(::dropTarget)
            if (target != null) callbacks.onMove(tab.id, target)
            callbacks.onDropped(target != null)
        }
    }

    val pinnedState = stringResource(R.string.pin_state_pinned)
    val unpinLabel = stringResource(R.string.unpin_tab)
    val semantics = Modifier.semantics(mergeDescendants = true) {
        role = if (selecting) Role.Checkbox else Role.Button
        selected = if (selecting) checked else current
        val state = listOfNotNull(
            "Current tab".takeIf { current && !selecting },
            pinnedState.takeIf { tab.isPinned },
        )
        if (state.isNotEmpty()) stateDescription = state.joinToString(", ")
        onClick(label = if (selecting) "Select" else "Switch to tab") { callbacks.onTap(tab); true }
        onLongClick(label = "Select tabs") { callbacks.onSelectStart(tab); true }
        customActions = buildList {
            if (tab.isPinned) add(CustomAccessibilityAction(unpinLabel) { callbacks.onUnpin(tab); true })
            if (!tab.isIncognito) {
                earlierId?.let { add(CustomAccessibilityAction("Move earlier") { callbacks.onMove(tab.id, it); true }) }
                laterId?.let { add(CustomAccessibilityAction("Move later") { callbacks.onMove(tab.id, it); true }) }
            }
            // A pinned tab has no Close: unpin first.
            if (!tab.isPinned) add(CustomAccessibilityAction("Close tab") { callbacks.onClose(tab); true })
        }
    }

    SwipeToDismissBox(
        state = swipe,
        backgroundContent = {},
        modifier = modifier
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer { translationX = nudge.value }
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
        gesturesEnabled = !selecting && drag.id == null && !tab.isPinned,
        onDismiss = { callbacks.onClose(tab) },
    ) {
        content(pinnedSwipe.then(gestures).then(semantics))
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
    locked: Boolean,
    onClose: () -> Unit,
    onUnpin: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(ZenRadius.l)
    Column(
        modifier
            .fillMaxWidth()
            .then(if (locked) Modifier.zenCard(shape) else Modifier.zenRaised(shape))
            .clip(shape)
            .then(if (checked) Modifier.background(colors.secondaryContainer) else Modifier)
            .then(if (current) Modifier.selectionRing(colors.primary, shape) else Modifier),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(40.dp).padding(start = ZenSpacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TabAvatar(tab, selected = false, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(ZenSpacing.s))
            TabName(tab, locked, MaterialTheme.typography.labelLarge, Modifier.weight(1f))
            TrailingControl(tab, selecting, checked, onClose, onUnpin)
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
    locked: Boolean = false,
    onClose: () -> Unit,
    onUnpin: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(ZenRadius.l)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .then(if (locked) Modifier.zenCard(shape) else Modifier.zenRaised(shape))
            .clip(shape)
            .then(if (checked) Modifier.background(colors.secondaryContainer) else Modifier)
            .then(if (current) Modifier.selectionRing(colors.primary, shape) else Modifier)
            .padding(start = ZenSpacing.m, top = ZenSpacing.s, bottom = ZenSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TabAvatar(tab, selected = current)
        Spacer(Modifier.width(ZenSpacing.m))
        Column(Modifier.weight(1f)) {
            TabName(tab, locked, MaterialTheme.typography.bodyLarge.copy(fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal))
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
        TrailingControl(tab, selecting, checked, onClose, onUnpin)
    }
}

/** The title, with a small lock after it on a locked private tab. */
@Composable
private fun TabName(tab: Tab, locked: Boolean, style: TextStyle, modifier: Modifier = Modifier) {
    Row(modifier, Arrangement.spacedBy(ZenSpacing.xs), Alignment.CenterVertically) {
        Text(tab.title, Modifier.weight(1f, fill = false), style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (locked) Icon(
            Icons.Outlined.Lock, contentDescription = "Locked", Modifier.size(ZenSize.iconSmall), MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TrailingControl(tab: Tab, selecting: Boolean, checked: Boolean, onClose: () -> Unit, onUnpin: () -> Unit) {
    if (selecting) {
        Box(Modifier.size(ZenSize.touchTarget), contentAlignment = Alignment.Center) {
            Icon(
                if (checked) Icons.Default.CheckCircle else Icons.Outlined.Circle,
                contentDescription = null,
                tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else if (tab.isPinned) {
        // A pinned tab has no close button: the filled pin takes its place and unpins (Undo in the snackbar).
        IconButton(onClick = onUnpin) {
            Icon(Icons.Filled.PushPin, contentDescription = stringResource(R.string.unpin_named, tab.title), modifier = Modifier.size(ZenSize.iconSmall))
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
    val image by produceState<ImageBitmap?>(null, tab.id, version) {
        value = if (tab.isIncognito) null else load(tab.id)
    }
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
// Tab groups
// -------------------------------------------------------------------------------------------------------------

/** The group menu, shared by the card's ⋮ and the open group's sheet: Firefox's Edit, Ungroup and Delete, and the lock. */
class GroupMenuActions(
    val onEdit: (TabFolder) -> Unit,
    val onUngroup: (TabFolder) -> Unit,
    val onDelete: (TabFolder) -> Unit,
    val onLock: (TabFolder) -> Unit,
    val onRemoveLock: (TabFolder) -> Unit,
    /** A locked group that the passcode opened: Lock hides it again. */
    val isOpenLocked: (TabFolder) -> Boolean,
)

/** A card that is hidden again the moment its lock closes: it must not fade out and show for 120 ms. */
private fun ItemCallbacks.behindLock(entry: TrayEntry): Boolean = when (entry) {
    is TrayEntry.Locked -> true
    is TrayEntry.Group -> lockedGroups.isOpenLocked(entry.group)
    is TrayEntry.Single -> isLockedTab(entry.tab)
}

private fun lockLabel(openLocked: Boolean) = if (openLocked) "Lock now" else "Lock group"

@Composable
private fun GroupMenuButton(group: TabFolder, menu: GroupMenuActions, tint: Color) {
    var open by remember { mutableStateOf(false) }
    val openLocked = menu.isOpenLocked(group)
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = "Menu for ${group.title}", tint = tint)
        }
        ZenMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Edit group") },
                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                onClick = { open = false; menu.onEdit(group) },
            )
            DropdownMenuItem(
                text = { Text(lockLabel(openLocked)) },
                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                onClick = { open = false; menu.onLock(group) },
            )
            if (openLocked) DropdownMenuItem(
                text = { Text("Remove lock") },
                leadingIcon = { Icon(Icons.Outlined.LockOpen, contentDescription = null) },
                onClick = { open = false; menu.onRemoveLock(group) },
            )
            DropdownMenuItem(
                text = { Text("Ungroup") },
                leadingIcon = { Icon(Icons.Outlined.FolderOff, contentDescription = null) },
                onClick = { open = false; menu.onUngroup(group) },
            )
            DropdownMenuItem(
                text = { Text("Delete group", color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                onClick = { open = false; menu.onDelete(group) },
            )
        }
    }
}

private fun groupSemantics(entry: TrayEntry.Group, menu: GroupMenuActions, onOpen: () -> Unit) = Modifier.semantics {
    role = Role.Button
    contentDescription = "Tab group ${entry.group.title}, ${tabCount(entry.tabs.size)}"
    onClick(label = "Open group") { onOpen(); true }
    val openLocked = menu.isOpenLocked(entry.group)
    if (openLocked) stateDescription = "Unlocked"
    customActions = listOfNotNull(
        CustomAccessibilityAction("Edit group") { menu.onEdit(entry.group); true },
        CustomAccessibilityAction(lockLabel(openLocked)) { menu.onLock(entry.group); true },
        if (openLocked) CustomAccessibilityAction("Remove lock") { menu.onRemoveLock(entry.group); true } else null,
        CustomAccessibilityAction("Ungroup") { menu.onUngroup(entry.group); true },
        CustomAccessibilityAction("Delete group") { menu.onDelete(entry.group); true },
    )
}

private fun tabCount(n: Int) = if (n == 1) "1 tab" else "$n tabs"

/** A group in the grid: a coloured title bar and the first four tabs' pictures, as in Firefox. */
@Composable
private fun GroupCard(
    entry: TrayEntry.Group,
    current: Boolean,
    selecting: Boolean,
    thumbnailVersions: Map<String, Long>,
    loadThumbnail: suspend (String) -> ImageBitmap?,
    landscape: Boolean,
    onOpen: () -> Unit,
    menu: GroupMenuActions,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val color = GroupColor.fromStored(entry.group.color)
    val shape = RoundedCornerShape(ZenRadius.l)
    Column(
        modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = if (selecting) 0.5f else 1f }
            .zenRaised(shape)
            .clip(shape)
            .then(if (current) Modifier.selectionRing(colors.primary, shape) else Modifier)
            .clickable(enabled = !selecting, onClick = onOpen)
            .then(groupSemantics(entry, menu, onOpen)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(40.dp).background(color.fill).padding(start = ZenSpacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                entry.group.title,
                style = MaterialTheme.typography.labelLarge,
                color = GroupColor.OnFill,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (menu.isOpenLocked(entry.group)) Icon(
                Icons.Outlined.LockOpen, contentDescription = null, Modifier.padding(horizontal = ZenSpacing.xs).size(ZenSize.iconSmall), GroupColor.OnFill,
            )
            Text(
                entry.tabs.size.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = GroupColor.OnFill,
            )
            if (selecting) Spacer(Modifier.width(ZenSpacing.m)) else GroupMenuButton(entry.group, menu, GroupColor.OnFill)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(if (landscape) 1f else 0.8f)
                .padding(ZenSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(ZenSpacing.xs),
        ) {
            val shown = entry.tabs.take(4)
            for (row in 0 until 2) {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ZenSpacing.xs)) {
                    for (col in 0 until 2) {
                        val tab = shown.getOrNull(row * 2 + col)
                        val cell = Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(ZenRadius.s))
                        if (tab != null) {
                            Thumbnail(tab, thumbnailVersions[tab.id], loadThumbnail, cell)
                        } else {
                            Box(cell.background(colors.surfaceContainerLowest))
                        }
                    }
                }
            }
        }
    }
}

/** A group in the list view: colour, name and count. */
@Composable
private fun GroupRow(
    entry: TrayEntry.Group,
    current: Boolean,
    selecting: Boolean,
    onOpen: () -> Unit,
    menu: GroupMenuActions,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val color = GroupColor.fromStored(entry.group.color)
    val shape = RoundedCornerShape(ZenRadius.l)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .graphicsLayer { alpha = if (selecting) 0.5f else 1f }
            .zenRaised(shape)
            .clip(shape)
            .then(if (current) Modifier.selectionRing(colors.primary, shape) else Modifier)
            .clickable(enabled = !selecting, onClick = onOpen)
            .then(groupSemantics(entry, menu, onOpen))
            .padding(start = ZenSpacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(ZenSize.favicon).clip(RoundedCornerShape(ZenRadius.s)).background(color.fill))
        Spacer(Modifier.width(ZenSpacing.m))
        Column(Modifier.weight(1f)) {
            Text(entry.group.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(tabCount(entry.tabs.size), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        if (menu.isOpenLocked(entry.group)) Icon(
            Icons.Outlined.LockOpen, contentDescription = null, Modifier.size(ZenSize.icon), colors.onSurfaceVariant,
        )
        if (!selecting) GroupMenuButton(entry.group, menu, colors.onSurfaceVariant)
    }
}

/** An open group: its tabs, each can be opened, closed or taken out of the group. */
@Composable
private fun GroupSheet(
    entry: TrayEntry.Group,
    currentTabId: String?,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onRemoveFromGroup: (String) -> Unit,
    menu: GroupMenuActions,
    onDismiss: () -> Unit,
) {
    val color = GroupColor.fromStored(entry.group.color)
    ZenBottomSheet(onDismissRequest = onDismiss) {
        if (menu.isOpenLocked(entry.group)) OpenLockedGroupHeader(entry.group, onLockNow = { menu.onLock(entry.group) })
        else Row(
            modifier = Modifier.fillMaxWidth().padding(start = ZenSpacing.l, end = ZenSpacing.xs, bottom = ZenSpacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(16.dp).clip(CircleShape).background(color.fill))
            Spacer(Modifier.width(ZenSpacing.m))
            Column(Modifier.weight(1f)) {
                Text(entry.group.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    tabCount(entry.tabs.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            GroupMenuButton(entry.group, menu, MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyColumn(
            contentPadding = PaddingValues(start = ZenSpacing.m, end = ZenSpacing.m, bottom = ZenSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(ZenSpacing.xs),
        ) {
            items(entry.tabs, key = { it.id }) { tab ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ListRow(
                        tab = tab,
                        current = tab.id == currentTabId,
                        selecting = false,
                        checked = false,
                        onClose = { onCloseTab(tab.id) },
                        onUnpin = {},
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClickLabel = "Switch to tab") { onSelectTab(tab.id) },
                    )
                    IconButton(onClick = { onRemoveFromGroup(tab.id) }) {
                        Icon(Icons.Outlined.FolderOff, contentDescription = "Remove ${tab.title} from group")
                    }
                }
            }
        }
    }
}

/** "Add to group": a new group, or one of the existing ones. */
@Composable
private fun AddToGroupDialog(
    groups: List<TabFolder>,
    onNewGroup: () -> Unit,
    onPick: (TabFolder) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to group") },
        text = {
            Column {
                DialogChoice(onClick = onNewGroup) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(ZenSpacing.m))
                    Text("New group")
                }
                groups.forEach { group ->
                    DialogChoice(onClick = { onPick(group) }) {
                        Box(
                            Modifier.size(20.dp).clip(CircleShape)
                                .background(GroupColor.fromStored(group.color).fill),
                        )
                        Spacer(Modifier.width(ZenSpacing.m))
                        Text(group.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun DialogChoice(onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ZenSize.touchTarget)
            .clip(RoundedCornerShape(ZenRadius.s))
            .clickable(onClick = onClick)
            .padding(horizontal = ZenSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** Name and colour of a group, for New tab group and Edit group. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupEditDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    initialColor: GroupColor,
    onConfirm: (String, GroupColor) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var color by rememberSaveable { mutableStateOf(initialColor) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(ZenSpacing.l)) {
                ZenTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = "Name",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(ZenSpacing.s),
                    verticalArrangement = Arrangement.spacedBy(ZenSpacing.s),
                ) {
                    GroupColor.entries.forEach { option ->
                        val chosen = option == color
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(option.fill)
                                .then(
                                    if (chosen) Modifier.selectionRing(MaterialTheme.colorScheme.onSurface, CircleShape, 3.dp)
                                    else Modifier
                                )
                                .selectable(selected = chosen, role = Role.RadioButton, onClick = { color = option })
                                .semantics { contentDescription = option.label },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (chosen) Icon(Icons.Default.Check, contentDescription = null, tint = GroupColor.OnFill)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onConfirm(name, color) }) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// -------------------------------------------------------------------------------------------------------------
// Tab avatar
// -------------------------------------------------------------------------------------------------------------

/** Initial-letter avatar with a colour derived from the site, so tabs are recognisable without fetching icons. */
@Composable
fun TabAvatar(tab: Tab, selected: Boolean, modifier: Modifier = Modifier) {
    LetterDisc(remember(tab.url, tab.title) { siteAvatar(tab.url, tab.title) }, modifier, selected)
}

/** The site's letter and its disc in both themes, worked out once per page instead of on every draw of a list. */
data class SiteAvatar(val letter: String, val dark: Color, val light: Color)

internal fun siteAvatar(url: String, title: String): SiteAvatar {
    val source = if (url == NEW_TAB_URL) title else avatarHost(displayHost(url)).ifEmpty { title }
    val hue = ((source.lowercase().hashCode().toLong() and 0xFFFFFFFFL) % 360).toInt()
    return SiteAvatar(
        letter = source.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "•",
        dark = discColor(hue, dark = true),
        light = discColor(hue, dark = false),
    )
}

/** Dark enough (or light enough) that the letter reads at 4.5:1 on every hue; yellow is the tightest. */
internal fun discColor(hue: Int, dark: Boolean): Color = Color.hsl(hue.toFloat(), 0.45f, if (dark) 0.30f else 0.86f)

internal fun discLetterColor(dark: Boolean): Color = if (dark) Color(0xFFF1EFF4) else Color(0xFF1B1B21)

@Composable
internal fun LetterDisc(avatar: SiteAvatar, modifier: Modifier = Modifier, selected: Boolean = false, letterSize: Dp = 13.dp) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    val background = if (selected) colors.primary else if (dark) avatar.dark else avatar.light
    val content = if (selected) colors.onPrimary else discLetterColor(dark)
    // Fixed size: the avatar is decorative and must not overflow at large font scales.
    val fontSize = with(LocalDensity.current) { letterSize.toSp() }
    Box(
        modifier = modifier
            .size(ZenSize.favicon)
            .clip(CircleShape)
            .background(background)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        // The line must follow the fixed letter size: the inherited one grows with the font scale and pushes the letter out.
        Text(avatar.letter, color = content, fontSize = fontSize, lineHeight = fontSize, fontWeight = FontWeight.SemiBold)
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

private val BOTTOM_BAR_SPACE = 96.dp
private val EMPTY_TOP_SPACE = 190.dp
private const val DROP_TIMEOUT_MS = 1_000L
