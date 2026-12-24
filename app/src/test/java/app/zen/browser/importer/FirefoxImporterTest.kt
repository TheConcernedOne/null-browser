/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.importer

import android.app.Application
import android.net.Uri
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.zen.browser.db.ZenDatabase
import app.zen.browser.model.Bookmark
import app.zen.browser.model.HistoryEntry
import app.zen.browser.passwords.LoginRepository
import app.zen.browser.passwords.PasswordCipher
import app.zen.browser.prefs.PreferencesRepository
import javax.crypto.KeyGenerator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class FirefoxImporterTest {
    @get:Rule val temporary = TemporaryFolder()
    private lateinit var database: ZenDatabase
    private lateinit var importer: FirefoxImporter
    private lateinit var context: Application

    @Before fun open() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, ZenDatabase::class.java).allowMainThreadQueries().build()
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val prefs = object : PreferencesRepository {
            override fun <T> observe(key: String, defaultValue: T): LiveData<T> = MutableLiveData(defaultValue)
            override suspend fun <T> get(key: String, defaultValue: T): T = defaultValue
            override suspend fun <T> update(key: String, value: T) = Unit
        }
        importer = FirefoxImporter(context, database, LoginRepository(database, prefs, PasswordCipher { key }))
    }

    @After fun close() { database.close() }

    @Test fun htmlAndJsonDeduplicateWithinFileAndPreserveExistingTitlesAndDates() = runTest {
        database.bookmarkDao().add(Bookmark("https://example.com/", "Keep mine", 7))
        val html = temporary.newFile("bookmarks.html").apply { writeText("""
            <!DOCTYPE NETSCAPE-Bookmark-file-1><DL>
            <A HREF="https://example.com/" ADD_DATE="100">Replacement</A>
            <A HREF="https://new.example/" ADD_DATE="200">First</A>
            <A HREF="https://new.example/" ADD_DATE="300">Duplicate</A></DL>
        """.trimIndent()) }
        val result = importer.importFile(FirefoxImportType.BOOKMARKS, Uri.fromFile(html))
        assertEquals(ImportResult(imported = 1, duplicates = 2), result.bookmarks)
        assertEquals(Bookmark("https://example.com/", "Keep mine", 7), database.bookmarkDao().get("https://example.com/"))
        assertEquals(Bookmark("https://new.example/", "First", 200000), database.bookmarkDao().get("https://new.example/"))
        val json = temporary.newFile("bookmarks.json").apply { writeText("""{"type":"text/x-moz-place-container","children":[
            {"type":"text/x-moz-place","uri":"https://new.example/","title":"Replace"},
            {"type":"text/x-moz-place","uri":"https://json.example/","title":"JSON","dateAdded":1234567}]}""") }
        assertEquals(ImportResult(imported = 1, duplicates = 1), importer.importFile(FirefoxImportType.BOOKMARKS, Uri.fromFile(json)).bookmarks)
        assertEquals(Bookmark("https://json.example/", "JSON", 1234), database.bookmarkDao().get("https://json.example/"))
        assertEquals(ImportResult(duplicates = 3), importer.importFile(FirefoxImportType.BOOKMARKS, Uri.fromFile(html)).bookmarks)
    }

    @Test fun foldersAreCreatedMatchedIgnoringCaseAndCappedAtFifty() = runTest {
        val dao = database.bookmarkDao()
        val mine = dao.createFolder("Reading", 1)!!
        val rows = mutableListOf(
            ImportBookmark("https://a.example/", "A", 1, "reading"),
            ImportBookmark("https://b.example/", "B", 1, "Recipes"),
            ImportBookmark("https://c.example/", "C", 1, null),
        )
        for (i in 1..60) rows += ImportBookmark("https://many$i.example/", "M$i", 1, "Folder $i")
        val result = importer.importBookmarks(ParsedImport(rows))
        assertEquals(63, result.imported)
        assertEquals(mine.id, dao.get("https://a.example/")?.folderId)
        val folders = dao.folders()
        assertEquals(50, folders.size)
        assertEquals(listOf("Reading", "Recipes", "Folder 1"), folders.take(3).map { it.name })
        assertEquals(folders[1].id, dao.get("https://b.example/")?.folderId)
        assertNull(dao.get("https://c.example/")?.folderId)
        assertNull(dao.get("https://many60.example/")?.folderId) // past the cap: top level
        // A page already saved keeps its place and never moves folder.
        importer.importBookmarks(ParsedImport(listOf(ImportBookmark("https://a.example/", "A", 1, "Recipes"))))
        assertEquals(mine.id, dao.get("https://a.example/")?.folderId)
    }

    @Test fun copiedPlacesMergesHistoryCountsKeepsNewerDateAndCleansTemporaryCopy() = runTest {
        val file = temporary.newFile("places.sqlite")
        createPlacesFixture(file)
        val before = file.readBytes()
        database.historyDao().insertVisit(HistoryEntry("https://example.com/", "Keep title", 9999, 2))
        database.historyDao().insertVisit(HistoryEntry("https://other.example/", null, 1, 1))
        val result = importer.importFile(FirefoxImportType.PLACES, Uri.fromFile(file))
        assertEquals(ImportResult(imported = 2, invalid = 1), result.bookmarks)
        assertEquals(ImportResult(merged = 2, invalid = 1), result.history)
        assertEquals(listOf(
            HistoryEntry("https://example.com/", "Keep title", 9999, 5),
            HistoryEntry("https://other.example/", "Other", 9000, 6),
        ), database.historyDao().observeAll().first())
        assertArrayEquals(before, file.readBytes())
        assertTrue(context.cacheDir.listFiles().orEmpty().none { it.name.startsWith("firefox-places-") })
    }

    @Test fun placesFailureRollsBackBookmarksAsWellAsHistory() = runTest {
        database.openHelper.writableDatabase.execSQL("CREATE TRIGGER reject_history BEFORE INSERT ON history BEGIN SELECT RAISE(ABORT, 'test failure'); END")
        val parsed = PlacesImport(ParsedImport(listOf(ImportBookmark("https://example.com/", "Example", 1))),
            ParsedImport(listOf(ImportHistory("https://example.com/", "Example", 2, 3))))
        var failed = false
        try { importer.importPlaces(parsed) } catch (_: Exception) { failed = true }
        assertTrue(failed)
        assertTrue(database.bookmarkDao().observeAll().first().isEmpty())
        assertTrue(database.historyDao().observeAll().first().isEmpty())
    }

    @Test fun badFilesImportNothingAndFailedSqliteCopyIsCleanedUp() = runTest {
        val files = listOf(
            FirefoxImportType.PASSWORDS to byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47),
            FirefoxImportType.PASSWORDS to ByteArray(0),
            FirefoxImportType.PASSWORDS to "name,value\na,b".toByteArray(),
            FirefoxImportType.PASSWORDS to "url,username,password\nhttps://example.com,a,ok\nhttps://other.example,b,\"unfinished".toByteArray(),
            FirefoxImportType.BOOKMARKS to "ordinary web page".toByteArray(),
            FirefoxImportType.BOOKMARKS to "{}".toByteArray(),
            FirefoxImportType.PLACES to "this is not SQLite".toByteArray(),
        )
        for ((index, pair) in files.withIndex()) {
            val file = temporary.newFile("bad-$index").apply { writeBytes(pair.second) }
            var failed = false
            try { importer.importFile(pair.first, Uri.fromFile(file)) } catch (_: Exception) { failed = true }
            assertTrue("Bad file $index should fail", failed)
        }
        assertTrue(database.loginDao().getAll().isEmpty())
        assertTrue(database.bookmarkDao().observeAll().first().isEmpty())
        assertTrue(database.historyDao().observeAll().first().isEmpty())
        assertTrue(context.cacheDir.listFiles().orEmpty().none { it.name.startsWith("firefox-places-") })
    }

    @Test fun importedVisitCountsSaturateInsteadOfOverflowing() = runTest {
        database.historyDao().insertVisit(HistoryEntry("https://example.com/", null, 1, Int.MAX_VALUE))
        database.historyDao().mergeImportedVisit("https://example.com/", "Title", 2, 10)
        assertEquals(HistoryEntry("https://example.com/", "Title", 2, Int.MAX_VALUE), database.historyDao().observeAll().first().single())
    }
}
