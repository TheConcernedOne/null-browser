@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package app.zen.browser.ui.main

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.zen.browser.model.Tab
import app.zen.browser.model.Workspace
import app.zen.browser.ui.theme.ZenRadius
import app.zen.browser.ui.theme.ZenSize
import app.zen.browser.ui.theme.ZenSpacing
import app.zen.browser.ui.theme.ZenTheme
import kotlin.math.roundToInt

/** Everything the tab list can ask the browser to do. */
class TabsPanelActions(
    val onSelectTab: (String) -> Unit,
    val onCloseTab: (String) -> Unit,
    val onNewTab: () -> Unit,
    val onMoveTab: (tabId: String, targetId: String) -> Unit,
    val onPin: (String, Boolean) -> Unit,
    val onDuplicate: (String) -> Unit,
    val onCopyLink: (String) -> Unit,
    val onMoveToWorkspace: (tabId: String, workspaceId: String) -> Unit,
    val onSelectWorkspace: (String) -> Unit,
    val onCreateWorkspace: (name: String, icon: String?) -> Unit,
    val onRenameWorkspace: (id: String, name: String, icon: String?) -> Unit,
    val onDeleteWorkspace: (String) -> Unit,
)

/**
 * The vertical tab list with its workspace switcher. Used as the drawer on compact screens and as the
 * persistent sidebar on wide ones.
 */
@Composable
fun TabsPanel(
    workspaces: List<Workspace>,
    currentWorkspaceId: String,
    tabs: List<Tab>,
    currentTabId: String?,
    actions: TabsPanelActions,
    modifier: Modifier = Modifier,
) {
    val pinned = tabs.filter { it.isPinned }
    val regular = tabs.filterNot { it.isPinned }
    var actionTab by remember { mutableStateOf<Tab?>(null) }
    var dialog by remember { mutableStateOf<WorkspaceDialog?>(null) }
    val drag = remember { DragState() }
    val motion = ZenTheme.motion

    // A drop keeps the dragged row where it was let go until Room delivers the new order, so nothing jumps.
    LaunchedEffect(tabs) { if (drag.committed) drag.reset() }

    Column(modifier.fillMaxHeight()) {
        WorkspaceHeader(
            workspaces = workspaces,
            currentWorkspaceId = currentWorkspaceId,
            onSelect = actions.onSelectWorkspace,
            onDialog = { dialog = it },
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = ZenSpacing.s, vertical = ZenSpacing.xs),
        ) {
            if (pinned.isNotEmpty()) {
                item(key = "label-pinned") { SectionLabel("Pinned") }
                itemsIndexed(pinned, key = { _, t -> t.id }) { index, tab ->
                    TabRow(
                        tab, tab.id == currentTabId, pinned, index, drag, actions,
                        onLongPress = { actionTab = tab },
                        modifier = Modifier.animateItem(fadeInSpec = motion.standard(), placementSpec = null, fadeOutSpec = motion.exit()),
                    )
                }
                item(key = "divider") { HorizontalDivider(Modifier.padding(vertical = ZenSpacing.s, horizontal = ZenSpacing.s)) }
            }
            itemsIndexed(regular, key = { _, t -> t.id }) { index, tab ->
                TabRow(
                    tab, tab.id == currentTabId, regular, index, drag, actions,
                    onLongPress = { actionTab = tab },
                    modifier = Modifier.animateItem(fadeInSpec = motion.standard(), placementSpec = null, fadeOutSpec = motion.exit()),
                )
            }
            if (tabs.isEmpty()) {
                item(key = "empty") {
                    Text(
                        "No tabs in this workspace.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(ZenSpacing.l),
                    )
                }
            }
        }
        FilledTonalButton(
            onClick = actions.onNewTab,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ZenSpacing.m, vertical = ZenSpacing.s)
                .heightIn(min = ZenSize.touchTarget),
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(ZenSize.iconSmall))
            Spacer(Modifier.size(ZenSpacing.s))
            Text("New tab")
        }
    }

    actionTab?.let { tab ->
        TabActionsSheet(
            tab = tab,
            otherWorkspaces = workspaces.filter { it.id != currentWorkspaceId },
            actions = actions,
            onDismiss = { actionTab = null },
        )
    }
    dialog?.let { d ->
        WorkspaceDialogs(d, workspaces.size, actions, onDismiss = { dialog = null })
    }
}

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

private class DragState {
    var id by mutableStateOf<String?>(null)
    var offset by mutableFloatStateOf(0f)
    var rowPx by mutableIntStateOf(1)
    var committed = false

    fun reset() {
        id = null
        offset = 0f
        committed = false
    }

    fun targetIndex(from: Int, size: Int): Int =
        (from + (offset / rowPx.coerceAtLeast(1)).roundToInt()).coerceIn(0, size - 1)
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(start = ZenSpacing.m, top = ZenSpacing.s, bottom = ZenSpacing.xs)
            .semantics { heading() },
    )
}

