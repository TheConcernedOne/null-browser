/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import app.zen.browser.model.HistoryEntry
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertVisit(entry: HistoryEntry): Long

    @Query("UPDATE history SET visitCount = visitCount + 1, lastVisitedAt = :visitedAt WHERE url = :url")
    suspend fun incrementVisit(url: String, visitedAt: Long)

    /** Imported counts are totals; adding them must never move an existing visit backwards. */
    @Query("""
        UPDATE history SET visitCount = MIN(2147483647, visitCount + :count),
            lastVisitedAt = MAX(lastVisitedAt, :visitedAt), title = COALESCE(title, :title)
        WHERE url = :url
    """)
    suspend fun mergeImportedVisit(url: String, title: String?, visitedAt: Long, count: Int)

    /** The transaction keeps concurrent visits from losing increments or replacing a saved title. */
    @Transaction
    suspend fun recordVisit(url: String, visitedAt: Long) {
        if (insertVisit(HistoryEntry(url = url, lastVisitedAt = visitedAt)) == -1L) {
            incrementVisit(url, visitedAt)
        }
    }

    @Query("UPDATE history SET title = :title WHERE url = :url")
    suspend fun updateTitle(url: String, title: String)

    @Query("SELECT * FROM history ORDER BY lastVisitedAt DESC, url ASC")
    fun observeAll(): Flow<List<HistoryEntry>>

    /** For callers that only need how many rows there are, so they do not hold the whole table in memory. */
    @Query("SELECT COUNT(*) FROM history")
    fun observeCount(): Flow<Int>

    @Query("""
        SELECT * FROM history
        WHERE instr(lower(url), lower(:query)) > 0 OR instr(lower(coalesce(title, '')), lower(:query)) > 0
        ORDER BY lastVisitedAt DESC, url ASC
    """)
    fun search(query: String): Flow<List<HistoryEntry>>

    /** With [site], a host, only pages of that host and its subdomains. */
    @Query("""
        SELECT * FROM history
        WHERE (instr(lower(url), lower(:query)) > 0 OR instr(lower(coalesce(title, '')), lower(:query)) > 0)
            AND (:site = '' OR '.' || lower(substr(url, instr(url, '://') + 3,
                instr(substr(url, instr(url, '://') + 3) || '/', '/') - 1)) LIKE '%.' || :site)
        ORDER BY CASE WHEN
            instr(lower(substr(url, instr(url, '://') + 3)), lower(:query)) = 1 OR
            (lower(substr(url, instr(url, '://') + 3, 4)) = 'www.' AND
             instr(lower(substr(url, instr(url, '://') + 7)), lower(:query)) = 1)
            THEN 0 ELSE 1 END,
            visitCount DESC, lastVisitedAt DESC, url ASC
        LIMIT :limit
    """)
    suspend fun suggest(query: String, limit: Int, site: String = ""): List<HistoryEntry>

    @Query("DELETE FROM history WHERE url = :url")
    suspend fun delete(url: String)

    @Query("DELETE FROM history WHERE lastVisitedAt >= :since")
    suspend fun deleteSince(since: Long)

    @Query("DELETE FROM history")
    suspend fun deleteAll()
}
