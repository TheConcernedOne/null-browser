/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import app.zen.browser.model.Boost
import app.zen.browser.model.Bookmark
import app.zen.browser.model.BookmarkFolder
import app.zen.browser.model.DownloadJob
import app.zen.browser.model.Extension
import app.zen.browser.model.HistoryEntry
import app.zen.browser.model.LiveFolderSource
import app.zen.browser.model.Mod
import app.zen.browser.model.RecentlyClosedTab
import app.zen.browser.model.SpaceRoutingRule
import app.zen.browser.model.SplitPane
import app.zen.browser.model.SplitViewState
import app.zen.browser.model.Tab
import app.zen.browser.model.TabFolder
import app.zen.browser.model.Workspace
import kotlinx.datetime.Instant
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Database(
    entities = [
        Tab::class,
        TabFolder::class,
        Workspace::class,
        Mod::class,
        Boost::class,
        SpaceRoutingRule::class,
        LiveFolderSource::class,
        Extension::class,
        HistoryEntry::class,
        Bookmark::class,
        BookmarkFolder::class,
        app.zen.browser.model.SavedLogin::class,
        app.zen.browser.model.LoginException::class,
        RecentlyClosedTab::class,
        DownloadJob::class,
    ],
    version = 7,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class ZenDatabase : RoomDatabase() {
    abstract fun tabDao(): TabDao
    abstract fun folderDao(): FolderDao
    abstract fun workspaceDao(): WorkspaceDao
    abstract fun modDao(): ModDao
    abstract fun boostDao(): BoostDao
    abstract fun spaceRoutingDao(): SpaceRoutingDao
    abstract fun liveFolderDao(): LiveFolderDao
    abstract fun extensionDao(): ExtensionDao
    abstract fun historyDao(): HistoryDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun loginDao(): LoginDao
    abstract fun recentlyClosedDao(): RecentlyClosedDao
    abstract fun downloadJobDao(): DownloadJobDao

    companion object {
        @Volatile private var INSTANCE: ZenDatabase? = null

        fun getInstance(context: Context): ZenDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = builder(context, "zen_browser.db").build()
                INSTANCE = instance
                instance
            }
        }

        /** Also opens a restored copy (backup/BackupRestore.kt), so both go through the same migrations. */
        internal fun builder(context: Context, name: String): RoomDatabase.Builder<ZenDatabase> =
            Room.databaseBuilder(context.applicationContext, ZenDatabase::class.java, name)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)

        internal val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE `tab_folders` ADD COLUMN `isLocked` INTEGER NOT NULL DEFAULT 0")
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `recently_closed` (`id` TEXT NOT NULL, `parentId` TEXT, `title` TEXT NOT NULL, " +
                        "`url` TEXT NOT NULL, `userAgent` TEXT, `sortOrder` INTEGER NOT NULL, `lastAccessed` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, `closedAt` INTEGER NOT NULL, `sessionState` TEXT, PRIMARY KEY(`id`))"
                )
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `download_jobs` (`id` TEXT NOT NULL, `url` TEXT NOT NULL, `fileName` TEXT NOT NULL, " +
                        "`mimeType` TEXT NOT NULL, `destinationUri` TEXT NOT NULL, `totalBytes` INTEGER, `bytesDone` INTEGER NOT NULL, " +
                        "`validator` TEXT, `state` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                        "`sourceTabId` TEXT, `sourceGroupId` TEXT, PRIMARY KEY(`id`))"
                )
            }
        }

        internal val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `bookmark_folders` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                        "`sortOrder` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_bookmark_folders_sortOrder` ON `bookmark_folders` (`sortOrder`)")
                database.execSQL("ALTER TABLE `bookmarks` ADD COLUMN `folderId` TEXT")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_bookmarks_folderId` ON `bookmarks` (`folderId`)")
            }
        }

        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE `tabs` ADD COLUMN `isEssential` INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE `tabs` ADD COLUMN `homeUrl` TEXT")
            }
        }

        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `logins` (`guid` TEXT NOT NULL, `origin` TEXT NOT NULL, " +
                        "`formActionOrigin` TEXT, `httpRealm` TEXT, `username` TEXT NOT NULL, " +
                        "`encryptedPassword` TEXT NOT NULL, `timesUsed` INTEGER NOT NULL, `timeCreated` INTEGER NOT NULL, " +
                        "`timeLastUsed` INTEGER NOT NULL, `timePasswordChanged` INTEGER NOT NULL, PRIMARY KEY(`guid`))"
                )
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_logins_origin` ON `logins` (`origin`)")
                database.execSQL("CREATE TABLE IF NOT EXISTS `login_exceptions` (`origin` TEXT NOT NULL, PRIMARY KEY(`origin`))")
            }
        }

        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `history` (`url` TEXT NOT NULL, `title` TEXT, " +
                        "`lastVisitedAt` INTEGER NOT NULL, `visitCount` INTEGER NOT NULL, PRIMARY KEY(`url`))"
                )
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_history_lastVisitedAt` ON `history` (`lastVisitedAt`)")
            }
        }

        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `bookmarks` (`url` TEXT NOT NULL, `title` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, PRIMARY KEY(`url`))"
                )
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_bookmarks_createdAt` ON `bookmarks` (`createdAt`)")
            }
        }
    }
}
