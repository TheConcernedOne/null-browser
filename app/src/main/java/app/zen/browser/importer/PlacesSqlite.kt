/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.importer

import android.database.sqlite.SQLiteDatabase
import app.zen.browser.gecko.shouldRecordVisit
import java.io.File
import org.mozilla.geckoview.GeckoSession.HistoryDelegate

/** Reads only the caller's temporary copy. Never opens the selected document for writing. */
object PlacesSqlite {
    const val HISTORY_LIMIT = 10_000
    private const val MAX_FOLDER_DEPTH = 64
    private const val ROOTED = 0
    private const val LOOSE = 1
    private const val TAG = 2
    private const val TAGS_GUID = "tags________"
    private val ROOT_GUIDS = setOf("menu________", "toolbar_____", "unfiled_____", "mobile______")

    fun read(copy: File): PlacesImport = SQLiteDatabase.openDatabase(
        copy.absolutePath, null, SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
    ).use { database ->
        val bookmarks = mutableListOf<ImportBookmark>()
        var badBookmarks = 0
        // parent -> (its parent, title, guid) for every folder, to walk each bookmark up to a Firefox root.
        class Folder(val parent: Long, val title: String?, val guid: String?)
        val folders = HashMap<Long, Folder>()
        // A copy without moz_bookmarks.guid still imports: every bookmark then lands at the top level.
        val hasGuid = database.rawQuery("PRAGMA table_info(moz_bookmarks)", null).use { cursor ->
            generateSequence { if (cursor.moveToNext()) cursor.getString(1) else null }.any { it == "guid" }
        }
        if (hasGuid) database.rawQuery("SELECT id, parent, title, guid FROM moz_bookmarks WHERE type = 2", null).use { cursor ->
            while (cursor.moveToNext()) folders[cursor.getLong(0)] = Folder(cursor.getLong(1), cursor.getString(2), cursor.getString(3))
        }
        // (ROOTED, folder name or null for the top level) when the walk reaches one of the four roots; TAG for Firefox's tag
        // entries (copies of real bookmarks, dropped); LOOSE for an orphan or a loop (kept at the top level, after the rooted ones).
        fun folderOf(parent: Long): Pair<Int, String?> {
            var current = parent
            var below: Folder? = null
            repeat(MAX_FOLDER_DEPTH) {
                val folder = folders[current] ?: return LOOSE to null
                if (folder.guid == TAGS_GUID) return TAG to null
                if (folder.guid in ROOT_GUIDS) return ROOTED to below?.let { importFolderName(it.title) }
                below = folder
                current = folder.parent
            }
            return LOOSE to null
        }
        // INNER JOIN deliberately discards folders/separators and dangling foreign keys.
        val unrooted = mutableListOf<ImportBookmark>()
        database.rawQuery("""
            SELECT p.url, COALESCE(NULLIF(b.title, ''), p.url), b.dateAdded, b.parent
            FROM moz_bookmarks b JOIN moz_places p ON b.fk = p.id
            WHERE b.type = 1 ORDER BY b.id
        """.trimIndent(), null).use { cursor ->
            while (cursor.moveToNext()) {
                val url = cursor.getString(0).orEmpty()
                val date = cursor.getLong(2)
                if (!isImportableUrl(url) || date < 0) { badBookmarks++; continue }
                val (kind, folder) = folderOf(cursor.getLong(3))
                if (kind == TAG) continue
                val row = ImportBookmark(url, cursor.getString(1)?.takeIf { it.isNotBlank() } ?: url, date / 1000, folder)
                if (kind == ROOTED) bookmarks += row else unrooted += row
            }
        }
        bookmarks += unrooted
        val history = mutableListOf<ImportHistory>()
        var badHistory = 0
        database.rawQuery("""
            SELECT url, title, last_visit_date, visit_count FROM moz_places
            WHERE hidden = 0 AND visit_count > 0
                AND (url LIKE 'http://%' OR url LIKE 'https://%')
            ORDER BY last_visit_date DESC, id ASC
            LIMIT ?
        """.trimIndent(), arrayOf(HISTORY_LIMIT.toString())).use { cursor ->
            while (cursor.moveToNext()) {
                val url = cursor.getString(0).orEmpty()
                val date = cursor.getLong(2)
                val count = cursor.getLong(3)
                if (!isImportableUrl(url) || !shouldRecordVisit(url, HistoryDelegate.VISIT_TOP_LEVEL) ||
                    cursor.isNull(2) || date < 0 || count <= 0) { badHistory++; continue }
                history += ImportHistory(url, cursor.getString(1), date / 1000, count.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
            }
        }
        PlacesImport(ParsedImport(bookmarks, badBookmarks), ParsedImport(history, badHistory))
    }
}
