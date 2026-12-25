/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.backup

import android.content.Context
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.room.RoomDatabase
import app.zen.browser.db.ZenDatabase
import app.zen.browser.model.LoginException
import app.zen.browser.gecko.EngineConfig
import app.zen.browser.prefs.PASSCODE_UNREADABLE
import app.zen.browser.prefs.PrefKeys
import app.zen.browser.prefs.PreferencesRepository
import app.zen.browser.prefs.readPasscodeFailClosed
import app.zen.browser.privacy.ExitClearItem
import app.zen.browser.ui.main.MAX_DESKTOP_SITES
import app.zen.browser.ui.main.PRIVATE_LOCK
import app.zen.browser.ui.main.parseDesktopSites
import java.io.DataInputStream
import java.io.File
import kotlinx.coroutines.flow.first

/**
 * Turns the files of a backup into a database and settings this phone can start from. A backup file can come from
 * anyone, so its database is never put in place itself: once it has passed [checkDatabase], known columns of known
 * tables are copied as plain values into a new database made by this app. Nothing the app uses changes here: the result
 * waits in [DbBackup.ownRestoreDir] for the next start.
 */
object BackupRestore {
    private const val SOURCE = "restore-source.db"
    private const val FRESH = "restore-fresh.db"
    /** Longer texts are cut, longer addresses dropped: Android cannot read a row over 2 MB. */
    private const val MAX_TEXT = 32_000
    private const val MAX_HOST = 253
    /** Every tab and group is loaded at start: a file made to choke the app stops here. */
    private const val MAX_LISTED = 10_000
    /** Far above any count or position the app stores, and safe to add to as an Int. */
    private const val MAX_NUMBER = 1_000_000_000
    /** Epoch milliseconds. One in the future would never expire, and the app calculates with them. */
    private val TIMES = setOf("closedAt", "createdAt", "lastAccessed", "lastVisitedAt")

    private fun damaged(cause: Throwable? = null): Nothing = throw BackupException(BackupError.DAMAGED, cause)

    private fun web(column: String) =
        "((`$column` LIKE 'http://%' OR `$column` LIKE 'https://%') AND length(`$column`) <= $MAX_TEXT)"

    /** The app only makes UUIDs. Ids name files (thumbnails) and locks, so a row with any other text is not taken over. */
    private fun plainId(column: String) = "CAST(`$column` AS TEXT)".let { "(length($it) BETWEEN 1 AND 64 AND $it NOT GLOB '*[^A-Za-z0-9-]*')" }

    /** A tab of a group that is not taken over goes with it. */
    private val PLAIN_TAB_IDS = "${plainId("id")} AND (coalesce(parentId, '') = '' OR ${plainId("parentId")})"

    /**
     * What a backup brings back, with the rows that are allowed. The other tables are not copied: `logins` and
     * `download_jobs` belong to this phone, and nothing writes the rest yet (add a table here once a feature uses it).
     * Only web addresses: a tab may otherwise open this app's own files.
     */
    internal val TABLES = mapOf(
        "tab_folders" to "${plainId("id")} AND CAST(id AS TEXT) != '$PRIVATE_LOCK'",
        "tabs" to "$PLAIN_TAB_IDS AND CAST(isIncognito AS INTEGER) = 0 AND (${web("url")} OR url IN ('', 'about:blank'))",
        "bookmark_folders" to plainId("id"),
        "bookmarks" to web("url"),
        "history" to web("url"),
        "recently_closed" to "$PLAIN_TAB_IDS AND ${web("url")}",
        "login_exceptions" to web("origin"),
    )
    /** A saved page history can name any address with any rights, so a closed tab reopens at its address instead. */
    private val EMPTIED = setOf("sessionState", "customStyles", "faviconUrl")

    /** The no-op handler matters: the default one deletes a file it finds corrupt and reopens an empty one. */
    private fun openRaw(file: File): SQLiteDatabase = SQLiteDatabase.openDatabase(
        file.path, null, SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS, DatabaseErrorHandler { },
    )

