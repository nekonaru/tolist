package com.tolist.app

import com.tolist.app.domain.HabitLogic
import com.tolist.app.domain.NoteChecklist
import com.tolist.app.domain.RepeatLogic
import com.tolist.app.domain.SmartParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class LogicTest {
    @Test
    fun dailyRepeatAdvancesByInterval() {
        val start = LocalDate.of(2026, 1, 5)
        assertEquals(LocalDate.of(2026, 1, 6), RepeatLogic.nextOccurrence(start, "DAILY", 1))
        assertEquals(LocalDate.of(2026, 1, 19), RepeatLogic.nextOccurrence(start, "WEEKLY", 2))
        assertEquals(LocalDate.of(2026, 2, 5), RepeatLogic.nextOccurrence(start, "MONTHLY", 1))
        assertEquals(LocalDate.of(2027, 1, 5), RepeatLogic.nextOccurrence(start, "YEARLY", 1))
        assertEquals(null, RepeatLogic.nextOccurrence(start, "NONE", 1))
    }

    @Test
    fun customExpandPicksWeekdaysInRange() {
        val bitmask = RepeatLogic.weekdayBit(DayOfWeek.MONDAY) or RepeatLogic.weekdayBit(DayOfWeek.FRIDAY)
        val result = RepeatLogic.expand(
            start = LocalDate.of(2026, 1, 5),
            repeatType = "CUSTOM",
            interval = 1,
            weekdaysBitmask = bitmask,
            fromInclusive = LocalDate.of(2026, 1, 1),
            toInclusive = LocalDate.of(2026, 1, 12),
        )
        assertEquals(
            listOf(LocalDate.of(2026, 1, 5), LocalDate.of(2026, 1, 9), LocalDate.of(2026, 1, 12)),
            result,
        )
    }

    @Test
    fun weeklyExpandStopsAtRangeEnd() {
        val result = RepeatLogic.expand(
            start = LocalDate.of(2026, 1, 5),
            repeatType = "WEEKLY",
            interval = 1,
            weekdaysBitmask = 0,
            fromInclusive = LocalDate.of(2026, 1, 1),
            toInclusive = LocalDate.of(2026, 1, 31),
        )
        assertEquals(4, result.size)
        assertEquals(LocalDate.of(2026, 1, 26), result.last())
    }

    @Test
    fun parserReadsIndonesianNaturalLanguage() {
        val today = LocalDate.of(2026, 1, 5)
        val parsed = SmartParser.parse("Rapat tim jam 7 malam @Kerja #penting", today)
        assertEquals("Rapat tim", parsed.title)
        assertEquals("Kerja", parsed.categoryName)
        assertEquals(2, parsed.priority)
        assertEquals(19 * 60, parsed.timeMinutes)
        assertEquals(today.toEpochDay(), parsed.dateEpochDay)
    }

    @Test
    fun parserReadsTomorrowAndReminder() {
        val today = LocalDate.of(2026, 1, 5)
        val parsed = SmartParser.parse("Kirim laporan besok ingatkan 30 menit sebelum", today)
        assertEquals("Kirim laporan", parsed.title)
        assertEquals(today.plusDays(1).toEpochDay(), parsed.dateEpochDay)
        assertEquals(30, parsed.reminderMinutesBefore)
    }

    @Test
    fun parserReadsCustomWeekdays() {
        val today = LocalDate.of(2026, 1, 5)
        val parsed = SmartParser.parse("Olahraga setiap senin rabu jumat", today)
        assertEquals("CUSTOM", parsed.repeatType)
        val expected = RepeatLogic.weekdayBit(DayOfWeek.MONDAY) or
            RepeatLogic.weekdayBit(DayOfWeek.WEDNESDAY) or
            RepeatLogic.weekdayBit(DayOfWeek.FRIDAY)
        assertEquals(expected, parsed.repeatWeekdays)
        assertEquals("Olahraga", parsed.title)
    }

    @Test
    fun parserReadsExplicitDateAndPm() {
        val today = LocalDate.of(2026, 1, 5)
        val parsed = SmartParser.parse("Bayar tagihan 12/02/2026 9:30 pm", today)
        assertEquals(LocalDate.of(2026, 2, 12).toEpochDay(), parsed.dateEpochDay)
        assertEquals(21 * 60 + 30, parsed.timeMinutes)
        assertTrue(parsed.title.startsWith("Bayar tagihan"))
    }

    @Test
    fun parserFallsBackToTodayAndRawTitle() {
        val today = LocalDate.of(2026, 1, 5)
        val parsed = SmartParser.parse("Beli susu", today)
        assertEquals("Beli susu", parsed.title)
        assertEquals(today.toEpochDay(), parsed.dateEpochDay)
        assertEquals(-1, parsed.timeMinutes)
    }

    @Test
    fun customExpandWithEmptyMaskReturnsNothing() {
        val result = RepeatLogic.expand(
            start = LocalDate.of(2026, 1, 5),
            repeatType = "CUSTOM",
            interval = 1,
            weekdaysBitmask = 0,
            fromInclusive = LocalDate.of(2026, 1, 1),
            toInclusive = LocalDate.of(2026, 1, 31),
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun dailyExpandStillFindsOldSeriesInLaterMonth() {
        val result = RepeatLogic.expand(
            start = LocalDate.of(2015, 1, 1),
            repeatType = "DAILY",
            interval = 1,
            weekdaysBitmask = 0,
            fromInclusive = LocalDate.of(2026, 1, 1),
            toInclusive = LocalDate.of(2026, 1, 3),
        )
        assertEquals(
            listOf(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 3)),
            result,
        )
    }

    @Test
    fun parserClampsHugeReminderAmounts() {
        val today = LocalDate.of(2026, 1, 5)
        val parsed = SmartParser.parse("Rapat besok ingatkan 99999999 hari", today)
        assertEquals(43200, parsed.reminderMinutesBefore)
    }

    @Test
    fun habitStreakCountsBackFromToday() {
        val today = LocalDate.of(2026, 1, 10)
        val days = setOf(today, today.minusDays(1), today.minusDays(2), today.minusDays(5))
        assertEquals(3, HabitLogic.streak(days, today))
        assertEquals(0, HabitLogic.streak(setOf(today.minusDays(3)), today))
        assertEquals(2, HabitLogic.streak(setOf(today.minusDays(1), today.minusDays(2)), today))
    }

    @Test
    fun habitBestStreakFindsLongestRun() {
        val days = setOf(
            LocalDate.of(2026, 1, 1),
            LocalDate.of(2026, 1, 2),
            LocalDate.of(2026, 1, 3),
            LocalDate.of(2026, 1, 10),
            LocalDate.of(2026, 1, 11),
        )
        assertEquals(3, HabitLogic.bestStreak(days))
        assertEquals(0, HabitLogic.bestStreak(emptySet()))
        assertEquals(1, HabitLogic.bestStreak(setOf(LocalDate.of(2026, 2, 1))))
        assertEquals(4, HabitLogic.bestStreak((1..4).map { LocalDate.of(2026, 3, it) }.toSet()))
    }

    @Test
    fun noteChecklistParsesOnlyChecklistLines() {
        val body = "Shopping\n- [ ] milk\n  - [x] eggs\nplain line\n- [X] Bread"
        val items = NoteChecklist.parse(body)
        assertEquals(3, items.size)
        assertEquals(1, items[0].lineIndex)
        assertEquals("milk", items[0].text)
        assertEquals(false, items[0].done)
        assertEquals(2, items[1].lineIndex)
        assertEquals(true, items[1].done)
        assertEquals(4, items[2].lineIndex)
        assertEquals("Bread", items[2].text)
        assertEquals(true, items[2].done)
    }

    @Test
    fun noteChecklistToggleFlipsOneLineOnly() {
        val body = "- [ ] first\n- [x] second\nkeep me"
        val checked = NoteChecklist.toggle(body, 0)
        assertEquals("- [x] first\n- [x] second\nkeep me", checked)
        val unchecked = NoteChecklist.toggle(checked, 1)
        assertEquals("- [x] first\n- [ ] second\nkeep me", unchecked)
    }

    @Test
    fun noteChecklistToggleIgnoresPlainLines() {
        val body = "just text"
        assertEquals(body, NoteChecklist.toggle(body, 0))
        assertEquals(body, NoteChecklist.toggle(body, 7))
    }
}
