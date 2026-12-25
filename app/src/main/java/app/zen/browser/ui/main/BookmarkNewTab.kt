/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package app.zen.browser.ui.main

import android.content.Context
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.zen.browser.R
import app.zen.browser.model.Bookmark
import app.zen.browser.model.BookmarkFolder
import app.zen.browser.model.Tab
import app.zen.browser.ui.theme.ZenBottomSheet
import app.zen.browser.ui.theme.ZenButton
import app.zen.browser.ui.theme.ZenSize
import app.zen.browser.ui.theme.ZenSpacing
import app.zen.browser.ui.theme.ZenTextField
import kotlinx.coroutines.launch

/** What the new tab shows: [folderName] null is the single "Bookmarks" row, otherwise the header and its [rows]. */
data class NewTabBookmarksData(val folderName: String?, val rows: List<Bookmark>)

/**
 * Null with no bookmarks at all. A chosen folder that is gone or empty falls back to the single row, so deleting the
 * folder shown here needs no clean-up. [all] is newest first.
 */
internal fun newTabBookmarks(all: List<Bookmark>, folders: List<BookmarkFolder>, chosenId: String, maxRows: Int = 4): NewTabBookmarksData? {
    if (all.isEmpty()) return null
    val folder = folders.firstOrNull { it.id == chosenId }
    val rows = if (folder == null) emptyList() else all.filter { it.folderId == folder.id }.take(maxRows)
    return if (rows.isEmpty()) NewTabBookmarksData(null, emptyList()) else NewTabBookmarksData(folder!!.name, rows)
}

/** The first screen of a 360 x 760dp phone: with Essentials 1 recent tab and 2 bookmarks, without 2 and 4; from 130% text, 2 each. */
internal fun newTabBookmarkRows(hasEssentials: Boolean, fontScale: Float): Int = if (fontScale >= 1.3f || hasEssentials) 2 else 4
internal fun newTabRecentRows(hasEssentials: Boolean, fontScale: Float): Int = if (fontScale >= 1.3f || !hasEssentials) 2 else 1

internal fun bookmarkMessage(context: Context, event: BrowserEvent.BookmarkChanged): String = when (event.kind) {
    BrowserEvent.BookmarkChanged.Kind.Saved ->
        context.getString(R.string.bookmark_saved_to, event.folderName ?: context.getString(R.string.bookmark_top_level))
    BrowserEvent.BookmarkChanged.Kind.Moved ->
        context.getString(R.string.bookmark_moved_to, event.folderName ?: context.getString(R.string.bookmark_top_level))
    BrowserEvent.BookmarkChanged.Kind.Removed -> context.getString(R.string.bookmark_removed)
}

@Composable
internal fun NewTabBookmarkBlock(
    data: NewTabBookmarksData,
    rowCap: Int,
    onOpen: (String) -> Unit,
    onAll: () -> Unit,
    onMenu: (Bookmark) -> Unit,
) {
    if (data.folderName == null) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = ZenSize.tabRow).combinedClickable(role = Role.Button, onClick = onAll)
                .padding(vertical = ZenSpacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(ZenSize.favicon), Alignment.Center) { Icon(Icons.Outlined.StarBorder, null, Modifier.size(ZenSize.icon)) }
            Spacer(Modifier.size(ZenSpacing.m))
            Text(stringResource(R.string.bookmark_top_level), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    SectionHeader(data.folderName, Modifier.padding(top = ZenSpacing.m), bottomSpace = 0.dp) {
        TextButton(onAll, Modifier.heightIn(min = ZenSize.touchTarget)) { Text(stringResource(R.string.bookmark_all)) }
    }
    data.rows.take(rowCap).forEach { BookmarkRow(it, onOpen = { onOpen(it.url) }, onMenu = { onMenu(it) }) }
}

