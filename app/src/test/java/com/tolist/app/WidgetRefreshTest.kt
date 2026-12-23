package com.tolist.app

import com.tolist.app.data.TaskEntity
import com.tolist.app.domain.WidgetClock
import com.tolist.app.domain.WidgetRefreshGate
import com.tolist.app.widget.openOccurrenceCounts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class WidgetRefreshTest {
    @Test
    fun nextMidnightIsJustAfterMidnight() {
        val zone = ZoneId.of("Asia/Jakarta")
        val now = LocalDateTime.of(2026, 3, 10, 14, 30).atZone(zone).toInstant().toEpochMilli()
        val expected = LocalDate.of(2026, 3, 11).atStartOfDay(zone).toInstant().toEpochMilli() +
            WidgetClock.MIDNIGHT_OFFSET_MS
        assertEquals(expected, WidgetClock.nextMidnightMs(now, zone))
    }

    @Test
    fun nextMidnightMovesOnWhenAlreadyPastMidnight() {
        val zone = ZoneId.of("UTC")
        val now = LocalDateTime.of(2026, 3, 10, 0, 0, 3).atZone(zone).toInstant().toEpochMilli()
        val expected = LocalDate.of(2026, 3, 11).atStartOfDay(zone).toInstant().toEpochMilli() +
            WidgetClock.MIDNIGHT_OFFSET_MS
        assertEquals(expected, WidgetClock.nextMidnightMs(now, zone))
    }

    @Test
    fun nextMidnightFollowsDaylightSavingTime() {
        val zone = ZoneId.of("America/New_York")
        // The day the clocks spring forward is only 23 hours long.
        val now = LocalDateTime.of(2026, 3, 7, 12, 0).atZone(zone).toInstant().toEpochMilli()
        val expected = LocalDate.of(2026, 3, 8).atStartOfDay(zone).toInstant().toEpochMilli() +
            WidgetClock.MIDNIGHT_OFFSET_MS
        assertEquals(expected, WidgetClock.nextMidnightMs(now, zone))
    }

    @Test
    fun aBurstOfRefreshesRunsOnce() {
        val gate = WidgetRefreshGate()
        assertTrue(gate.begin())
        assertFalse(gate.begin())
        assertFalse(gate.begin())
        // A caller arrived during the refresh, so one more pass is owed.
        assertTrue(gate.end())
        assertFalse(gate.end())
        assertTrue(gate.begin())
    }

    @Test
    fun aCancelledRefreshReleasesTheGate() {
        val gate = WidgetRefreshGate()
        // The owner starts a pass and is cancelled before it can call end().
        assertTrue(gate.begin())
        assertFalse(gate.begin())
        assertTrue(gate.isRunning())
        // abort is the cancellation release: it frees the slot and reports
        // that the queued caller still needs a pass.
        assertTrue(gate.abort())
        assertFalse(gate.isRunning())
        // The next change is not blocked by the dead pass.
        assertTrue(gate.begin())
        assertFalse(gate.end())
    }

    @Test
    fun aCancelledRefreshWithoutAQueuedCallerJustReleases() {
        val gate = WidgetRefreshGate()
        assertTrue(gate.begin())
        assertFalse(gate.abort())
        assertFalse(gate.isRunning())
        assertTrue(gate.begin())
    }

    @Test
    fun abortAfterAFinishedPassChangesNothing() {
        val gate = WidgetRefreshGate()
        assertTrue(gate.begin())
        assertFalse(gate.end())
        // The finally block always calls abort, even after a clean pass.
        assertFalse(gate.abort())
        assertTrue(gate.begin())
    }

    @Test
    fun weekAndMonthCountsSkipCompletedTasks() {
        val day = LocalDate.of(2026, 1, 5)
        val open = TaskEntity(id = 1, title = "Open", dateEpochDay = day.toEpochDay())
        val done = TaskEntity(id = 2, title = "Done", dateEpochDay = day.toEpochDay(), completed = true)
        val counts = openOccurrenceCounts(listOf(open, done), day, day.plusDays(6))
        assertEquals(1, counts[day])
        assertEquals(1, counts.size)
    }

    @Test
    fun repeatingOpenTasksCountEveryOccurrence() {
        val day = LocalDate.of(2026, 1, 5)
        val repeat = TaskEntity(
            id = 1,
            title = "Daily",
            dateEpochDay = day.toEpochDay(),
            repeatType = "DAILY",
            repeatInterval = 1,
        )
        val counts = openOccurrenceCounts(listOf(repeat), day, day.plusDays(3))
        (0L..3L).forEach { offset -> assertEquals(1, counts[day.plusDays(offset)]) }
    }
}
