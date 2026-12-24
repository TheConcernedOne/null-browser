/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.bookmarks

import app.zen.browser.db.FolderCount
import app.zen.browser.model.Bookmark
import app.zen.browser.model.BookmarkFolder

/** A folder with the number of bookmarks in it. */
data class FolderRow(val folder: BookmarkFolder, val count: Int)

/** A bookmark in the list; [folderName] is set only on search results, where it shows after the title. */
data class BookmarkEntry(val bookmark: Bookmark, val folderName: String? = null)

/** Folders in their saved order with their counts (from one grouped query); a folder with no bookmarks counts 0. */
fun folderRows(folders: List<BookmarkFolder>, counts: List<FolderCount>): List<FolderRow> {
    val byId = counts.associate { it.folderId to it.count }
    return folders.map { FolderRow(it, byId[it.id] ?: 0) }
}

/** TalkBack text for a folder row: "Reading, folder, 4 bookmarks". */
fun folderDescription(row: FolderRow): String =
    "${row.folder.name}, folder, ${row.count} ${if (row.count == 1) "bookmark" else "bookmarks"}"

/** The delete dialog's one line, "Its 4 bookmarks move to Bookmarks."; null for an empty folder (no dialog). */
fun deleteFolderLine(count: Int): String? = when (count) {
    0 -> null
    1 -> "Its 1 bookmark moves to Bookmarks."
    else -> "Its $count bookmarks move to Bookmarks."
}
