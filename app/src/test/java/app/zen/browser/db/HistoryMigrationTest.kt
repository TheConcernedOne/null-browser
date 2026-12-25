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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * An app upgrade must keep the user's tabs and groups and add the history table.
 *
 * Room's MigrationTestHelper cannot open databases on Windows under Robolectric (its driver compares the bare name
 * with a `C:\...` path), so the v1 database is built here from Room's exported 1.json and then opened with Room, which
 * runs all registered migrations and validates the result against the current schema.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class HistoryMigrationTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Before
    fun removeOldDatabase() {
        context.deleteDatabase(DATABASE_NAME)
    }

    @After
    fun deleteDatabase() {
        context.deleteDatabase(DATABASE_NAME)
    }

    @Test
    fun migrate1To2_preservesTabsAndGroupsAndCreatesHistory() {
        createVersion1Database().use { helper ->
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
        }

        // No destructive fallback here: a missing or wrong migration makes Room throw instead of wiping the data.
        val room = Room.databaseBuilder(context, ZenDatabase::class.java, DATABASE_NAME)
            .addMigrations(ZenDatabase.MIGRATION_1_2, ZenDatabase.MIGRATION_2_3, ZenDatabase.MIGRATION_3_4,
                ZenDatabase.MIGRATION_4_5, ZenDatabase.MIGRATION_5_6, ZenDatabase.MIGRATION_6_7)
            .allowMainThreadQueries()
            .build()
        try {
            val database = room.openHelper.writableDatabase
            assertEquals(7, database.version)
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
            database.query("SELECT id, title, color, isExpanded FROM tab_folders").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("saved-group", cursor.getString(0))
                assertEquals("Saved group", cursor.getString(1))
                assertEquals("#123456", cursor.getString(2))
                assertEquals(1, cursor.getInt(3))
                assertFalse(cursor.moveToNext())
            }
            database.execSQL("INSERT INTO history (url, title, lastVisitedAt, visitCount) VALUES ('https://example.com/', NULL, 300, 1)")
            database.query("SELECT url, lastVisitedAt, visitCount FROM history").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("https://example.com/", cursor.getString(0))
                assertEquals(300L, cursor.getLong(1))
                assertEquals(1, cursor.getInt(2))
                assertFalse(cursor.moveToNext())
            }
        } finally {
            room.close()
        }
    }

    /** A version-1 database exactly as Room created it, from the exported schema (tables, indices, identity hash). */
    private fun createVersion1Database(): SupportSQLiteOpenHelper {
        val schema = context.assets.open("app.zen.browser.db.ZenDatabase/1.json").bufferedReader().use { it.readText() }
        val dbJson = JSONObject(schema).getJSONObject("database")
        val callback = object : SupportSQLiteOpenHelper.Callback(1) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                val entities = dbJson.getJSONArray("entities")
                for (i in 0 until entities.length()) {
                    val entity = entities.getJSONObject(i)
                    val table = entity.getString("tableName")
                    db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                    val indices = entity.optJSONArray("indices") ?: continue
                    for (j in 0 until indices.length()) {
                        db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                    }
                }
                val setup = dbJson.getJSONArray("setupQueries")
                for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        return FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context).name(DATABASE_NAME).callback(callback).build()
        )
    }

    companion object {
        private const val DATABASE_NAME = "history-migration-test"
    }
}
