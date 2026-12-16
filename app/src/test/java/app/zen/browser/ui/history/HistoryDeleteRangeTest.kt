/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.history

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HistoryDeleteRangeTest {
    private val zone = ZoneId.of("Asia/Manila")
    private val now = ZonedDateTime.of(2026, 12, 15, 12, 34, 56, 123_000_000, zone)

    private fun start(range: HistoryDeleteRange, reference: ZonedDateTime = now): Long? =
        historyDeleteStart(range, reference.toInstant().toEpochMilli(), reference.zone)

    @Test
    fun lastHour_isExactlySixtyMinutesIncludingMilliseconds() {
        assertEquals(now.minusHours(1).toInstant().toEpochMilli(), start(HistoryDeleteRange.LAST_HOUR))
    }

    @Test
    fun todayAndYesterday_startsAtYesterdaysLocalMidnightInADstFreeZone() {
        val expected = ZonedDateTime.of(2026, 12, 14, 0, 0, 0, 0, zone)
        assertEquals(expected.toInstant().toEpochMilli(), start(HistoryDeleteRange.TODAY_AND_YESTERDAY))
    }

    @Test
    fun justAfterMidnight_includesAllOfYesterday() {
        val reference = ZonedDateTime.of(2026, 12, 15, 0, 0, 1, 0, zone)
        val expected = ZonedDateTime.of(2026, 12, 14, 0, 0, 0, 0, zone)
        assertEquals(expected.toInstant().toEpochMilli(), start(HistoryDeleteRange.TODAY_AND_YESTERDAY, reference))
    }

    @Test
    fun lastHour_justAfterMidnightCrossesIntoYesterday() {
        val reference = ZonedDateTime.of(2026, 12, 15, 0, 0, 1, 0, zone)
        val expected = ZonedDateTime.of(2026, 12, 14, 23, 0, 1, 0, zone)
        assertEquals(expected.toInstant().toEpochMilli(), start(HistoryDeleteRange.LAST_HOUR, reference))
    }

    @Test
    fun todayAndYesterday_crossesTheYearBoundary() {
        val reference = ZonedDateTime.of(2027, 1, 1, 0, 1, 0, 0, zone)
        val expected = ZonedDateTime.of(2026, 12, 31, 0, 0, 0, 0, zone)
        assertEquals(expected.toInstant().toEpochMilli(), start(HistoryDeleteRange.TODAY_AND_YESTERDAY, reference))
    }

    @Test
    fun todayAndYesterday_usesCalendarMidnightAcrossSpringDstChange() {
        val dstZone = ZoneId.of("America/New_York")
        val reference = ZonedDateTime.of(2026, 3, 9, 0, 15, 0, 0, dstZone)
        val expected = ZonedDateTime.of(2026, 3, 8, 0, 0, 0, 0, dstZone)
        assertEquals(expected.toInstant().toEpochMilli(), start(HistoryDeleteRange.TODAY_AND_YESTERDAY, reference))
    }

    @Test
    fun lastHour_isElapsedTimeAcrossTheRepeatedDstHour() {
        val dstZone = ZoneId.of("America/New_York")
        val reference = ZonedDateTime.of(2026, 11, 1, 1, 30, 0, 0, dstZone).withLaterOffsetAtOverlap()
        assertEquals(
            reference.toInstant().minusSeconds(3_600).toEpochMilli(),
            start(HistoryDeleteRange.LAST_HOUR, reference),
        )
    }

    @Test
    fun everything_hasNoLowerBound() {
        assertNull(start(HistoryDeleteRange.EVERYTHING))
    }
}
