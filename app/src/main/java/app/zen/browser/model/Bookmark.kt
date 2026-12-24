/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "bookmarks", indices = [Index(value = ["createdAt"]), Index(value = ["folderId"])])
data class Bookmark(
    @PrimaryKey val url: String,
    val title: String,
    val createdAt: Long,
    /** Null is the top level. No foreign key (ADD COLUMN cannot add one): a missing folder reads as top level. */
    val folderId: String? = null,
)
