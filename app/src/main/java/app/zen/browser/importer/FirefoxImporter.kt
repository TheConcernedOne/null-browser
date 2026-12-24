/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.importer

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.room.withTransaction
import app.zen.browser.db.ZenDatabase
import app.zen.browser.model.Bookmark
import app.zen.browser.model.BookmarkFolder
import app.zen.browser.model.HistoryEntry
import app.zen.browser.passwords.LoginRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.nio.charset.CodingErrorAction
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class FirefoxImportType { PASSWORDS, BOOKMARKS, PLACES }

data class FirefoxImportResult(val passwords: ImportResult? = null, val bookmarks: ImportResult? = null, val history: ImportResult? = null)

class FirefoxImporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: ZenDatabase,
    private val logins: LoginRepository,
) {
    suspend fun importFile(type: FirefoxImportType, uri: Uri): FirefoxImportResult = withContext(Dispatchers.IO) {
        when (type) {
            FirefoxImportType.PASSWORDS -> {
                // Parse completely before starting the transaction: a malformed file writes nothing.
                val parsed = FirefoxLoginsCsv.parse(readText(uri).reader())
                FirefoxImportResult(passwords = logins.importLogins(parsed))
            }
            FirefoxImportType.BOOKMARKS -> {
                val text = readText(uri)
                val parsed = if (text.trimStart('\uFEFF', ' ', '\t', '\r', '\n').startsWith('{')) {
                    FirefoxBookmarksJson.parse(text)
                } else NetscapeBookmarksHtml.parse(text)
                FirefoxImportResult(bookmarks = importBookmarks(parsed))
            }
            FirefoxImportType.PLACES -> {
                val copy = File.createTempFile("firefox-places-", ".sqlite", context.cacheDir)
                val parsed = try {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        copy.outputStream().use { copyCapped(input, it, MAX_PLACES_BYTES) }
                    } ?: throw ImportFileException("Couldn't read this file. Choose a local copy of places.sqlite.")
                    PlacesSqlite.read(copy)
                } finally {
                    // Also removes any SQLite sidecars created while opening the temporary database.
                    SQLiteDatabase.deleteDatabase(copy)
                }
                importPlaces(parsed)
            }
        }
    }

    internal suspend fun importBookmarks(parsed: ParsedImport<ImportBookmark>): ImportResult = withContext(Dispatchers.IO) {
        database.withTransaction { storeBookmarks(parsed) }
    }

    internal suspend fun importPlaces(parsed: PlacesImport): FirefoxImportResult = withContext(Dispatchers.IO) {
        // Both parts of a places import succeed or roll back together.
        database.withTransaction {
            val bookmarks = storeBookmarks(parsed.bookmarks)
            var imported = 0
            var merged = 0
            for (row in parsed.history.rows) {
                val entry = HistoryEntry(row.url, row.title, row.lastVisitedAt, row.visitCount)
                if (database.historyDao().insertVisit(entry) == -1L) {
                    database.historyDao().mergeImportedVisit(row.url, row.title, row.lastVisitedAt, row.visitCount)
                    merged++
                } else imported++
            }
            FirefoxImportResult(bookmarks = bookmarks, history = ImportResult(imported, invalid = parsed.history.invalid, merged = merged))
        }
    }

    private suspend fun storeBookmarks(parsed: ParsedImport<ImportBookmark>): ImportResult {
        var imported = 0
        var duplicates = 0
        val dao = database.bookmarkDao()
        val folders = dao.folders().toMutableList()
        for (row in parsed.rows) {
            if (dao.get(row.url) != null) { duplicates++; continue }
            // Case-insensitive match to an existing folder, else a new one at the end; past 50 folders the rest go to the top level.
            val folder = row.folder?.let { name ->
                folders.firstOrNull { it.name.equals(name, ignoreCase = true) }
                    ?: (if (folders.size < BookmarkFolder.MAX_FOLDERS) dao.createFolder(name, System.currentTimeMillis()) else null)?.also { folders += it }
            }
            dao.add(Bookmark(row.url, row.title, row.createdAt, folder?.id))
            imported++
        }
        return ImportResult(imported, duplicates, parsed.invalid)
    }

    private fun readText(uri: Uri): String {
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            // Bound plaintext kept in memory, including accidentally selected binary/oversized files.
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (output.size() + count > MAX_TEXT_BYTES) throw ImportFileException("This export is too large. Choose a file smaller than 32 MB.")
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        } ?: throw ImportFileException("Couldn't read this file. Choose the export again.")
        return Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).decode(java.nio.ByteBuffer.wrap(bytes)).toString()
    }

    private companion object { const val MAX_TEXT_BYTES = 32 * 1024 * 1024 }
}

/** A real places.sqlite is tens of MB; this only stops an accidentally chosen huge file from filling the storage. */
internal const val MAX_PLACES_BYTES = 512L * 1024 * 1024

/** Copies at most [maxBytes]; throws before writing more, so the caller's `finally` deletes a partial copy (audit S3). */
internal fun copyCapped(input: java.io.InputStream, output: java.io.OutputStream, maxBytes: Long) {
    val buffer = ByteArray(64 * 1024)
    var total = 0L
    while (true) {
        val count = input.read(buffer)
        if (count < 0) return
        total += count
        if (total > maxBytes) {
            throw ImportFileException("This file is too large. Choose a places.sqlite smaller than ${maxBytes / (1024 * 1024)} MB.")
        }
        output.write(buffer, 0, count)
    }
}
