package com.tolist.app

import com.tolist.app.domain.ReminderTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ReminderTimeTest {
    private val day = LocalDate.of(2026, 3, 10).toEpochDay()

    @Test
    fun noReminderIsNeverPast() {
        assertFalse(ReminderTime.isPast(day, -1, -1, LocalDateTime.of(2026, 3, 11, 0, 0)))
    }

    @Test
    fun triggerUsesTaskTimeWhenSet() {
        assertEquals(
            LocalDateTime.of(2026, 3, 10, 10, 15),
            ReminderTime.trigger(day, 10 * 60 + 30, 15),
        )
    }

    @Test
    fun triggerFallsBackToNineAmWithoutTime() {
        assertEquals(
            LocalDateTime.of(2026, 3, 10, 8, 30),
            ReminderTime.trigger(day, -1, 30),
        )
    }

    @Test
    fun reminderAtTheCurrentMinuteCountsAsPast() {
        val now = LocalDateTime.of(2026, 3, 10, 8, 0)
        assertTrue(ReminderTime.isPast(day, 9 * 60, 60, now))
        assertFalse(ReminderTime.isPast(day, 9 * 60, 59, now))
    }
}
