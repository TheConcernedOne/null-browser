package app.zen.browser.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "bookmarks", indices = [Index(value = ["createdAt"])])
data class Bookmark(
    @PrimaryKey val url: String,
    val title: String,
    val createdAt: Long,
)
