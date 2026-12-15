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

    @Query("""
        SELECT * FROM history
        WHERE instr(lower(url), lower(:query)) > 0 OR instr(lower(coalesce(title, '')), lower(:query)) > 0
        ORDER BY lastVisitedAt DESC, url ASC
    """)
    fun search(query: String): Flow<List<HistoryEntry>>

    @Query("DELETE FROM history WHERE url = :url")
    suspend fun delete(url: String)

    @Query("DELETE FROM history WHERE lastVisitedAt >= :since")
    suspend fun deleteSince(since: Long)

    @Query("DELETE FROM history")
    suspend fun deleteAll()
}