    private fun open(context: Context, name: String): ZenDatabase =
        ZenDatabase.builder(context, name).setJournalMode(RoomDatabase.JournalMode.TRUNCATE).build()

    /** Deletes what a check or a restore that was given up left behind. */
    fun discard(context: Context) {
        context.deleteDatabase(SOURCE)
        context.deleteDatabase(FRESH)
        DbBackup.workDir(context).deleteRecursively()
    }

    /**
     * Takes the unpacked [file] and leaves it, checked and migrated to this app's schema, for [prepare]. Throws a
     * [BackupException] when it is not a database this app could have made.
     */
    fun checkDatabase(context: Context, file: File, live: ZenDatabase) {
        try {
            val magic = ByteArray(16)
            DataInputStream(file.inputStream()).use { it.readFully(magic) }
            if (!magic.contentEquals("SQLite format 3\u0000".toByteArray())) damaged()
            val current = live.openHelper.readableDatabase
            val known = current.query("SELECT name FROM sqlite_master WHERE type = 'table'").use { cursor ->
                generateSequence { if (cursor.moveToNext()) cursor.getString(0) else null }.toSet()
            } + setOf("sqlite_sequence", "sqlite_stat1", "sqlite_stat4")
            openRaw(file).use { db ->
                if (db.version !in 1..current.version) damaged()
                db.rawQuery("SELECT type, name, sql FROM sqlite_master", null).use { cursor ->
                    while (cursor.moveToNext()) when (cursor.getString(0)) {
                        "index" -> Unit
                        "table" -> if (cursor.getString(1) !in known || cursor.getString(2).orEmpty().contains("VIRTUAL TABLE", ignoreCase = true)) damaged()
                        else -> damaged() // triggers and views run code of their own
                    }
                }
                db.rawQuery("PRAGMA integrity_check(1)", null).use { if (!it.moveToFirst() || it.getString(0) != "ok") damaged() }
                // Without Room's own note about the schema, opening the file makes Room compare every table with ours.
                db.execSQL("DROP TABLE IF EXISTS room_master_table")
            }
            context.deleteDatabase(SOURCE)
            val source = context.getDatabasePath(SOURCE)
            source.parentFile?.mkdirs()
            file.copyTo(source, overwrite = true)
            file.delete()
            open(context, SOURCE).let { try { it.openHelper.writableDatabase } finally { it.close() } }
        } catch (error: BackupException) {
            throw error
        } catch (error: Exception) {
            damaged(error)
        }
    }

    /** Whether what [checkDatabase] left has locked groups. Without a passcode here [prepare] leaves them out: nothing would lock them. */
    fun hasLockedGroups(context: Context): Boolean = openRaw(context.getDatabasePath(SOURCE)).use { db ->
        db.rawQuery("SELECT 1 FROM tab_folders WHERE CAST(isLocked AS INTEGER) != 0 LIMIT 1", null).use { it.moveToFirst() }
    }

    /**
     * Builds the new database and settings from what [checkDatabase] left and the unpacked [settings], and hands them to
     * the next start. This phone keeps its saved passwords, "never save" sites, stopped downloads, passcode and
     * onboarding state.
     */
    suspend fun prepare(context: Context, settings: File, live: ZenDatabase, prefs: PreferencesRepository) {
        val ready = File(DbBackup.workDir(context), "ready").apply { deleteRecursively(); check(mkdirs()) { "No room for the restore" } }
        // Settings that cannot be read may hide a passcode, and a restore must never remove the lock.
        val passcode = prefs.readPasscodeFailClosed()
        check(passcode != PASSCODE_UNREADABLE) { "The current passcode cannot be read" }
        buildSettings(settings, File(ready, DbBackup.PREFERENCES_NAME), passcode, prefs.get(PrefKeys.LOCK_ALL_PRIVATE_TABS, true))
        buildDatabase(context, live, File(ready, DbBackup.DB_NAME), passcode)
        val pending = DbBackup.ownRestoreDir(context)
        pending.deleteRecursively()
        // One rename, so the next start sees both files or none.
        check(ready.renameTo(pending)) { "Could not hand over the restore" }
    }

