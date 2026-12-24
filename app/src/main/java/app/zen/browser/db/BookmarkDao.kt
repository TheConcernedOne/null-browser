/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.db

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import app.zen.browser.model.Bookmark
import app.zen.browser.model.BookmarkFolder
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/** A search hit with the name of its folder (null: top level, or its folder is gone). */
data class BookmarkHit(@Embedded val bookmark: Bookmark, val folderName: String?)

data class FolderCount(val folderId: String, val count: Int)

/** An abstract class, not an interface: the transactional helpers need bodies. */
@Dao
abstract class BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC, url ASC")
    abstract fun observeAll(): Flow<List<Bookmark>>

    /** Top level, including bookmarks whose folder no longer exists (after a restore). */
    @Query("""
        SELECT * FROM bookmarks
        WHERE folderId IS NULL OR folderId NOT IN (SELECT id FROM bookmark_folders)
        ORDER BY createdAt DESC, url ASC
    """)
    abstract fun observeTopLevel(): Flow<List<Bookmark>>

    @Query("SELECT * FROM bookmarks WHERE folderId = :folderId ORDER BY createdAt DESC, url ASC")
    abstract fun observeInFolder(folderId: String): Flow<List<Bookmark>>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE url = :url)")
    abstract fun isBookmarked(url: String): Flow<Boolean>

    @Query("SELECT * FROM bookmarks WHERE url = :url")
    abstract suspend fun get(url: String): Bookmark?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun add(bookmark: Bookmark)

    /** For the star: never overwrites an existing row (and its folder). Returns -1 when the page was already saved. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun addIfAbsent(bookmark: Bookmark): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun addAll(bookmarks: List<Bookmark>)

    @Query("DELETE FROM bookmarks WHERE url = :url")
    abstract suspend fun delete(url: String)

    /** Searches every folder (the omnibox suggestions use this one). */
    @Query("""
        SELECT * FROM bookmarks
        WHERE instr(lower(url), lower(:query)) > 0 OR instr(lower(title), lower(:query)) > 0
        ORDER BY createdAt DESC, url ASC
    """)
    abstract fun search(query: String): Flow<List<Bookmark>>

    /** Same search, with each hit's folder name for the Bookmarks screen. */
    @Query("""
        SELECT b.*, f.name AS folderName FROM bookmarks b
        LEFT JOIN bookmark_folders f ON f.id = b.folderId
        WHERE instr(lower(b.url), lower(:query)) > 0 OR instr(lower(b.title), lower(:query)) > 0
        ORDER BY b.createdAt DESC, b.url ASC
    """)
    abstract fun searchWithFolder(query: String): Flow<List<BookmarkHit>>

    // Folders

    @Query("SELECT * FROM bookmark_folders ORDER BY sortOrder ASC, createdAt ASC, id ASC")
    abstract fun observeFolders(): Flow<List<BookmarkFolder>>

    @Query("SELECT * FROM bookmark_folders ORDER BY sortOrder ASC, createdAt ASC, id ASC")
    abstract suspend fun folders(): List<BookmarkFolder>

    /** One grouped query for every folder's count. */
    @Query("SELECT folderId, COUNT(*) AS count FROM bookmarks WHERE folderId IS NOT NULL GROUP BY folderId")
    abstract fun observeFolderCounts(): Flow<List<FolderCount>>

    @Query("SELECT COUNT(*) FROM bookmarks WHERE folderId = :folderId")
    abstract suspend fun countByFolder(folderId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertFolder(folder: BookmarkFolder)

    @Query("UPDATE bookmark_folders SET name = :name WHERE id = :id")
    protected abstract suspend fun setFolderName(id: String, name: String)

    @Query("UPDATE bookmark_folders SET sortOrder = :order WHERE id = :id")
    protected abstract suspend fun setFolderOrder(id: String, order: Int)

    @Query("UPDATE bookmarks SET folderId = :folderId WHERE url = :url")
    abstract suspend fun moveToFolder(url: String, folderId: String?)

    @Query("SELECT * FROM bookmarks WHERE folderId = :id")
    protected abstract suspend fun bookmarksIn(id: String): List<Bookmark>

    @Query("UPDATE bookmarks SET folderId = NULL WHERE folderId = :id")
    protected abstract suspend fun clearFolder(id: String)

    @Query("DELETE FROM bookmarks WHERE folderId = :id")
    protected abstract suspend fun deleteBookmarksIn(id: String)

    @Query("DELETE FROM bookmark_folders WHERE id = :id")
    protected abstract suspend fun deleteFolderRow(id: String)

    /** Appends a folder; null when the name is blank, over 40 characters, a duplicate (any case), or there are already 50. */
    @Transaction
    open suspend fun createFolder(rawName: String, now: Long): BookmarkFolder? {
        val all = folders()
        if (all.size >= BookmarkFolder.MAX_FOLDERS) return null
        val name = BookmarkFolder.cleanName(rawName, all) ?: return null
        val folder = BookmarkFolder(UUID.randomUUID().toString(), name, (all.maxOfOrNull { it.sortOrder } ?: -1) + 1, now)
        insertFolder(folder)
        return folder
    }

    /** False when the name is refused or the folder is missing; renaming to its own name in another case is allowed. */
    @Transaction
    open suspend fun renameFolder(id: String, rawName: String): Boolean {
        val all = folders()
        if (all.none { it.id == id }) return false
        val name = BookmarkFolder.cleanName(rawName, all.filter { it.id != id }) ?: return false
        setFolderName(id, name)
        return true
    }

    /** Moves a folder one step earlier (-1) or later (+1). Returns its 1-based position, or null if it cannot move. */
    @Transaction
    open suspend fun moveFolder(id: String, step: Int): Int? {
        val order = folders().toMutableList()
        val from = order.indexOfFirst { it.id == id }
        val to = from + step
        if (from < 0 || to !in order.indices) return null
        order.add(to, order.removeAt(from))
        order.forEachIndexed { index, folder -> setFolderOrder(folder.id, index) } // renumber: keeps sortOrder unique
        return to + 1
    }

    /** Returns the bookmarks it moved to the top level, as they were, for [restoreFolder]. */
    @Transaction
    open suspend fun deleteFolderKeepBookmarks(id: String): List<Bookmark> {
        val inside = bookmarksIn(id)
        clearFolder(id)
        deleteFolderRow(id)
        return inside
    }

    /** Returns exactly the bookmarks it deleted, for [restoreFolder]: read in the same transaction, so none is missed. */
    @Transaction
    open suspend fun deleteFolderWithBookmarks(id: String): List<Bookmark> {
        val inside = bookmarksIn(id)
        deleteBookmarksIn(id)
        deleteFolderRow(id)
        return inside
    }

    /**
     * Undo of a folder delete: the folder and every bookmark row with its folder, in one step. If the name was taken or
     * the 50-folder cap was reached meanwhile, the folder stays gone and the bookmarks come back at the top level (false).
     * A page saved again, moved or changed since the delete keeps its newer row.
     */
    @Transaction
    open suspend fun restoreFolder(folder: BookmarkFolder, bookmarks: List<Bookmark>): Boolean {
        val all = folders()
        val fits = all.any { it.id == folder.id } ||
            (all.size < BookmarkFolder.MAX_FOLDERS && BookmarkFolder.cleanName(folder.name, all) != null)
        if (fits && all.none { it.id == folder.id }) insertFolder(folder)
        val target = folder.id.takeIf { fits }
        bookmarks.forEach { old ->
            val added = addIfAbsent(old.copy(folderId = target)) != -1L
            // Still there and exactly as deleting the folder left it: only its folder comes back.
            if (!added && get(old.url) == old.copy(folderId = null)) moveToFolder(old.url, target)
        }
        return fits
    }
}
