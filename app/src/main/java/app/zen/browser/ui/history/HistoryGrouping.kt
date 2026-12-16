/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.history

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

internal enum class HistoryDeleteRange(val title: String) {
    LAST_HOUR("Last hour"),
    TODAY_AND_YESTERDAY("Today and yesterday"),
    EVERYTHING("Everything"),
}

/** null means all history; calendar ranges start at local midnight, even across DST changes. */
internal fun historyDeleteStart(range: HistoryDeleteRange, now: Long, zone: ZoneId): Long? = when (range) {
    HistoryDeleteRange.LAST_HOUR -> now - 60 * 60 * 1_000L
    HistoryDeleteRange.TODAY_AND_YESTERDAY -> Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        .minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    HistoryDeleteRange.EVERYTHING -> null
}

internal enum class HistoryBucket(val title: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    LAST_SEVEN_DAYS("Last 7 days"),
    OLDER("Older"),
}

/** Calendar dates in the user's zone; the last seven days include today and the preceding six dates. */
internal fun historyBucket(visitedAt: Long, now: Long, zone: ZoneId): HistoryBucket {
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val visited = Instant.ofEpochMilli(visitedAt).atZone(zone).toLocalDate()
    return when (ChronoUnit.DAYS.between(visited, today)) {
        in Long.MIN_VALUE..0L -> HistoryBucket.TODAY
        1L -> HistoryBucket.YESTERDAY
        in 2L..6L -> HistoryBucket.LAST_SEVEN_DAYS
        else -> HistoryBucket.OLDER
    }
}
