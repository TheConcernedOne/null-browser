/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.importer

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class PlacesSqliteTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun readsBookmarkLeavesAndVisibleVisitedWebPagesWithoutWritingSource() {
        val file = temporary.newFile("places.sqlite")
        createPlacesFixture(file)
        val before = file.readBytes()
        val parsed = PlacesSqlite.read(file)
        assertEquals(listOf(
            ImportBookmark("https://example.com/", "Bookmark title", 1234),
            ImportBookmark("https://other.example/", "https://other.example/", 2000),
        ), parsed.bookmarks.rows)
        assertEquals(1, parsed.bookmarks.invalid)
        assertEquals(listOf(
            ImportHistory("https://other.example/", "Other", 9000, 5),
            ImportHistory("https://example.com/", "Page title", 8000, 3),
        ), parsed.history.rows)
        assertEquals(1, parsed.history.invalid)
        assertArrayEquals(before, file.readBytes())
    }

    @Test fun foldersFlattenToTheFolderUnderTheRootAndTagEntriesAreDropped() {
        val file = temporary.newFile("folders.sqlite")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            createPlacesTables(db)
            for (id in 1..6) db.execSQL("INSERT INTO moz_places VALUES ($id, 'https://p$id.example/', 'P$id', 1, 1000, 0)")
            db.execSQL("INSERT INTO moz_bookmarks VALUES (1, 2, NULL, 0, '', 1, 'root________')")
            db.execSQL("INSERT INTO moz_bookmarks VALUES (2, 2, NULL, 1, 'menu', 1, 'menu________')")
            db.execSQL("INSERT INTO moz_bookmarks VALUES (3, 2, NULL, 1, 'tags', 1, 'tags________')")
            db.execSQL("INSERT INTO moz_bookmarks VALUES (4, 2, NULL, 2, 'Reading', 1, 'g4')")
            db.execSQL("INSERT INTO moz_bookmarks VALUES (5, 2, NULL, 4, 'Long', 1, 'g5')")
            db.execSQL("INSERT INTO moz_bookmarks VALUES (6, 2, NULL, 3, 'tagname', 1, 'g6')")
            // A tag entry for page 1 comes first by id; the real bookmark sits in a deep folder.
            db.execSQL("INSERT INTO moz_bookmarks VALUES (10, 1, 1, 6, 'tag copy', 1000, 'b10')")
            db.execSQL("INSERT INTO moz_bookmarks VALUES (11, 1, 1, 5, 'deep', 1000, 'b11')")
            db.execSQL("INSERT INTO moz_bookmarks VALUES (12, 1, 2, 2, 'loose', 1000, 'b12')")
            // A loop between two folders must end, not hang.
            db.execSQL("INSERT INTO moz_bookmarks VALUES (7, 2, NULL, 8, 'A', 1, 'g7')")
            db.execSQL("INSERT INTO moz_bookmarks VALUES (8, 2, NULL, 7, 'B', 1, 'g8')")
            db.execSQL("INSERT INTO moz_bookmarks VALUES (13, 1, 3, 7, 'cyclic', 1000, 'b13')")
        }
        val rows = PlacesSqlite.read(file).bookmarks.rows
        assertEquals(
            listOf("https://p1.example/" to "Reading", "https://p2.example/" to null, "https://p3.example/" to null),
            rows.map { it.url to it.folder },
        )
    }

    @Test fun databaseWithoutGuidColumnStillImportsAtTheTopLevel() {
        val file = temporary.newFile("noguid.sqlite")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE moz_places (id INTEGER PRIMARY KEY, url TEXT, title TEXT, visit_count INTEGER, last_visit_date INTEGER, hidden INTEGER)")
            db.execSQL("CREATE TABLE moz_bookmarks (id INTEGER PRIMARY KEY, type INTEGER, fk INTEGER, parent INTEGER, title TEXT, dateAdded INTEGER)")
            db.execSQL("INSERT INTO moz_places VALUES (1, 'https://a.example/', 'A', 1, 1000, 0)")
            db.execSQL("INSERT INTO moz_bookmarks VALUES (2, 1, 1, 0, 'A', 1000)")
        }
        assertEquals(listOf(ImportBookmark("https://a.example/", "A", 1, null)), PlacesSqlite.read(file).bookmarks.rows)
    }

    @Test fun historyIsCappedAtTenThousandMostRecentRecordableRows() {
        val file = temporary.newFile("large.sqlite")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            createPlacesTables(db)
            db.beginTransaction()
            try {
                db.compileStatement("INSERT INTO moz_places VALUES (?, ?, 'Title', 1, ?, 0)").use { statement ->
                    for (id in 1..10_005) {
                        statement.bindLong(1, id.toLong())
                        statement.bindString(2, "https://example.com/$id")
                        statement.bindLong(3, id * 1000L)
                        statement.executeInsert()
                    }
                }
                // Invalid rows newer than all web pages must not consume the cap.
                db.execSQL("INSERT INTO moz_places VALUES (20000, 'about:blank', '', 1, 999999999, 0)")
                db.setTransactionSuccessful()
            } finally { db.endTransaction() }
        }
        val rows = PlacesSqlite.read(file).history.rows
        assertEquals(10_000, rows.size)
        assertEquals("https://example.com/10005", rows.first().url)
        assertEquals("https://example.com/6", rows.last().url)
    }

    @Test fun unrelatedDatabaseFailsInsteadOfReturningPartialData() {
        val file = temporary.newFile("other.sqlite")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { it.execSQL("CREATE TABLE other (id INTEGER)") }
        assertThrows(android.database.sqlite.SQLiteException::class.java) { PlacesSqlite.read(file) }
    }
}