/** Letter, title and host, as [TabRow]. Long-press opens the actions. */
@Composable
private fun BookmarkRow(bookmark: Bookmark, onOpen: () -> Unit, onMenu: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = ZenSize.tabRow)
            .combinedClickable(role = Role.Button, onClickLabel = stringResource(R.string.bookmark_row_action),
                onLongClickLabel = stringResource(R.string.bookmark_move_to_folder), onLongClick = onMenu, onClick = onOpen)
            .padding(vertical = ZenSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LetterDisc(remember(bookmark.url, bookmark.title) { siteAvatar(bookmark.url, bookmark.title) })
        Spacer(Modifier.size(ZenSpacing.m))
        Column(Modifier.weight(1f)) {
            Text(bookmark.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(displayHost(bookmark.url), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Long-press on a new-tab bookmark: the same four actions as the Bookmarks screen. */
@Composable
internal fun BookmarkRowMenu(
    bookmark: Bookmark,
    folders: List<BookmarkFolder>,
    onOpenNewTab: () -> Unit,
    onCopy: () -> Unit,
    onMove: (String?) -> Unit,
    onCreateFolder: suspend (String) -> BookmarkFolder?,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var moving by remember { mutableStateOf(false) }
    ZenBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = ZenSpacing.l)) {
            if (moving) {
                FolderPicker(folders, setOf(bookmark.folderId), onCreateFolder, onPick = onMove)
            } else {
                SheetRow(Icons.Outlined.OpenInNew, stringResource(R.string.bookmark_open_new_tab)) { onDismiss(); onOpenNewTab() }
                SheetRow(Icons.Outlined.ContentCopy, stringResource(R.string.bookmark_copy_link)) { onDismiss(); onCopy() }
                SheetRow(Icons.Outlined.Folder, stringResource(R.string.bookmark_move_to_folder)) { moving = true }
                SheetRow(Icons.Outlined.Delete, stringResource(R.string.bookmark_delete)) { onDismiss(); onDelete() }
            }
        }
    }
}

/** Android writes the saved state to disk: a private or locked page never goes in. [isLocked] is asked at every save. */
internal fun mayKeepBookmark(event: BrowserEvent.BookmarkChanged, isLocked: (Tab) -> Boolean): Boolean =
    !event.isPrivate && event.tab?.let(isLocked) != true

/** Saves the open bookmark sheet's request. One that may not be kept is dropped (null), so restoring never shows it. */
internal fun bookmarkChangedSaver(isLocked: (Tab) -> Boolean): Saver<BrowserEvent.BookmarkChanged?, Any> = Saver(
    save = { event ->
        event?.takeIf { mayKeepBookmark(it, isLocked) }?.let {
            listOf(it.bookmark.url, it.bookmark.title, it.bookmark.createdAt, it.bookmark.folderId, it.kind.name, it.folderName)
        } ?: emptyList<Any?>()
    },
    restore = { saved ->
        val l = saved as List<*>
        if (l.isEmpty()) null else BrowserEvent.BookmarkChanged(
            Bookmark(l[0] as String, l[1] as String, l[2] as Long, l[3] as String?),
            BrowserEvent.BookmarkChanged.Kind.valueOf(l[4] as String), l[5] as String?,
        )
    },
)

/** For what is typed in the sheet: saved only while [keep] says so. */
@Suppress("UNCHECKED_CAST")
internal fun <T> savedWhile(keep: () -> Boolean): Saver<T, Any> = Saver(
    save = { value -> value.takeIf { keep() } },
    restore = { saved -> saved as T },
)

/** Opened by Change on the "Saved to" message. Done, or dismissing the sheet, keeps the edits. [keep]: see [mayKeepBookmark]. */
@Composable
internal fun BookmarkSheet(
    bookmark: Bookmark,
    folders: List<BookmarkFolder>,
    keep: () -> Boolean,
    onDone: (title: String, folderId: String?) -> Unit,
    onCreateFolder: suspend (String) -> BookmarkFolder?,
    onRemove: () -> Unit,
) {
    var title by rememberSaveable(stateSaver = savedWhile<String>(keep)) { mutableStateOf(bookmark.title) }
    var folderId by rememberSaveable(stateSaver = savedWhile<String?>(keep)) { mutableStateOf(bookmark.folderId) }
    ZenBottomSheet(onDismissRequest = { onDone(title, folderId) }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = ZenSpacing.l).padding(bottom = ZenSpacing.l)) {
            ZenTextField(title, { title = it }, Modifier.fillMaxWidth(), label = stringResource(R.string.bookmark_title_label))
            SectionHeader(stringResource(R.string.bookmark_folder_heading), Modifier.padding(top = ZenSpacing.m))
            FolderPicker(folders, setOf(folderId), onCreateFolder, sidePadding = 0) { folderId = it }
            Row(Modifier.fillMaxWidth().padding(top = ZenSpacing.m), Arrangement.spacedBy(ZenSpacing.s)) {
                ZenButton(onRemove, Modifier.weight(1f)) { Text(stringResource(R.string.bookmark_remove), color = MaterialTheme.colorScheme.error) }
                ZenButton({ onDone(title, folderId) }, Modifier.weight(1f), main = true) { Text(stringResource(R.string.bookmark_done)) }
            }
        }
    }
}

