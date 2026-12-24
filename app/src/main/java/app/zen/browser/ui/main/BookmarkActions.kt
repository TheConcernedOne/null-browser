/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import app.zen.browser.db.BookmarkDao
import app.zen.browser.model.Bookmark
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.prefs.PreferencesRepository
import app.zen.browser.prefs.setLastBookmarkFolder

/** The star and the new tab's bookmark actions. The caller holds the write lock; every call is one step. */
internal class BookmarkActions(private val dao: BookmarkDao, private val prefs: PreferencesRepository) {
    /** Saves to the last folder used (top level when it is gone), or removes a saved page. Private tabs never touch the pref. */
    suspend fun star(url: String, title: String, isPrivate: Boolean, now: Long): BrowserEvent.BookmarkChanged {
        dao.get(url)?.let {
            dao.delete(url)
            return BrowserEvent.BookmarkChanged(it, BrowserEvent.BookmarkChanged.Kind.Removed, isPrivate = isPrivate)
        }
        val folder = if (isPrivate) null else prefs.get(PrefKeys.BOOKMARKS_LAST_FOLDER, "").let { id -> dao.folders().firstOrNull { it.id == id } }
        val bookmark = Bookmark(url, title, now, folder?.id)
        dao.addIfAbsent(bookmark)
        return BrowserEvent.BookmarkChanged(bookmark, BrowserEvent.BookmarkChanged.Kind.Saved, folder?.name, isPrivate)
    }

    /** The bookmark sheet's Done. Remembers the folder unless the page is private. */
    suspend fun edit(url: String, title: String, folderId: String?, isPrivate: Boolean) {
        val old = dao.get(url) ?: return
        dao.add(old.copy(title = title.trim().ifBlank { old.title }, folderId = folderId))
        if (!isPrivate) prefs.setLastBookmarkFolder(folderId)
    }

    suspend fun remove(url: String, isPrivate: Boolean): BrowserEvent.BookmarkChanged? {
        val old = dao.get(url) ?: return null
        dao.delete(url)
        return BrowserEvent.BookmarkChanged(old, BrowserEvent.BookmarkChanged.Kind.Removed, isPrivate = isPrivate)
    }

    /** Null when it is already there. The event holds the old row, so Undo puts it back in its folder. */
    suspend fun move(url: String, folderId: String?): BrowserEvent.BookmarkChanged? {
        val folder = folderId?.let { id -> dao.folders().firstOrNull { it.id == id } ?: return null }
        val old = dao.get(url)?.takeIf { it.folderId != folder?.id } ?: return null
        dao.moveToFolder(url, folder?.id)
        return BrowserEvent.BookmarkChanged(old, BrowserEvent.BookmarkChanged.Kind.Moved, folder?.name)
    }

    suspend fun undo(change: BrowserEvent.BookmarkChanged) {
        when (change.kind) {
            BrowserEvent.BookmarkChanged.Kind.Saved -> dao.delete(change.bookmark.url)
            BrowserEvent.BookmarkChanged.Kind.Removed -> dao.add(change.bookmark)
            // Only the folder goes back: a bookmark deleted or renamed since is left alone.
            BrowserEvent.BookmarkChanged.Kind.Moved -> dao.moveToFolder(change.bookmark.url, change.bookmark.folderId)
        }
    }
}
