/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

@file:OptIn(ExperimentalMaterial3Api::class)

package app.zen.browser.ui.bookmarks

import app.zen.browser.ui.theme.ZenSnackbarHost
import app.zen.browser.ui.theme.ZenMenu
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import app.zen.browser.R
import app.zen.browser.ui.theme.ZenSwitch
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.zen.browser.model.Bookmark
import app.zen.browser.model.BookmarkFolder
import app.zen.browser.ui.history.HistoryActivity
import app.zen.browser.ui.main.PageCardInset
import app.zen.browser.ui.main.PageCardRadius
import app.zen.browser.ui.main.displayHost
import app.zen.browser.ui.main.zenGround
import app.zen.browser.ui.theme.InfoButton
import app.zen.browser.ui.theme.SectionLabel
import app.zen.browser.ui.theme.ZenBottomSheet
import app.zen.browser.ui.theme.ZenButton
import app.zen.browser.ui.theme.ZenSize
import app.zen.browser.ui.theme.ZenSpacing
import app.zen.browser.ui.theme.ZenTextField
import app.zen.browser.ui.theme.ZenTheme
import app.zen.browser.ui.theme.zenCard
import app.zen.browser.ui.theme.zenRaised
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class BookmarksActivity : ComponentActivity() {
    companion object {
        const val EXTRA_NEW_TAB = "bookmark_new_tab"
    }

    private val viewModel: BookmarksViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ZenTheme {
                BookmarksScreen(viewModel, onClose = ::finish, onOpen = { url, newTab ->
                    setResult(Activity.RESULT_OK, Intent()
                        .putExtra(HistoryActivity.EXTRA_URL, url)
                        .putExtra(EXTRA_NEW_TAB, newTab))
                    finish()
                })
            }
        }
    }
}

/** What the name sheet is for: a new folder (optionally filing [bookmark] in it) or renaming one. */
private sealed interface NameTarget {
    data class New(val bookmark: Bookmark? = null) : NameTarget
    data class Rename(val folder: BookmarkFolder) : NameTarget
}

