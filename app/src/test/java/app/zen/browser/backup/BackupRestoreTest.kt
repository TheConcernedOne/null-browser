/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.backup

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.lifecycle.LiveData
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import app.zen.browser.db.ZenDatabase
import app.zen.browser.model.Bookmark
import app.zen.browser.model.DownloadJob
import app.zen.browser.model.DownloadJobState
import app.zen.browser.model.LoginException
import app.zen.browser.model.SavedLogin
import app.zen.browser.model.Tab
import app.zen.browser.model.TabFolder
import app.zen.browser.model.toRecentlyClosed
import app.zen.browser.prefs.PASSCODE_UNREADABLE
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.prefs.PreferencesRepository
import app.zen.browser.ui.main.PRIVATE_LOCK
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A backup file can come from anyone: only checked, known data gets through, and what belongs to this phone stays. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class BackupRestoreTest {
    @get:Rule val tmp = TemporaryFolder()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var live: ZenDatabase

    private class FakePrefs(private val values: Map<String, Any> = emptyMap(), private val readable: Boolean = true) : PreferencesRepository {
        override fun <T> observe(key: String, defaultValue: T): LiveData<T> = throw UnsupportedOperationException()
        override suspend fun <T> update(key: String, value: T) { throw UnsupportedOperationException() }
        @Suppress("UNCHECKED_CAST")
        override suspend fun <T> get(key: String, defaultValue: T): T = values[key] as T? ?: defaultValue
        override suspend fun <T> getOrNull(key: String, defaultValue: T): T? = if (readable) get(key, defaultValue) else null
    }

    @Before fun open() {
        live = Room.inMemoryDatabaseBuilder(context, ZenDatabase::class.java).allowMainThreadQueries().build()
    }

    @After fun close() {
        live.close()
        BackupRestore.discard(context)
        DbBackup.ownRestoreDir(context).deleteRecursively()
        context.deleteDatabase("made.db")
    }

    /** A database as an export holds it, then changed by [sql]. */
    private suspend fun database(sql: List<String> = emptyList(), fill: suspend (ZenDatabase) -> Unit = {}): File {
        context.deleteDatabase("made.db")
        val made = ZenDatabase.builder(context, "made.db").setJournalMode(RoomDatabase.JournalMode.TRUNCATE).build()
        made.openHelper.writableDatabase
        fill(made)
        made.close()
        val source = context.getDatabasePath("made.db")
        if (sql.isNotEmpty()) SQLiteDatabase.openDatabase(source.path, null, SQLiteDatabase.OPEN_READWRITE).use { db -> sql.forEach(db::execSQL) }
        return source.copyTo(File(tmp.newFolder(), DbBackup.DB_NAME))
    }

    private fun assertDamaged(name: String, file: File) = assertEquals(
        name, BackupError.DAMAGED,
        assertThrows(name, BackupException::class.java) { BackupRestore.checkDatabase(context, file, live) }.error,
    )

    private suspend fun restore(file: File, settings: File = File(tmp.root, "none.preferences_pb"), prefs: PreferencesRepository = FakePrefs()): File {
        BackupRestore.checkDatabase(context, file, live)
        BackupRestore.prepare(context, settings, live, prefs)
        return File(DbBackup.ownRestoreDir(context), DbBackup.DB_NAME)
    }

    private fun column(file: File, sql: String): List<String?> =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery(sql, null).use { cursor -> List(cursor.count) { cursor.moveToNext(); cursor.getString(0) } }
        }

    @Test fun databasesThisAppNeverMadeAreRefused() = runTest {
        assertDamaged("not SQLite", tmp.newFile().apply { writeText("hello ".repeat(100)) })
        assertDamaged("empty", tmp.newFile())
        assertDamaged("no version", database(listOf("PRAGMA user_version = 0")))
        assertDamaged("newer version", database(listOf("PRAGMA user_version = 99")))
        assertDamaged("trigger", database(listOf("CREATE TRIGGER t AFTER INSERT ON tabs BEGIN DELETE FROM logins; END")))
        assertDamaged("view", database(listOf("CREATE VIEW v AS SELECT * FROM tabs")))
        assertDamaged("unknown table", database(listOf("CREATE TABLE extra (a TEXT)")))
        assertDamaged("missing table", database(listOf("DROP TABLE history")))
        assertDamaged("other columns", database(listOf("ALTER TABLE history ADD COLUMN extra TEXT")))
        val broken = database(fill = { made -> repeat(200) { made.bookmarkDao().add(Bookmark("https://example.com/$it", "title $it ".repeat(20), 1)) } })
        broken.writeBytes(broken.readBytes().also { bytes -> for (i in 8192 until bytes.size step 3) bytes[i] = 7 })
        assertDamaged("corrupt pages", broken)
        assertFalse("nothing waits for the next start", DbBackup.ownRestoreDir(context).exists())
    }

    @Test fun everythingInTheBackupComesBack() = runTest {
        val restored = restore(database { made ->
            made.folderDao().insertFolder(TabFolder(id = "g", title = "Work", isLocked = true))
            made.tabDao().insertTab(Tab(id = "t", parentId = "g", title = "Page", url = "https://example.com/", homeUrl = "https://example.com/home"))
            made.tabDao().insertTab(Tab(id = "blank"))
            made.bookmarkDao().createFolder("Reading", 5)
            made.bookmarkDao().add(Bookmark("https://example.com/a", "A", 5, made.bookmarkDao().folders().single().id))
        }, prefs = FakePrefs(mapOf(PrefKeys.PRIVATE_TABS_PASSCODE to "mine")))
        assertEquals(listOf("https://example.com/", "about:blank"), column(restored, "SELECT url FROM tabs ORDER BY title DESC"))
        assertEquals(listOf("https://example.com/home"), column(restored, "SELECT homeUrl FROM tabs WHERE id = 't'"))
        assertEquals(listOf("Work"), column(restored, "SELECT f.title FROM tabs t JOIN tab_folders f ON f.id = t.parentId AND f.isLocked = 1"))
        assertEquals(listOf("Reading"), column(restored, "SELECT f.name FROM bookmarks b JOIN bookmark_folders f ON f.id = b.folderId"))
        assertEquals(listOf("7"), column(restored, "PRAGMA user_version"))
        assertTrue(File(DbBackup.ownRestoreDir(context), DbBackup.PREFERENCES_NAME).isFile)
        assertFalse("no copy of the backup stays behind", context.getDatabasePath("restore-source.db").exists())
    }

    @Test fun hostileRowsAreDroppedOrMadeHarmless() = runTest {
        fun tab(id: String, url: String, extra: String = "") =
            "INSERT INTO tabs SELECT '$id', workspaceId, parentId, title, $url, 'https://t.example/i.png', isPinned, ${extra.ifEmpty { "isIncognito" }}, " +
                "isLoading, canGoBack, canGoForward, scrollX, scrollY, zoomLevel, lastAccessed, createdAt, sortOrder, isDiscarded, userAgent, " +
                "'css', isEssential, 'javascript:alert(1)' FROM tabs WHERE id = 'ok'"
        val file = database(
            listOf(
                tab("file", "'file:///data/data/app.zen.browser/databases/zen_browser.db'"),
                tab("res", "'resource://android/assets/x.html'"),
                tab("private", "'https://p.example/'", "1"),
                tab("long", "'https://l.example/' || hex(zeroblob(40000))"),
                tab("web", "'https://w.example/'"),
                "UPDATE tabs SET title = x'00FF', sortOrder = 'many' WHERE id = 'web'",
                "INSERT INTO recently_closed VALUES ('c', NULL, 'closed', 'https://c.example/', NULL, 0, 1, 1, 1, '{\"evil\":1}')",
                "INSERT INTO logins VALUES ('evil', 'https://bank.example', NULL, NULL, 'x', 'y', 1, 1, 1, 1)",
                "INSERT INTO download_jobs VALUES ('evil', 'https://e.example/', 'f', 'm', 'file:///x', 1, 1, NULL, 'PAUSED', 1, NULL, NULL)",
            ),
        ) { it.tabDao().insertTab(Tab(id = "ok", url = "https://ok.example/")) }
        val restored = restore(file)
        assertEquals(listOf("ok", "web"), column(restored, "SELECT id FROM tabs ORDER BY id"))
        assertEquals(listOf("text"), column(restored, "SELECT DISTINCT typeof(title) FROM tabs"))
        assertEquals(listOf("integer"), column(restored, "SELECT DISTINCT typeof(sortOrder) FROM tabs"))
        assertEquals(listOf(null), column(restored, "SELECT coalesce(homeUrl, faviconUrl, customStyles) FROM tabs WHERE id = 'web'"))
        assertEquals("a page history is never taken over", listOf(null), column(restored, "SELECT sessionState FROM recently_closed"))
        assertEquals(emptyList<String>(), column(restored, "SELECT guid FROM logins"))
        assertEquals(emptyList<String>(), column(restored, "SELECT id FROM download_jobs"))
    }

    /** A closing time near the largest number froze the app at every start. */
    @Test fun numbersOutOfRangeAreBroughtBackIntoIt() = runTest {
        val times = listOf("tabs" to "lastAccessed", "tabs" to "createdAt", "tab_folders" to "createdAt", "bookmarks" to "createdAt",
            "bookmark_folders" to "createdAt", "history" to "lastVisitedAt", "recently_closed" to "closedAt",
            "recently_closed" to "lastAccessed", "recently_closed" to "createdAt")
        val numbers = listOf("tabs" to "sortOrder", "tabs" to "scrollY", "tab_folders" to "sortOrder", "bookmark_folders" to "sortOrder",
            "history" to "visitCount", "recently_closed" to "sortOrder")
        suspend fun restoredWith(value: Long) = restore(database((times + numbers).map { (table, column) -> "UPDATE $table SET $column = $value" }) { made ->
            made.folderDao().insertFolder(TabFolder(id = "g", title = "Open"))
            made.tabDao().insertTab(Tab(id = "t"))
            made.bookmarkDao().createFolder("Reading", 5)
            made.bookmarkDao().add(Bookmark("https://example.com/a", "A", 5))
            made.historyDao().recordVisit("https://example.com/", 5)
            made.recentlyClosedDao().insert(listOf(Tab(id = "c", url = "https://example.com/").toRecentlyClosed(5, null)!!))
        })
        fun value(file: File, at: Pair<String, String>) = column(file, "SELECT ${at.second} FROM ${at.first}").single()!!.toLong()
        val start = System.currentTimeMillis()
        val large = restoredWith(Long.MAX_VALUE)
        for (at in times) assertTrue("$at", value(large, at) in start..System.currentTimeMillis())
        for (at in numbers) assertEquals("$at", 1_000_000_000L, value(large, at))
        val small = restoredWith(Long.MIN_VALUE)
        for (at in times) assertEquals("$at", 0L, value(small, at))
        for (at in numbers) assertEquals("$at", -1_000_000_000L, value(small, at))
        val usual = restoredWith(7)
        for (at in times + numbers) assertEquals("$at", 7L, value(usual, at))
    }

    @Test fun thisPhonesPasswordsAndDownloadsStay() = runTest {
        live.loginDao().put(SavedLogin(guid = "mine", origin = "https://example.com", formActionOrigin = null, httpRealm = null,
            username = "me", encryptedPassword = "sealed", timesUsed = 3, timeCreated = 1, timeLastUsed = 2, timePasswordChanged = 1))
        live.loginDao().addException(LoginException("https://never.example"))
        live.downloadJobDao().upsert(DownloadJob(id = "j", url = "https://example.com/f", fileName = "f", mimeType = "m",
            destinationUri = "content://1", totalBytes = null, bytesDone = 1, validator = null, state = DownloadJobState.PAUSED))
        val restored = restore(database { it.loginDao().addException(LoginException("https://other.example")) })
        assertEquals(listOf("sealed"), column(restored, "SELECT encryptedPassword FROM logins"))
        assertEquals(listOf("https://never.example", "https://other.example"), column(restored, "SELECT origin FROM login_exceptions ORDER BY origin"))
        assertEquals(listOf("j"), column(restored, "SELECT id FROM download_jobs"))
        assertEquals("the live data is untouched", 1, live.loginDao().observeAll().first().size)
    }

    private fun settings(file: File, block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) =
        file.also { DbBackup.withPreferences(it) { store -> store.edit(block) } }

    @Test fun onlyKnownSettingsOfTheRightTypeComeBackAndTheLockStays() = runTest {
        val source = settings(File(tmp.newFolder(), "s.preferences_pb")) {
            it[stringPreferencesKey(PrefKeys.THEME)] = "light"
            it[intPreferencesKey(PrefKeys.SEARCH_ENGINE)] = 5
            it[booleanPreferencesKey(PrefKeys.HTTPS_ONLY)] = true
            it[stringPreferencesKey(PrefKeys.PRIVATE_TABS_PASSCODE)] = "theirs"
            it[booleanPreferencesKey(PrefKeys.LOCK_ALL_PRIVATE_TABS)] = true
            it[booleanPreferencesKey(PrefKeys.REMOTE_DEBUGGING)] = true
            it[stringPreferencesKey(PrefKeys.UPDATE_AVAILABLE_URL)] = "https://evil.example/app.apk"
            it[stringPreferencesKey("unknown")] = "x"
        }
        restore(database(), source, FakePrefs(mapOf(PrefKeys.PRIVATE_TABS_PASSCODE to "mine", PrefKeys.LOCK_ALL_PRIVATE_TABS to false)))
        val restored = DbBackup.withPreferences(File(DbBackup.ownRestoreDir(context), DbBackup.PREFERENCES_NAME)) { it.data.first().asMap() }
        assertEquals(
            mapOf(PrefKeys.THEME to "light", PrefKeys.HTTPS_ONLY to true, PrefKeys.PRIVATE_TABS_PASSCODE to "mine",
                PrefKeys.LOCK_ALL_PRIVATE_TABS to false, PrefKeys.ONBOARDING_DONE to true),
            restored.mapKeys { it.key.name },
        )
    }

    @Test fun onlyKnownItemsOfClearOnExitComeBack() = runTest {
        val key = stringSetPreferencesKey(PrefKeys.CLEAR_ON_EXIT_DATA)
        val source = settings(File(tmp.newFolder(), "s.preferences_pb")) { it[key] = setOf("history", "open_tabs", "passwords", "x".repeat(100_000)) }
        restore(database(), source)
        val restored = DbBackup.withPreferences(File(DbBackup.ownRestoreDir(context), DbBackup.PREFERENCES_NAME)) { it.data.first()[key] }
        assertEquals(setOf("history", "open_tabs"), restored)
    }

    /** Else the app would run on half old, half restored data, and a later start would undo what was done with it. */
    @Test fun theAppDoesNotStartOnARestoreThatCannotBeUndone() {
        val database = context.getDatabasePath(DbBackup.DB_NAME).apply { parentFile!!.mkdirs(); writeText("half restored") }
        val settings = File(context.filesDir, DbBackup.PREFERENCES_PATH)
        val marker = File("${database.path}.restore-marker").apply { writeText("true ${database.name}\ntrue ${settings.name}") }
        // A folder that is not empty cannot be replaced by a file: the undoing fails until it is gone.
        File(settings, "in the way").mkdirs()
        File("${database.path}.restore-old").writeText("old database")
        File("${settings.path}.restore-old").writeText("old settings")

        repeat(2) {
            assertThrows(IllegalStateException::class.java) { DbBackup.restorePendingOnStart(context) }
            assertTrue(marker.isFile)
            assertEquals("old settings", File("${settings.path}.restore-old").readText())
        }
        settings.deleteRecursively()
        DbBackup.restorePendingOnStart(context)
        assertEquals("old database", database.readText())
        assertEquals("old settings", settings.readText())
        assertFalse(marker.exists())
    }

    /** Other apps (Android 8 and 9) and a computer can write to that folder. */
    @Test fun pushedFilesDoNotTakeAPasscodeAway() {
        val live = File(context.filesDir, DbBackup.PREFERENCES_PATH)
        val key = stringPreferencesKey(PrefKeys.PRIVATE_TABS_PASSCODE)
        val pushed = File(DbBackup.restoreDir(context), DbBackup.PREFERENCES_NAME)
        fun passcode() = DbBackup.withPreferences(live) { it.data.first()[key] }
        fun push() { settings(pushed) { it[booleanPreferencesKey(PrefKeys.ONBOARDING_DONE)] = true } }

        settings(live) { it[key] = "mine" }
        push()
        DbBackup.restorePendingOnStart(context)
        assertEquals("mine", passcode())

        // A restore that was cut off has the settings aside: nothing to read the passcode from.
        val database = context.getDatabasePath(DbBackup.DB_NAME).apply { parentFile!!.mkdirs() }
        assertTrue(live.renameTo(File("${live.path}.restore-old")))
        File("${database.path}.restore-marker").writeText("true ${live.name}")
        DbBackup.restorePendingOnStart(context)
        assertEquals("mine", passcode())

        settings(live) { it.remove(key) }
        DbBackup.restorePendingOnStart(context)
        assertFalse("without a passcode it is restored", pushed.exists())
    }

    @Test fun aBackupCannotBringItsOwnPasscode() = runTest {
        val source = settings(File(tmp.newFolder(), "s.preferences_pb")) { it[stringPreferencesKey(PrefKeys.PRIVATE_TABS_PASSCODE)] = "theirs" }
        restore(database(), source)
        val restored = DbBackup.withPreferences(File(DbBackup.ownRestoreDir(context), DbBackup.PREFERENCES_NAME)) { it.data.first().asMap() }
        assertEquals(setOf(PrefKeys.ONBOARDING_DONE), restored.keys.map { it.name }.toSet())
    }

    @Test fun nothingIsHandedOverWhenTheRestoreFails() = runTest {
        val unreadable = runCatching { restore(database(), prefs = FakePrefs(readable = false)) }
        assertTrue("a passcode that cannot be read ($PASSCODE_UNREADABLE) must not be dropped", unreadable.isFailure)
        val garbage = File(tmp.newFolder(), "s.preferences_pb").apply { writeBytes(ByteArray(200) { -1 }) }
        assertEquals(BackupError.DAMAGED, (runCatching { restore(database(), garbage) }.exceptionOrNull() as BackupException).error)
        assertFalse(DbBackup.ownRestoreDir(context).exists())
    }

    /** A new table or setting must be added to the restore, or to these lists of what is left out on purpose. */
    @Test fun everyTableAndSettingIsDecidedOn() {
        val tables = live.openHelper.readableDatabase.query("SELECT name FROM sqlite_master WHERE type = 'table'").use { cursor ->
            List(cursor.count) { cursor.moveToNext(); cursor.getString(0) }
        }.filterNot { it.startsWith("sqlite_") || it == "room_master_table" || it == "android_metadata" }.toSet()
        val leftOutTables = setOf("logins", "download_jobs", "workspaces", "mods", "boosts", "spaceroutingrules", "livefoldersources", "extensions")
        assertEquals(tables, BackupRestore.TABLES.keys + leftOutTables)

        val keys = PrefKeys::class.java.declaredFields.filter { it.type == String::class.java }.map { it.isAccessible = true; it.get(null) as String }.toSet()
        assertTrue(keys.size > 40)
        val leftOut = setOf(
            PrefKeys.ONBOARDING_DONE, PrefKeys.PRIVATE_TABS_PASSCODE, PrefKeys.LOCK_ALL_PRIVATE_TABS, PrefKeys.REMOTE_DEBUGGING,
            PrefKeys.UPDATES_LAST_ATTEMPT, PrefKeys.UPDATE_AVAILABLE_TAG, PrefKeys.UPDATE_AVAILABLE_URL, PrefKeys.UPDATES_NOTIFIED_TAG,
            PrefKeys.EXTENSIONS_LAST_UPDATE_ATTEMPT, PrefKeys.ACTIVE_WORKSPACE,
        )
        val restorable = keys.filter { key -> listOf("x", true, 100, setOf("x")).any { BackupRestore.isRestorable(key, it) } }.toSet()
        assertEquals(keys, restorable + leftOut)
        assertEquals(emptySet<String>(), restorable intersect leftOut)
    }

    @Test
    fun `texts are restored no longer than the app writes them`() {
        val sites = (1..600).map { "site$it.example" }
        val list = BackupRestore.restoredText(PrefKeys.DESKTOP_SITES, (listOf("x".repeat(100_000)) + sites).joinToString("\n"))
        assertEquals(sites.takeLast(500), list.split("\n"))
        assertEquals("dark", BackupRestore.restoredText(PrefKeys.THEME, "dark"))
        assertEquals(32_000, BackupRestore.restoredText(PrefKeys.SEARCH_CUSTOM_TEMPLATE, "x".repeat(1_000_000)).length)
    }

    @Test
    fun `numbers outside what the app clamps to are not restored`() {
        for (grain in listOf(0, 100)) assertTrue(BackupRestore.isRestorable(PrefKeys.COLOUR_GRAIN, grain))
        for (grain in listOf(-1, 101)) assertFalse(BackupRestore.isRestorable(PrefKeys.COLOUR_GRAIN, grain))
        for (font in listOf(50, 200)) assertTrue(BackupRestore.isRestorable(PrefKeys.FONT_SCALE_PERCENT, font))
        for (font in listOf(49, 201, 0)) assertFalse(BackupRestore.isRestorable(PrefKeys.FONT_SCALE_PERCENT, font))
    }

    /** A tab's id names its picture file, and a group's id names its lock. */
    @Test fun rowsWithIdsTheAppNeverMakesAreDropped() = runTest {
        val uuid = "0b5e2c1a-7d3f-4a52-9c1e-8f6a2b3c4d5e"
        val hostile = listOf("../../databases/zen_browser", "a/b", "a\\b", "..", "", "a b", "x".repeat(65))
        val restored = restore(database { made ->
            for (id in hostile + uuid) {
                made.tabDao().insertTab(Tab(id = id))
                made.tabDao().insertTab(Tab(id = "in${hostile.indexOf(id)}", parentId = id))
                made.folderDao().insertFolder(TabFolder(id = id, title = "g"))
                made.recentlyClosedDao().insert(listOf(Tab(id = id, url = "https://example.com/").toRecentlyClosed(1, null)!!))
            }
            made.folderDao().insertFolder(TabFolder(id = PRIVATE_LOCK, title = "g"))
        })
        assertEquals(listOf(uuid), column(restored, "SELECT id FROM tab_folders"))
        assertEquals(listOf(uuid), column(restored, "SELECT id FROM recently_closed"))
        // An empty group id reads as no group; a tab of any other dropped group goes with it.
        assertEquals(setOf(uuid, "in-1", "in${hostile.indexOf("")}"), column(restored, "SELECT id FROM tabs").toSet())
    }

    @Test fun lockedGroupsAreLeftOutWhereNothingWouldLockThem() = runTest {
        suspend fun backup() = database { made ->
            made.folderDao().insertFolder(TabFolder(id = "secret", title = "Secret", isLocked = true))
            made.folderDao().insertFolder(TabFolder(id = "open", title = "Open"))
            made.tabDao().insertTab(Tab(id = "s", parentId = "secret", url = "https://secret.example/"))
            made.tabDao().insertTab(Tab(id = "o", parentId = "open"))
            made.tabDao().insertTab(Tab(id = "none"))
            made.recentlyClosedDao().insert(listOf(Tab(id = "c", parentId = "secret", url = "https://secret.example/c").toRecentlyClosed(1, null)!!))
        }
        val unlocked = restore(backup())
        assertEquals(listOf("open"), column(unlocked, "SELECT id FROM tab_folders"))
        assertEquals(listOf("none", "o"), column(unlocked, "SELECT id FROM tabs ORDER BY id"))
        assertEquals(emptyList<String>(), column(unlocked, "SELECT id FROM recently_closed"))
        assertFalse("nor in free pages", unlocked.readBytes().toString(Charsets.ISO_8859_1).contains("secret.example"))

        val locked = restore(backup(), prefs = FakePrefs(mapOf(PrefKeys.PRIVATE_TABS_PASSCODE to "mine")))
        assertEquals(listOf("open", "secret"), column(locked, "SELECT id FROM tab_folders ORDER BY id"))
        assertEquals(listOf("none", "o", "s"), column(locked, "SELECT id FROM tabs ORDER BY id"))
        assertEquals(listOf("c"), column(locked, "SELECT id FROM recently_closed"))
    }

    /** Some queries ask for exactly 1, so any other "true" would show a locked group. */
    @Test fun aLockIsOneOrZero() = runTest {
        val file = database(listOf("UPDATE tab_folders SET isLocked = 7")) { it.folderDao().insertFolder(TabFolder(id = "secret", title = "Secret", isLocked = true)) }
        val restored = restore(file, prefs = FakePrefs(mapOf(PrefKeys.PRIVATE_TABS_PASSCODE to "mine")))
        assertEquals(listOf("1"), column(restored, "SELECT isLocked FROM tab_folders"))
    }

    @Test fun tooManyClosedTabsAreRefused() = runTest {
        val file = database(listOf(
            "WITH RECURSIVE n(i) AS (SELECT 1 UNION ALL SELECT i + 1 FROM n WHERE i <= 10000) INSERT INTO recently_closed " +
                "SELECT 'c' || i, NULL, 'closed', 'https://c.example/', NULL, 0, 1, 1, 1, NULL FROM n",
        ))
        assertEquals(BackupError.DAMAGED, (runCatching { restore(file) }.exceptionOrNull() as? BackupException)?.error)
    }

    /** For the line in the confirm dialog. */
    @Test fun lockedGroupsAreNoticedBeforeTheRestore() = runTest {
        BackupRestore.checkDatabase(context, database { it.folderDao().insertFolder(TabFolder(id = "g", title = "Open")) }, live)
        assertFalse(BackupRestore.hasLockedGroups(context))
        BackupRestore.checkDatabase(context, database { it.folderDao().insertFolder(TabFolder(id = "g", title = "Secret", isLocked = true)) }, live)
        assertTrue(BackupRestore.hasLockedGroups(context))
    }
}