internal fun createPlacesTables(db: SQLiteDatabase) {
    db.execSQL("CREATE TABLE moz_places (id INTEGER PRIMARY KEY, url TEXT, title TEXT, visit_count INTEGER, last_visit_date INTEGER, hidden INTEGER)")
    db.execSQL("CREATE TABLE moz_bookmarks (id INTEGER PRIMARY KEY, type INTEGER, fk INTEGER, parent INTEGER, title TEXT, dateAdded INTEGER, guid TEXT)")
}

internal fun createPlacesFixture(file: File) {
    SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
        createPlacesTables(db)
        db.execSQL("INSERT INTO moz_places VALUES (1, 'https://example.com/', 'Page title', 3, 8000000, 0)")
        db.execSQL("INSERT INTO moz_places VALUES (2, 'https://other.example/', 'Other', 5, 9000000, 0)")
        db.execSQL("INSERT INTO moz_places VALUES (3, 'https://hidden.example/', 'Hidden', 7, 10000000, 1)")
        db.execSQL("INSERT INTO moz_places VALUES (4, 'https://unvisited.example/', '', 0, NULL, 0)")
        db.execSQL("INSERT INTO moz_places VALUES (5, 'place:folder=1', 'Internal', 1, 11000000, 0)")
        db.execSQL("INSERT INTO moz_places VALUES (6, 'https://invalid-date.example/', 'Invalid date', 1, -1000, 0)")
        db.execSQL("INSERT INTO moz_bookmarks VALUES (10, 2, NULL, 0, 'Folder', 1, NULL)")
        db.execSQL("INSERT INTO moz_bookmarks VALUES (11, 1, 1, 10, 'Bookmark title', 1234567, NULL)")
        db.execSQL("INSERT INTO moz_bookmarks VALUES (12, 1, 2, 10, '', 2000000, NULL)")
        db.execSQL("INSERT INTO moz_bookmarks VALUES (13, 3, NULL, 10, '', 1, NULL)")
        db.execSQL("INSERT INTO moz_bookmarks VALUES (14, 1, 5, 10, 'Internal', 1, NULL)")
    }
}