@Composable
private fun TabRow(
    tab: Tab,
    selected: Boolean,
    section: List<Tab>,
    index: Int,
    drag: DragState,
    actions: TabsPanelActions,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    var height by remember { mutableIntStateOf(0) }
    val currentSection by rememberUpdatedState(section)
    val dragging = drag.id == tab.id
    val from = if (drag.id == null) -1 else section.indexOfFirst { it.id == drag.id }
    val shift = when {
        dragging -> drag.offset
        from >= 0 -> {
            val to = drag.targetIndex(from, section.size)
            when (index) {
                in (from + 1)..to -> -drag.rowPx.toFloat()
                in to until from -> drag.rowPx.toFloat()
                else -> 0f
            }
        }
        else -> 0f
    }
    val title = tab.title.ifBlank { displayHost(tab.url) }
    val host = if (tab.url == NEW_TAB_URL) "New tab" else displayHost(tab.url)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { height = it.height }
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer { translationY = shift }
            .then(if (dragging) Modifier.shadow(6.dp, RoundedCornerShape(ZenRadius.m)) else Modifier)
            .heightIn(min = ZenSize.tabRow)
            .clip(RoundedCornerShape(ZenRadius.m))
            .background(
                when {
                    dragging -> colors.surfaceContainerHighest
                    selected -> colors.secondaryContainer
                    else -> Color.Transparent
                }
            )
            .semantics { this.selected = selected }
            .combinedClickable(
                role = Role.Tab,
                onClickLabel = "Switch to tab",
                onLongClickLabel = "Tab actions",
                onClick = { actions.onSelectTab(tab.id) },
                onLongClick = onLongPress,
            )
            .padding(start = ZenSpacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TabAvatar(tab, selected = false)
        Spacer(Modifier.size(ZenSpacing.m))
        Column(Modifier.weight(1f).padding(vertical = ZenSpacing.s)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (selected) colors.onSecondaryContainer else colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                host,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // Drag to reorder within the section; TalkBack gets "Move up" / "Move down" actions instead.
        Box(
            modifier = Modifier
                .size(ZenSize.touchTarget)
                .semantics {
                    contentDescription = "Reorder ${tab.title}"
                    customActions = buildList {
                        if (index > 0) add(CustomAccessibilityAction("Move up") { actions.onMoveTab(tab.id, section[index - 1].id); true })
                        if (index < section.lastIndex) add(CustomAccessibilityAction("Move down") { actions.onMoveTab(tab.id, section[index + 1].id); true })
                    }
                }
                .pointerInput(tab.id) {
                    detectDragGestures(
                        onDragStart = {
                            drag.id = tab.id
                            drag.offset = 0f
                            drag.rowPx = height
                            drag.committed = false
                        },
                        onDragEnd = {
                            val list = currentSection
                            val start = list.indexOfFirst { it.id == tab.id }
                            val to = if (start >= 0) drag.targetIndex(start, list.size) else -1
                            if (start >= 0 && to != start) {
                                drag.committed = true
                                actions.onMoveTab(tab.id, list[to].id)
                            } else {
                                drag.reset()
                            }
                        },
                        onDragCancel = { drag.reset() },
                    ) { change, amount ->
                        change.consume()
                        drag.offset += amount.y
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.DragIndicator, contentDescription = null, tint = colors.onSurfaceVariant)
        }
        if (tab.isPinned) {
            // Pinned tabs have no close button, so they can't be closed by a stray tap; use the actions sheet.
            Box(Modifier.size(ZenSize.touchTarget), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = colors.onSurfaceVariant, modifier = Modifier.size(ZenSize.iconSmall))
            }
        } else {
            IconButton(onClick = { actions.onCloseTab(tab.id) }) {
                Icon(Icons.Default.Close, contentDescription = "Close ${tab.title}")
            }
        }
    }
}

@Composable
private fun WorkspaceHeader(
    workspaces: List<Workspace>,
    currentWorkspaceId: String,
    onSelect: (String) -> Unit,
    onDialog: (WorkspaceDialog) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val current = workspaces.firstOrNull { it.id == currentWorkspaceId }
    var menuOpen by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().padding(horizontal = ZenSpacing.m, vertical = ZenSpacing.s)) {
        Surface(
            onClick = { menuOpen = true },
            shape = RoundedCornerShape(ZenRadius.pill),
            color = colors.surfaceContainerHigh,
            modifier = Modifier
                .heightIn(min = ZenSize.touchTarget)
                .semantics { contentDescription = "Workspace: ${current?.name ?: "none"}. Switch workspace" },
        ) {
            Row(
                modifier = Modifier.padding(start = ZenSpacing.l, end = ZenSpacing.s),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ZenSpacing.s),
            ) {
                current?.icon?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
                Text(
                    current?.name ?: "Workspace",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
            }
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            workspaces.forEach { ws ->
                DropdownMenuItem(
                    text = { Text(listOfNotNull(ws.icon, ws.name).joinToString("  "), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    trailingIcon = if (ws.id == currentWorkspaceId) {
                        { Icon(Icons.Default.Check, contentDescription = "Current") }
                    } else null,
                    onClick = {
                        menuOpen = false
                        onSelect(ws.id)
                    },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("New workspace") },
                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                onClick = { menuOpen = false; onDialog(WorkspaceDialog.Create) },
            )
            current?.let { ws ->
                DropdownMenuItem(
                    text = { Text("Rename workspace") },
                    leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                    onClick = { menuOpen = false; onDialog(WorkspaceDialog.Rename(ws)) },
                )
                DropdownMenuItem(
                    text = { Text("Delete workspace") },
                    leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                    enabled = workspaces.size > 1,
                    onClick = { menuOpen = false; onDialog(WorkspaceDialog.Delete(ws)) },
                )
            }
        }
    }
}

private sealed interface WorkspaceDialog {
    data object Create : WorkspaceDialog
    data class Rename(val workspace: Workspace) : WorkspaceDialog
    data class Delete(val workspace: Workspace) : WorkspaceDialog
}

@Composable
private fun WorkspaceDialogs(dialog: WorkspaceDialog, workspaceCount: Int, actions: TabsPanelActions, onDismiss: () -> Unit) {
    when (dialog) {
        WorkspaceDialog.Create -> WorkspaceEditDialog(
            title = "New workspace",
            confirmLabel = "Create",
            initialName = "",
            initialIcon = "",
            onConfirm = { name, icon -> actions.onCreateWorkspace(name, icon); onDismiss() },
            onDismiss = onDismiss,
        )
        is WorkspaceDialog.Rename -> WorkspaceEditDialog(
            title = "Rename workspace",
            confirmLabel = "Save",
            initialName = dialog.workspace.name,
            initialIcon = dialog.workspace.icon.orEmpty(),
            onConfirm = { name, icon -> actions.onRenameWorkspace(dialog.workspace.id, name, icon); onDismiss() },
            onDismiss = onDismiss,
        )
        is WorkspaceDialog.Delete -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Delete “${dialog.workspace.name}”?") },
            text = { Text("All of its tabs will be closed. This can't be undone.") },
            confirmButton = {
                TextButton(
                    enabled = workspaceCount > 1,
                    onClick = { actions.onDeleteWorkspace(dialog.workspace.id); onDismiss() },
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        )
    }
}

@Composable
private fun WorkspaceEditDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    initialIcon: String,
    onConfirm: (String, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var icon by remember { mutableStateOf(initialIcon) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(ZenSpacing.m)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("Name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                OutlinedTextField(
                    value = icon,
                    onValueChange = { icon = it.take(8) },
                    label = { Text("Emoji (optional)") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onConfirm(name, icon.ifBlank { null }) }) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun TabActionsSheet(
    tab: Tab,
    otherWorkspaces: List<Workspace>,
    actions: TabsPanelActions,
    onDismiss: () -> Unit,
) {
    val hasPage = tab.url != NEW_TAB_URL
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            tab.title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = ZenSpacing.xl, vertical = ZenSpacing.s),
        )
        SheetItem(Icons.Outlined.PushPin, if (tab.isPinned) "Unpin tab" else "Pin tab") {
            onDismiss(); actions.onPin(tab.id, !tab.isPinned)
        }
        SheetItem(Icons.Outlined.ContentCopy, "Duplicate tab") { onDismiss(); actions.onDuplicate(tab.id) }
        if (hasPage) SheetItem(Icons.Outlined.Link, "Copy link") { onDismiss(); actions.onCopyLink(tab.url) }
        if (otherWorkspaces.isNotEmpty()) {
            SectionLabel("Move to workspace")
            otherWorkspaces.forEach { ws ->
                SheetItem(Icons.AutoMirrored.Outlined.DriveFileMove, listOfNotNull(ws.icon, ws.name).joinToString("  ")) {
                    onDismiss(); actions.onMoveToWorkspace(tab.id, ws.id)
                }
            }
        }
        HorizontalDivider(Modifier.padding(vertical = ZenSpacing.xs))
        SheetItem(Icons.Default.Close, "Close tab") { onDismiss(); actions.onCloseTab(tab.id) }
        Spacer(Modifier.height(ZenSpacing.s))
        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
    }
}

@Composable
private fun SheetItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ZenSize.touchTarget + ZenSpacing.s)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = ZenSpacing.xl),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.size(ZenSpacing.l))
        Text(label, style = MaterialTheme.typography.bodyLarge)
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
