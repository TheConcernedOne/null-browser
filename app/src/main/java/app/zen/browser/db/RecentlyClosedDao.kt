/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import app.zen.browser.model.RecentlyClosedTab
import app.zen.browser.model.Tab
import kotlinx.coroutines.flow.Flow

@Dao
interface RecentlyClosedDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tabs: List<RecentlyClosedTab>)

    /** As [TabDao.closeTab], here so that [close] is one write. */
    @Query("DELETE FROM tabs WHERE id = :id AND isEssential = 0")
    suspend fun closeOpen(id: String): Int

    /** As [DownloadJobDao.keepSourceGroups], for the same reason. */
    @Query(KEEP_SOURCE_GROUPS)
    suspend fun keepSourceGroups()

    @Transaction
    suspend fun close(rows: List<RecentlyClosedTab>, openIds: List<String>, limit: Int, olderThan: Long) {
        insert(rows)
        keepSourceGroups()
        openIds.forEach { closeOpen(it) }
        prune(limit, olderThan)
    }

    /** A row that is still there became an Essential instead of closing, and stays as it is. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun openMissing(tabs: List<Tab>)

    @Transaction
    suspend fun reopen(tabs: List<Tab>) {
        openMissing(tabs)
        deleteIds(tabs.map { it.id })
    }

    /** Newest close first; within one batch, the most recently used tab first. */
    @Query("SELECT * FROM recently_closed ORDER BY closedAt DESC, lastAccessed DESC, id ASC")
    fun observeAll(): Flow<List<RecentlyClosedTab>>

    @Query("SELECT * FROM recently_closed WHERE id = :id")
    suspend fun get(id: String): RecentlyClosedTab?

    @Query("SELECT id FROM recently_closed")
    suspend fun ids(): List<String>

    @Query("SELECT id FROM recently_closed WHERE closedAt >= :since")
    suspend fun idsSince(since: Long): List<String>

    /** Every row with its page history: only for a delete-by-address, which has to look inside the history. */
    @Query("SELECT * FROM recently_closed")
    suspend fun all(): List<RecentlyClosedTab>

    @Query("DELETE FROM recently_closed WHERE id IN (:ids)")
    suspend fun deleteIds(ids: List<String>): Int

    /** The row stays and reopens at its address. */
    @Query("UPDATE recently_closed SET sessionState = NULL WHERE id = :id")
    suspend fun dropState(id: String): Int

    @Query("DELETE FROM recently_closed WHERE id = :id")
    suspend fun delete(id: String): Int

    /** Keeps the newest [limit] rows closed at [olderThan] or later. */
    @Query("""
        DELETE FROM recently_closed WHERE closedAt < :olderThan OR id NOT IN
            (SELECT id FROM recently_closed ORDER BY closedAt DESC, lastAccessed DESC, id ASC LIMIT :limit)
    """)
    suspend fun prune(limit: Int, olderThan: Long): Int

    /** With one page deleted from history. */
    @Query("DELETE FROM recently_closed WHERE url = :url")
    suspend fun deleteUrl(url: String): Int

    /** With a time range deleted from history. A tab is closed after its last visit, so [since] covers both. */
    @Query("DELETE FROM recently_closed WHERE closedAt >= :since")
    suspend fun deleteSince(since: Long): Int

    @Query("SELECT id FROM recently_closed WHERE parentId IN (:groupIds)")
    suspend fun idsInGroups(groupIds: List<String>): List<String>

    @Query("DELETE FROM recently_closed")
    suspend fun clear(): Int
}
