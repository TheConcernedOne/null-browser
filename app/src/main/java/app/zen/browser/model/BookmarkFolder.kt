/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A flat, one-level group of bookmarks. Distinct from [TabFolder] (tab groups). */
@Entity(tableName = "bookmark_folders", indices = [Index(value = ["sortOrder"])])
data class BookmarkFolder(
    @PrimaryKey val id: String,
    val name: String,
    val sortOrder: Int,
    val createdAt: Long,
) {
    companion object {
        const val MAX_NAME = 40
        const val MAX_FOLDERS = 50

        /** The trimmed name when it is allowed (1..40 chars, unique ignoring case), else null. */
        fun cleanName(raw: String, others: List<BookmarkFolder>): String? {
            val name = raw.trim()
            if (name.isEmpty() || name.length > MAX_NAME) return null
            return name.takeIf { n -> others.none { it.name.equals(n, ignoreCase = true) } }
        }
    }
}