    private suspend fun buildDatabase(context: Context, live: ZenDatabase, target: File, passcode: String) {
        context.deleteDatabase(FRESH)
        val fresh = open(context, FRESH)
        try {
            fresh.openHelper.writableDatabase
            live.loginDao().getAll().forEach { fresh.loginDao().put(it) }
            live.loginDao().observeExceptions().first().forEach { fresh.loginDao().addException(LoginException(it)) }
            live.downloadJobDao().observeAll().first().forEach { fresh.downloadJobDao().upsert(it) }
        } finally {
            fresh.close()
        }
        val file = context.getDatabasePath(FRESH)
        openRaw(file).use { db ->
            db.execSQL("ATTACH DATABASE ? AS source", arrayOf(context.getDatabasePath(SOURCE).path))
            for ((table, allowed) in TABLES) copyTable(db, table, allowed)
            if (passcode.isEmpty()) {
                val locked = "SELECT id FROM main.tab_folders WHERE isLocked != 0"
                for (table in listOf("tabs", "recently_closed")) db.execSQL("DELETE FROM main.`$table` WHERE parentId IN ($locked)")
                db.execSQL("DELETE FROM main.tab_folders WHERE isLocked != 0")
                db.execSQL("VACUUM") // nothing deleted lingers in free pages
            }
            for (table in listOf("tabs", "tab_folders", "bookmark_folders", "recently_closed")) {
                db.rawQuery("SELECT COUNT(*) FROM main.`$table`", null).use { if (it.moveToFirst() && it.getInt(0) > MAX_LISTED) damaged() }
            }
        }
        file.copyTo(target, overwrite = true)
        context.deleteDatabase(FRESH)
        context.deleteDatabase(SOURCE)
    }

    /**
     * Casts every value to the type its column promises: a file may hold a blob where the app reads a text, and crash it.
     * Numbers are brought into the range the app itself would store.
     */
    private fun copyTable(db: SQLiteDatabase, table: String, allowed: String) {
        val columns = db.rawQuery("PRAGMA main.table_info(`$table`)", null).use { cursor ->
            generateSequence { if (cursor.moveToNext()) cursor.getString(1) to cursor.getString(2) else null }.toMap()
        }
        val now = System.currentTimeMillis()
        val values = columns.map { (name, type) ->
            when {
                name in EMPTIED -> "NULL"
                name == "homeUrl" -> "CASE WHEN ${web(name)} THEN CAST(`$name` AS TEXT) END"
                type == "TEXT" -> "substr(CAST(`$name` AS TEXT), 1, $MAX_TEXT)"
                name == "isLocked" -> "CAST(`$name` AS INTEGER) != 0" // some queries ask for exactly 1
                name in TIMES -> "max(0, min($now, CAST(`$name` AS INTEGER)))"
                type == "INTEGER" -> "max(-$MAX_NUMBER, min($MAX_NUMBER, CAST(`$name` AS INTEGER)))"
                else -> "CAST(`$name` AS $type)"
            }
        }
        db.execSQL(
            "INSERT OR IGNORE INTO main.`$table` (${columns.keys.joinToString { "`$it`" }}) " +
                "SELECT ${values.joinToString()} FROM source.`$table` WHERE $allowed",
        )
    }

    /** A new settings file: the known settings of [source], and this phone's lock. */
    internal fun buildSettings(source: File, target: File, passcode: String, lockAllPrivate: Boolean) {
        val restored: Map<Preferences.Key<*>, Any> = if (!source.isFile) emptyMap() else try {
            DbBackup.withPreferences(source) { store -> store.data.first().asMap() }
        } catch (error: Exception) {
            damaged(error)
        }
        DbBackup.withPreferences(target) { store ->
            store.edit { settings ->
                for ((key, value) in restored) {
                    if (!isRestorable(key.name, value)) continue
                    when (value) {
                        is String -> settings[stringPreferencesKey(key.name)] = restoredText(key.name, value)
                        is Boolean -> settings[booleanPreferencesKey(key.name)] = value
                        is Int -> settings[intPreferencesKey(key.name)] = value
                        // Only CLEAR_ON_EXIT_DATA gets here (isRestorable).
                        is Set<*> -> settings[stringSetPreferencesKey(key.name)] = ExitClearItem.entries.map { it.pref }.filter { it in value }.toSet()
                    }
                }
                settings[booleanPreferencesKey(PrefKeys.ONBOARDING_DONE)] = true
                if (passcode.isNotEmpty()) {
                    settings[stringPreferencesKey(PrefKeys.PRIVATE_TABS_PASSCODE)] = passcode
                    settings[booleanPreferencesKey(PrefKeys.LOCK_ALL_PRIVATE_TABS)] = lockAllPrivate
                }
            }
        }
    }

