/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.history

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryGroupingTest {
    private val zone = ZoneId.of("Asia/Manila")
    private val now = ZonedDateTime.of(2026, 12, 14, 12, 0, 0, 0, zone)

    private fun bucket(visit: ZonedDateTime, reference: ZonedDateTime = now) =
        historyBucket(visit.toInstant().toEpochMilli(), reference.toInstant().toEpochMilli(), zone)

    @Test
    fun today() {
        assertEquals(HistoryBucket.TODAY, bucket(now.minusHours(2)))
    }

    @Test
    fun yesterday() {
        assertEquals(HistoryBucket.YESTERDAY, bucket(now.minusDays(1)))
    }

    @Test
    fun threeDaysAgo() {
        assertEquals(HistoryBucket.LAST_SEVEN_DAYS, bucket(now.minusDays(3)))
    }

    @Test
    fun thirtyDaysAgo() {
        assertEquals(HistoryBucket.OLDER, bucket(now.minusDays(30)))
    }

    @Test
    fun visitJustBeforeLocalMidnight_isYesterdayEvenOneMinuteLater() {
        val midnight = now.toLocalDate().atStartOfDay(zone)
        assertEquals(HistoryBucket.YESTERDAY, bucket(midnight.minusSeconds(1), midnight.plusSeconds(59)))
    }

    @Test
    fun lastSevenDays_includesSixDaysAgoButNotSeven() {
        assertEquals(HistoryBucket.LAST_SEVEN_DAYS, bucket(now.minusDays(6)))
        assertEquals(HistoryBucket.OLDER, bucket(now.minusDays(7)))
    }

    @Test
    fun calendarDaysAcrossDaylightSaving_doNotUseElapsed24HourWindows() {
        val dstZone = ZoneId.of("America/New_York")
        val reference = ZonedDateTime.of(2026, 3, 9, 0, 15, 0, 0, dstZone)
        val visit = ZonedDateTime.of(2026, 3, 7, 23, 45, 0, 0, dstZone)
        assertEquals(
            HistoryBucket.LAST_SEVEN_DAYS,
            historyBucket(visit.toInstant().toEpochMilli(), reference.toInstant().toEpochMilli(), dstZone),
        )
    }
}
