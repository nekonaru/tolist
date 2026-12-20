package com.tolist.app

import com.tolist.app.domain.CalendarLogic
import com.tolist.app.ui.isDarkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class CalendarLogicTest {
    @Test
    fun readOnlyCalendarIsNeverUsedAsFallback() {
        val rows = listOf(
            CalendarLogic.CalendarRow(7L, 200),
            CalendarLogic.CalendarRow(8L, 100),
        )
        assertEquals(0L, CalendarLogic.writableCalendarId(rows))
    }

    @Test
    fun firstWritableCalendarWins() {
        val rows = listOf(
            CalendarLogic.CalendarRow(3L, 200),
            CalendarLogic.CalendarRow(9L, 500),
            CalendarLogic.CalendarRow(4L, 700),
        )
        assertEquals(9L, CalendarLogic.writableCalendarId(rows))
    }

    @Test
    fun invalidCalendarIdIsIgnored() {
        val rows = listOf(
            CalendarLogic.CalendarRow(0L, 700),
            CalendarLogic.CalendarRow(-1L, 700),
            CalendarLogic.CalendarRow(5L, 500),
        )
        assertEquals(5L, CalendarLogic.writableCalendarId(rows))
    }

    @Test
    fun eventWindowUsesTaskTimeInGivenZone() {
        val zone = ZoneId.of("Asia/Jakarta")
        val day = LocalDate.of(2026, 1, 5).toEpochDay()
        val (start, end) = CalendarLogic.eventWindow(day, 540, zone)
        val expected = LocalDateTime.of(LocalDate.of(2026, 1, 5), LocalTime.of(9, 0))
            .atZone(zone).toInstant().toEpochMilli()
        assertEquals(expected, start)
        assertEquals(expected + 60L * 60_000L, end)
    }

    @Test
    fun eventWindowFallsBackToNineForInvalidTime() {
        val zone = ZoneId.of("UTC")
        val day = LocalDate.of(2026, 1, 5).toEpochDay()
        val (start, _) = CalendarLogic.eventWindow(day, -1, zone)
        val expected = LocalDateTime.of(LocalDate.of(2026, 1, 5), LocalTime.of(9, 0))
            .atZone(zone).toInstant().toEpochMilli()
        assertEquals(expected, start)
    }

    @Test
    fun existingEventIsUpdatedInPlace() {
        assertEquals(
            CalendarLogic.EventAction.UPDATE,
            CalendarLogic.eventAction(42L, updatedRows = 1),
        )
    }

    @Test
    fun missingEventIsInserted() {
        assertEquals(
            CalendarLogic.EventAction.INSERT,
            CalendarLogic.eventAction(0L, updatedRows = 0),
        )
        assertEquals(
            CalendarLogic.EventAction.INSERT,
            CalendarLogic.eventAction(42L, updatedRows = 0),
        )
    }

    @Test
    fun darkThemeFollowsStoredMode() {
        assertFalse(isDarkTheme("LIGHT", systemDark = true))
        assertTrue(isDarkTheme("DARK", systemDark = false))
        assertTrue(isDarkTheme("SYSTEM", systemDark = true))
        assertFalse(isDarkTheme("SYSTEM", systemDark = false))
    }
}