/** Where these bookmarks are now, for [FolderPicker]; a folder that no longer exists reads as the top level (null). */
internal fun currentFolders(bookmarks: List<Bookmark>, folders: List<BookmarkFolder>): Set<String?> {
    val known = folders.map { it.id }.toSet()
    return bookmarks.map { b -> b.folderId?.takeIf { it in known } }.toSet()
}

/** The one folder picker (sheet, long-press menu, Bookmarks screen). The caller scrolls it. Top level, each folder with a check on its current ones, and New folder (a name field in place; creating it picks it). */
@Composable
internal fun FolderPicker(
    folders: List<BookmarkFolder>,
    /** Where the chosen bookmarks are now (null is the top level); every one of these rows is marked. */
    current: Set<String?>,
    onCreateFolder: suspend (String) -> BookmarkFolder?,
    sidePadding: Int = 16,
    onPick: (String?) -> Unit,
) {
    var creating by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var refused by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    if (creating) {
        Column(Modifier.padding(horizontal = sidePadding.dp), verticalArrangement = Arrangement.spacedBy(ZenSpacing.s)) {
            ZenTextField(name, { name = it; refused = false }, Modifier.fillMaxWidth(), label = stringResource(R.string.bookmark_folder_name),
                isError = refused, supportingText = if (refused) ({ Text(stringResource(R.string.bookmark_folder_name_refused)) }) else null)
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(ZenSpacing.s)) {
                ZenButton({ creating = false; refused = false }, Modifier.weight(1f)) { Text(stringResource(R.string.bookmark_cancel)) }
                ZenButton({
                    scope.launch {
                        val folder = onCreateFolder(name)
                        if (folder == null) refused = true else { creating = false; name = ""; onPick(folder.id) }
                    }
                }, Modifier.weight(1f), main = true, enabled = name.isNotBlank()) { Text(stringResource(R.string.bookmark_create)) }
            }
        }
        return
    }
    PickRow(Icons.Outlined.StarBorder, stringResource(R.string.bookmark_top_level), null in current, sidePadding) { onPick(null) }
    folders.forEach { PickRow(Icons.Outlined.Folder, it.name, it.id in current, sidePadding) { onPick(it.id) } }
    PickRow(Icons.Outlined.CreateNewFolder, stringResource(R.string.bookmark_new_folder), false, sidePadding) { creating = true }
}

@Composable
private fun PickRow(icon: ImageVector, label: String, selected: Boolean, sidePadding: Int, onClick: () -> Unit) {
    val picked = stringResource(R.string.bookmark_selected)
    Row(
        Modifier.fillMaxWidth().heightIn(min = ZenSize.touchTarget)
            .combinedClickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { this.selected = selected; if (selected) contentDescription = "$label, $picked" }
            .padding(horizontal = sidePadding.dp, vertical = ZenSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.size(ZenSpacing.m))
        Text(label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
        if (selected) Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun SheetRow(icon: ImageVector, label: String, onClick: () -> Unit) = PickRow(icon, label, false, 16, onClick)
