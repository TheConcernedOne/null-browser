/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.bookmarks

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.asFlow
import androidx.lifecycle.viewModelScope
import app.zen.browser.db.ZenDatabase
import app.zen.browser.model.Bookmark
import app.zen.browser.model.BookmarkFolder
import app.zen.browser.prefs.PreferencesRepository
import app.zen.browser.prefs.observeNewTabFolder
import app.zen.browser.prefs.setNewTabFolder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BookmarksViewModel @Inject constructor(
    application: Application,
    private val savedStateHandle: SavedStateHandle,
    private val prefs: PreferencesRepository,
) : AndroidViewModel(application) {
    private val dao = ZenDatabase.getInstance(application).bookmarkDao()
    val query = savedStateHandle.getStateFlow("query", "")
    /** The open folder's id; kept in the saved state so rotation keeps it. */
    private val openFolderId = savedStateHandle.getStateFlow<String?>("folder", null)

    val folders = combine(dao.observeFolders(), dao.observeFolderCounts(), ::folderRows)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The open folder, or null for the main list (also when the folder was deleted meanwhile). */
    val openFolder = combine(openFolderId, folders) { id, rows -> rows.firstOrNull { it.folder.id == id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Search ignores the open folder and looks through all of them. */
    val entries = combine(query, openFolderId) { text, folder -> text to folder }.flatMapLatest { (text, folder) ->
        when {
            text.isNotBlank() -> dao.searchWithFolder(text.trim()).map { hits -> hits.map { BookmarkEntry(it.bookmark, it.folderName) } }
            folder != null -> dao.observeInFolder(folder).map { list -> list.map { BookmarkEntry(it) } }
            else -> dao.observeTopLevel().map { list -> list.map { BookmarkEntry(it) } }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The folder whose bookmarks show on the new tab; "" is none. */
    val newTabFolder = prefs.observeNewTabFolder().asFlow().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")
    fun showOnNewTab(folderId: String, show: Boolean) { viewModelScope.launch { prefs.setNewTabFolder(folderId.takeIf { show }) } }

    fun search(text: String) { savedStateHandle["query"] = text }
    fun openFolder(id: String?) { savedStateHandle["folder"] = id }
    suspend fun delete(bookmark: Bookmark) = dao.delete(bookmark.url)
    suspend fun restore(bookmark: Bookmark) = dao.add(bookmark)

    /** The new folder, or null when the name is refused (blank, duplicate, too long, or 50 folders). */
    suspend fun createFolder(name: String): BookmarkFolder? = dao.createFolder(name, System.currentTimeMillis())
    suspend fun renameFolder(id: String, name: String): Boolean = dao.renameFolder(id, name)
    /** The folder's new 1-based position for the TalkBack announcement, or null if it cannot move. */
    suspend fun moveFolder(id: String, step: Int): Int? = dao.moveFolder(id, step)
    /** One line for the name field, or null when the name is fine (or blank: the button is disabled then). */
    fun nameProblem(name: String, exceptId: String? = null): String? = when {
        name.isBlank() -> null
        exceptId == null && folders.value.size >= BookmarkFolder.MAX_FOLDERS -> "Limit of ${BookmarkFolder.MAX_FOLDERS} folders"
        BookmarkFolder.cleanName(name, folders.value.map { it.folder }.filter { it.id != exceptId }) == null -> "Name already used"
        else -> null
    }

    /** Moves a bookmark; false when it is already there (a no-op, so no snackbar). */
    suspend fun moveBookmark(bookmark: Bookmark, folderId: String?): Boolean {
        val current = dao.get(bookmark.url) ?: return false
        if (current.folderId == folderId) return false
        dao.moveToFolder(bookmark.url, folderId)
        return true
    }
    suspend fun undoMove(bookmark: Bookmark) = dao.moveToFolder(bookmark.url, bookmark.folderId)

    /** Deletes the folder; returns what Undo needs to bring back the folder and each bookmark's folder. */
    suspend fun deleteFolder(folder: BookmarkFolder, withBookmarks: Boolean): suspend () -> Unit {
        val inside = dao.observeInFolder(folder.id).first()
        if (withBookmarks) dao.deleteFolderWithBookmarks(folder.id) else dao.deleteFolderKeepBookmarks(folder.id)
        openFolder(null)
        return { dao.restoreFolder(folder, inside) }
    }
}
