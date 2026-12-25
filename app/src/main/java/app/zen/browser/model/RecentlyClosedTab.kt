/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A closed tab that Recently closed can reopen after a restart. [toRecentlyClosed] is the way in: it refuses private
 * tabs. The caller leaves out tabs of a locked group.
 */
@Entity(tableName = "recently_closed")
data class RecentlyClosedTab(
    @PrimaryKey val id: String,
    /** The tab's group. */
    val parentId: String?,
    val title: String,
    val url: String,
    val userAgent: String?,
    val sortOrder: Int,
    val lastAccessed: Long,
    val createdAt: Long,
    val closedAt: Long,
    /** The page's back/forward history, from `GeckoSession.SessionState.toString()`. */
    val sessionState: String?,
) {
    fun toTab() = Tab(
        id = id, parentId = parentId, title = title, url = url, userAgent = userAgent,
        sortOrder = sortOrder, lastAccessed = lastAccessed, createdAt = createdAt,
    )

    companion object {
        /** Keeps a row under Android's 2 MB read limit; a longer history is dropped and the tab reopens at its address. */
        const val MAX_STATE_CHARS = 500_000
    }
}

/** Null for a private tab, so none can reach the database. */
fun Tab.toRecentlyClosed(closedAt: Long, sessionState: String?): RecentlyClosedTab? =
    if (isIncognito) null else RecentlyClosedTab(
        id = id, parentId = parentId, title = title, url = url, userAgent = userAgent,
        sortOrder = sortOrder, lastAccessed = lastAccessed, createdAt = createdAt,
        closedAt = closedAt, sessionState = sessionState?.takeIf { it.length <= RecentlyClosedTab.MAX_STATE_CHARS },
    )
