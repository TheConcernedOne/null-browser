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

    fun read(copy: File): PlacesImport = SQLiteDatabase.openDatabase(
        copy.absolutePath, null, SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
    ).use { database ->
        val bookmarks = mutableListOf<ImportBookmark>()
        var badBookmarks = 0
        // INNER JOIN deliberately discards folders/separators and dangling foreign keys.
        database.rawQuery("""
            SELECT p.url, COALESCE(NULLIF(b.title, ''), p.url), b.dateAdded
            FROM moz_bookmarks b JOIN moz_places p ON b.fk = p.id
            WHERE b.type = 1 ORDER BY b.id
        """.trimIndent(), null).use { cursor ->
            while (cursor.moveToNext()) {
                val url = cursor.getString(0).orEmpty()
                val date = cursor.getLong(2)
                if (!isImportableUrl(url) || date < 0) { badBookmarks++; continue }
                bookmarks += ImportBookmark(url, cursor.getString(1)?.takeIf { it.isNotBlank() } ?: url, date / 1000)
            }
        }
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
