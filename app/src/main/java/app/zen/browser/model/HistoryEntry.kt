package app.zen.browser.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "history", indices = [Index(value = ["lastVisitedAt"])])
data class HistoryEntry(
    @PrimaryKey val url: String,
    val title: String? = null,
    val lastVisitedAt: Long,
    val visitCount: Int = 1,
)
