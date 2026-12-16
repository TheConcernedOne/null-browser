/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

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
