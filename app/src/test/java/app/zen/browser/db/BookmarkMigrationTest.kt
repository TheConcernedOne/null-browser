/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.db

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class BookmarkMigrationTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun removeOldDatabase() { context.deleteDatabase(DATABASE_NAME) }
    @After fun deleteDatabase() { context.deleteDatabase(DATABASE_NAME) }

    @Test fun upgrade2To5PreservesTabsAndHistoryAndCreatesEmptyBookmarks() = checkUpgrade(2)
    @Test fun upgrade1To5UsesAllRegisteredMigrations() = checkUpgrade(1)
    @Test fun upgrade3To5PreservesTabsHistoryAndBookmarksAndCreatesPasswordTables() = checkUpgrade(3)
    @Test fun upgrade4To5KeepsTabsAsNormalTabs() = checkUpgrade(4)

    private fun checkUpgrade(version: Int) {
        createOldDatabase(version).use { helper ->
            val database = helper.writableDatabase
            database.execSQL("""
                INSERT INTO tab_folders (id, workspaceId, parentId, title, color, icon, isExpanded, sortOrder, createdAt)
                VALUES ('saved-group', 'default', NULL, 'Saved group', '#123456', NULL, 1, 2, 100)
            """.trimIndent())
            database.execSQL("""
                INSERT INTO tabs (id, workspaceId, parentId, title, url, faviconUrl, isPinned, isIncognito,
                    isLoading, canGoBack, canGoForward, scrollX, scrollY, zoomLevel, lastAccessed, createdAt,
                    sortOrder, isDiscarded, userAgent, customStyles)
                VALUES ('saved-tab', 'default', 'saved-group', 'Saved page', 'https://example.com/', NULL,
                    1, 0, 0, 1, 0, 12, 34, 1.25, 200, 100, 3, 0, NULL, NULL)
            """.trimIndent())
            if (version >= 2) database.execSQL(
                "INSERT INTO history (url, title, lastVisitedAt, visitCount) VALUES ('https://example.com/', 'Saved visit', 300, 7)"
            )
            if (version >= 3) database.execSQL(
                "INSERT INTO bookmarks (url, title, createdAt) VALUES ('https://before.example/', 'Before upgrade', 350)"
            )
        }
        // No destructive fallback: Room must find the path and validate it against the current schema.
        val room = Room.databaseBuilder(context, ZenDatabase::class.java, DATABASE_NAME)
            .addMigrations(ZenDatabase.MIGRATION_1_2, ZenDatabase.MIGRATION_2_3, ZenDatabase.MIGRATION_3_4,
                ZenDatabase.MIGRATION_4_5)
            .allowMainThreadQueries().build()
        try {
            val database = room.openHelper.writableDatabase
            assertEquals(5, database.version)
            database.query("SELECT id, parentId, title, url, isPinned, scrollX, zoomLevel FROM tabs").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("saved-tab", cursor.getString(0))
                assertEquals("saved-group", cursor.getString(1))
                assertEquals("Saved page", cursor.getString(2))
                assertEquals("https://example.com/", cursor.getString(3))
                assertEquals(1, cursor.getInt(4))
                assertEquals(12, cursor.getInt(5))
                assertEquals(1.25, cursor.getDouble(6), 0.0)
                assertFalse(cursor.moveToNext())
            }
            database.query("SELECT isEssential, homeUrl FROM tabs").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
                assertTrue(cursor.isNull(1))
            }
            database.query("SELECT title FROM tab_folders").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Saved group", cursor.getString(0))
            }
            database.query("SELECT url, title, lastVisitedAt, visitCount FROM history").use { cursor ->
                if (version >= 2) {
                    assertTrue(cursor.moveToFirst())
                    assertEquals("https://example.com/", cursor.getString(0))
                    assertEquals("Saved visit", cursor.getString(1))
                    assertEquals(300L, cursor.getLong(2))
                    assertEquals(7, cursor.getInt(3))
                }
                assertFalse(cursor.moveToNext())
            }
            database.query("SELECT title, createdAt FROM bookmarks").use {
                assertEquals(if (version >= 3) 1 else 0, it.count)
                if (version >= 3) {
                    assertTrue(it.moveToFirst())
                    assertEquals("Before upgrade", it.getString(0))
                    assertEquals(350L, it.getLong(1))
                }
            }
            database.query("SELECT * FROM logins").use { assertEquals(0, it.count) }
            database.query("SELECT * FROM login_exceptions").use { assertEquals(0, it.count) }
            database.execSQL("INSERT INTO bookmarks (url, title, createdAt) VALUES ('https://saved.example/', 'Saved', 400)")
            database.query("SELECT title FROM bookmarks WHERE url = 'https://saved.example/'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Saved", cursor.getString(0))
            }
        } finally {
            room.close()
        }
    }

    // Same Windows-compatible fixture approach as HistoryMigrationTest: recreate the actual exported old schema.
    private fun createOldDatabase(version: Int): SupportSQLiteOpenHelper {
        val schema = context.assets.open("app.zen.browser.db.ZenDatabase/$version.json")
            .bufferedReader().use { JSONObject(it.readText()).getJSONObject("database") }
        val callback = object : SupportSQLiteOpenHelper.Callback(version) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                val entities = schema.getJSONArray("entities")
                for (i in 0 until entities.length()) {
                    val entity = entities.getJSONObject(i)
                    val table = entity.getString("tableName")
                    db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                    val indices = entity.optJSONArray("indices") ?: continue
                    for (j in 0 until indices.length()) {
                        db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                    }
                }
                val setup = schema.getJSONArray("setupQueries")
                for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            }
            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        return FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context).name(DATABASE_NAME).callback(callback).build()
        )
    }

    companion object { private const val DATABASE_NAME = "bookmark-migration-test" }
}