@Composable
private fun BookmarksScreen(viewModel: BookmarksViewModel, onClose: () -> Unit, onOpen: (String, Boolean) -> Unit) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val openRow by viewModel.openFolder.collectAsStateWithLifecycle()
    val newTabFolder by viewModel.newTabFolder.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val view = LocalView.current
    var nameTarget by remember { mutableStateOf<NameTarget?>(null) }
    var moving by remember { mutableStateOf<Bookmark?>(null) }
    var deleting by remember { mutableStateOf<FolderRow?>(null) }
    var folderMenu by remember { mutableStateOf(false) }
    // Searching looks through every folder, so the open folder only shows while the search is empty.
    val inFolder = openRow?.takeIf { query.isBlank() }

    fun say(message: String, action: String? = null, onAction: suspend () -> Unit = {}) = scope.launch {
        snackbar.currentSnackbarData?.dismiss()
        if (snackbar.showSnackbar(message, action, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) onAction()
    }
    fun moveTo(bookmark: Bookmark, folder: BookmarkFolder?) = scope.launch {
        if (viewModel.moveBookmark(bookmark, folder?.id)) say("Moved to ${folder?.name ?: "Bookmarks"}", "Undo") { viewModel.undoMove(bookmark) }
    }
    fun deleteFolder(row: FolderRow, withBookmarks: Boolean) = scope.launch {
        val undo = viewModel.deleteFolder(row.folder, withBookmarks)
        say("Deleted \u201C${row.folder.name}\u201D", "Undo") { undo() }
    }

    BackHandler(enabled = inFolder != null) { viewModel.openFolder(null) }

    Scaffold(
        modifier = Modifier.zenGround(),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        snackbarHost = { ZenSnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(inFolder?.folder?.name ?: "Bookmarks", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(onClick = { if (inFolder != null) viewModel.openFolder(null) else onClose() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (inFolder == null) {
                        IconButton(onClick = { nameTarget = NameTarget.New() }) {
                            Icon(Icons.Outlined.CreateNewFolder, contentDescription = "New folder")
                        }
                    } else Box {
                        IconButton(onClick = { folderMenu = true }) { Icon(Icons.Default.MoreVert, contentDescription = "Folder actions") }
                        ZenMenu(expanded = folderMenu, onDismissRequest = { folderMenu = false }) {
                            val index = folders.indexOfFirst { it.folder.id == inFolder.folder.id }
                            DropdownMenuItem(text = { Text("Rename") }, onClick = { folderMenu = false; nameTarget = NameTarget.Rename(inFolder.folder) })
                            val onNewTab = newTabFolder == inFolder.folder.id
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.bookmark_show_on_new_tab)) },
                                trailingIcon = { ZenSwitch(checked = onNewTab) },
                                modifier = Modifier.semantics { toggleableState = ToggleableState(onNewTab) },
                                onClick = { viewModel.showOnNewTab(inFolder.folder.id, !onNewTab) },
                            )
                            DropdownMenuItem(text = { Text("Move earlier") }, enabled = index > 0, onClick = {
                                folderMenu = false
                                scope.launch { viewModel.moveFolder(inFolder.folder.id, -1)?.let { view.announceForAccessibility("Moved to $it of ${folders.size}") } }
                            })
                            DropdownMenuItem(text = { Text("Move later") }, enabled = index in 0 until folders.size - 1, onClick = {
                                folderMenu = false
                                scope.launch { viewModel.moveFolder(inFolder.folder.id, 1)?.let { view.announceForAccessibility("Moved to $it of ${folders.size}") } }
                            })
                            DropdownMenuItem(text = { Text("Delete folder") }, onClick = {
                                folderMenu = false
                                if (inFolder.count == 0) deleteFolder(inFolder, false) else deleting = inFolder
                            })
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding)
                .padding(start = PageCardInset, end = PageCardInset, bottom = PageCardInset)
                .clip(RoundedCornerShape(PageCardRadius))
                .zenCard(RoundedCornerShape(PageCardRadius)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ZenTextField(
                value = query,
                onValueChange = viewModel::search,
                label = "Search bookmarks",
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(ZenSpacing.l),
            )
            val showFolders = inFolder == null && query.isBlank()
            if (entries.isEmpty() && !(showFolders && folders.isNotEmpty())) {
                Box(Modifier.fillMaxWidth().weight(1f).padding(ZenSpacing.l), contentAlignment = Alignment.Center) {
                    if (query.isNotBlank()) {
                        Text("No matches", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else EmptyState(if (inFolder != null) "No bookmarks here" else "No bookmarks yet")
                }
            } else {
                LazyColumn(
                    modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(bottom = ZenSpacing.l),
                ) {
                    if (showFolders) {
                        items(folders, key = { "folder-" + it.folder.id }) { row -> FolderListRow(row) { viewModel.openFolder(row.folder.id) } }
                        if (folders.isNotEmpty() && entries.isNotEmpty()) item(key = "heading") {
                            SectionLabel("Bookmarks", Modifier.padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.s))
                        }
                    }
                    items(entries, key = { it.bookmark.url }) { entry ->
                        val bookmark = entry.bookmark
                        BookmarkRow(entry,
                            onOpen = { onOpen(bookmark.url, it) },
                            onCopy = {
                                context.getSystemService(ClipboardManager::class.java)
                                    ?.setPrimaryClip(ClipData.newPlainText("Link", bookmark.url))
                                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) say("Link copied")
                            },
                            onMove = { moving = bookmark },
                            onDelete = {
                                scope.launch {
                                    viewModel.delete(bookmark)
                                    say("Bookmark removed", "Undo") { viewModel.restore(bookmark) }
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    nameTarget?.let { target ->
        val rename = target as? NameTarget.Rename
        FolderNameSheet(
            title = if (rename != null) "Rename folder" else "New folder",
            initial = rename?.folder?.name.orEmpty(),
            confirmLabel = if (rename != null) "Save" else "Create",
            problem = { viewModel.nameProblem(it, rename?.folder?.id) },
            onDismiss = { nameTarget = null },
            onConfirm = { name ->
                nameTarget = null
                scope.launch {
                    if (rename != null) viewModel.renameFolder(rename.folder.id, name)
                    else viewModel.createFolder(name)?.let { created -> (target as NameTarget.New).bookmark?.let { moveTo(it, created) } }
                }
            },
        )
    }

    moving?.let { bookmark ->
        MoveSheet(bookmark, folders.map { it.folder },
            onPick = { moving = null; moveTo(bookmark, it) },
            onNew = { moving = null; nameTarget = NameTarget.New(bookmark) },
            onDismiss = { moving = null })
    }

    deleting?.let { row ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete \u201C${row.folder.name}\u201D?") },
            text = { Text(deleteFolderLine(row.count).orEmpty()) },
            confirmButton = {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ZenSpacing.s)) {
                    ZenButton({ deleting = null; deleteFolder(row, false) }, Modifier.fillMaxWidth(), main = true) { Text("Delete folder") }
                    TextButton({ deleting = null; deleteFolder(row, true) }, Modifier.fillMaxWidth().heightIn(min = ZenSize.touchTarget)) {
                        Text("Delete folder and bookmarks", color = MaterialTheme.colorScheme.error)
                    }
                    TextButton({ deleting = null }, Modifier.fillMaxWidth().heightIn(min = ZenSize.touchTarget)) { Text("Cancel") }
                }
            },
        )
    }
}

/** A raised star tile and one title; the (i) says how to save a page. */
@Composable
private fun EmptyState(title: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp).zenRaised(RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        Row(Modifier.padding(top = ZenSpacing.m), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            InfoButton("Open the page menu and tap the star to save a page.", "saving bookmarks")
        }
    }
}

@Composable
private fun FolderListRow(row: FolderRow, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = ZenSize.tabRow)
            .semantics(mergeDescendants = true) { contentDescription = folderDescription(row) }
            .clickable(onClick = onClick)
            .padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(row.folder.name, Modifier.weight(1f).padding(start = ZenSpacing.m), style = MaterialTheme.typography.bodyLarge,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(row.count.toString(), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun BookmarkRow(entry: BookmarkEntry, onOpen: (Boolean) -> Unit, onCopy: () -> Unit, onMove: () -> Unit, onDelete: () -> Unit) {
    val bookmark = entry.bookmark
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = ZenSize.touchTarget)
            .combinedClickable(onClick = { onOpen(false) }, onLongClick = { menuOpen = true }, onLongClickLabel = "Bookmark actions")
            .padding(start = ZenSpacing.l, end = ZenSpacing.xs, top = ZenSpacing.s, bottom = ZenSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(start = ZenSpacing.m)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(bookmark.title.ifBlank { displayHost(bookmark.url) }, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                entry.folderName?.let {
                    Text(it, Modifier.padding(start = ZenSpacing.s), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Text(bookmark.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = "Bookmark actions")
            }
            ZenMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(text = { Text("Open in new tab") }, onClick = { menuOpen = false; onOpen(true) })
                DropdownMenuItem(text = { Text("Copy link") }, onClick = { menuOpen = false; onCopy() })
                DropdownMenuItem(text = { Text("Move to folder") }, onClick = { menuOpen = false; onMove() })
                DropdownMenuItem(text = { Text("Delete") }, onClick = { menuOpen = false; onDelete() })
            }
        }
    }
}

@Composable
private fun FolderNameSheet(
    title: String, initial: String, confirmLabel: String,
    problem: (String) -> String?, onDismiss: () -> Unit, onConfirm: (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial) }
    val error = problem(name)
    ZenBottomSheet(onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = ZenSpacing.l).padding(bottom = ZenSpacing.xl), verticalArrangement = Arrangement.spacedBy(ZenSpacing.m)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            ZenTextField(
                value = name,
                onValueChange = { name = it.take(BookmarkFolder.MAX_NAME) },
                modifier = Modifier.fillMaxWidth(),
                label = "Folder name",
                isError = error != null,
                supportingText = error?.let { { Text(it) } },
            )
            ZenButton({ onConfirm(name) }, Modifier.fillMaxWidth(), main = true, enabled = name.isNotBlank() && error == null) { Text(confirmLabel) }
        }
    }
}

@Composable
private fun MoveSheet(
    bookmark: Bookmark, folders: List<BookmarkFolder>,
    onPick: (BookmarkFolder?) -> Unit, onNew: () -> Unit, onDismiss: () -> Unit,
) {
    // A folder that no longer exists (after a restore) means the bookmark shows at the top level.
    val current = folders.firstOrNull { it.id == bookmark.folderId }
    ZenBottomSheet(onDismiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = ZenSpacing.xl)) {
            Text("Move to folder", Modifier.padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.s), style = MaterialTheme.typography.titleMedium)
            MoveRow(Icons.Default.Star, "Bookmarks", current == null) { onPick(null) }
            folders.forEach { MoveRow(Icons.Outlined.Folder, it.name, it.id == current?.id) { onPick(it) } }
            MoveRow(Icons.Outlined.CreateNewFolder, "New folder", false, onNew)
        }
    }
}

@Composable
private fun MoveRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = ZenSize.touchTarget)
            .semantics(mergeDescendants = true) { contentDescription = if (selected) "$label, selected" else label }
            .clickable(onClick = onClick)
            .padding(horizontal = ZenSpacing.l, vertical = ZenSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(label, Modifier.weight(1f).padding(start = ZenSpacing.m), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    }
}