    /** No longer than the app itself would write it: the Desktop site list is read on every page load. */
    internal fun restoredText(key: String, value: String): String =
        if (key == PrefKeys.DESKTOP_SITES) parseDesktopSites(value).filter { it.length <= MAX_HOST }.takeLast(MAX_DESKTOP_SITES).joinToString("\n")
        else value.take(MAX_TEXT)

    /** Known names with the type the app reads; another type under a known name would crash it. */
    internal fun isRestorable(key: String, value: Any): Boolean = when (value) {
        is String -> key in TEXTS
        is Boolean -> key in SWITCHES
        is Int -> when (key) {
            PrefKeys.COLOUR_GRAIN -> value in 0..100
            PrefKeys.FONT_SCALE_PERCENT -> value in EngineConfig.MIN_FONT_PERCENT..EngineConfig.MAX_FONT_PERCENT
            else -> false
        }
        is Set<*> -> key == PrefKeys.CLEAR_ON_EXIT_DATA
        else -> false
    }

    private val TEXTS = setOf(
        PrefKeys.SEARCH_ENGINE, PrefKeys.SEARCH_CUSTOM_TEMPLATE, PrefKeys.OPEN_LINKS_IN_APPS, PrefKeys.THEME, PrefKeys.PALETTE, PrefKeys.COLOUR_DOTS, PrefKeys.NEW_TAB_PAGE,
        PrefKeys.TOOLBAR_POSITION, PrefKeys.TOOLBAR_MODE, PrefKeys.MODS_TOOLBAR_HEIGHT, PrefKeys.MODS_ADDRESS_SHAPE,
        PrefKeys.MODS_READER_FONT, PrefKeys.MODS_READER_SPACING, PrefKeys.MODS_READER_WIDTH, PrefKeys.BOOKMARKS_NEWTAB_FOLDER,
        PrefKeys.BOOKMARKS_LAST_FOLDER, PrefKeys.CLOSE_TAB_BEHAVIOR, PrefKeys.TAB_VIEW, PrefKeys.CLOSE_INACTIVE_TABS,
        PrefKeys.TRACKING_PROTECTION, PrefKeys.COOKIE_POLICY, PrefKeys.DESKTOP_SITES,
    )
    private val SWITCHES = setOf(
        PrefKeys.PLAY_MEDIA_IN_BACKGROUND, PrefKeys.OFFER_TRANSLATION, PrefKeys.HIDE_TOOLBAR_WHILE_SCROLLING,
        PrefKeys.FULLSCREEN_BROWSING, PrefKeys.TAB_SWIPE, PrefKeys.TAB_SWIPE_HINT_SEEN, PrefKeys.COMPACT_HINT_SEEN,
        PrefKeys.TOOLBAR_MODE_MIGRATED, PrefKeys.MODS_PULL_TO_REFRESH, PrefKeys.MODS_HAPTICS, PrefKeys.HTTPS_ONLY,
        PrefKeys.GLOBAL_PRIVACY_CONTROL, PrefKeys.SAVE_PASSWORDS, PrefKeys.AUTOFILL_LOGINS, PrefKeys.ANDROID_AUTOFILL,
        PrefKeys.CLEAR_ON_EXIT, PrefKeys.FONT_FOLLOW_SYSTEM, PrefKeys.FORCE_ZOOM, PrefKeys.REDUCE_MOTION, PrefKeys.CHECK_FOR_UPDATES,
    )
}
