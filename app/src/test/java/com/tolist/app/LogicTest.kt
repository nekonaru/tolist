package com.tolist.app

import com.tolist.app.domain.HabitLogic
import com.tolist.app.domain.NoteChecklist
import com.tolist.app.domain.RepeatLogic
import com.tolist.app.domain.SearchLogic
import com.tolist.app.domain.SmartParser
import com.tolist.app.domain.TaskOrder
import com.tolist.app.ui.backTransform
import com.tolist.app.ui.weekOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun monthlyRepeatKeepsTheAnchorDayAcrossAYear() {
        var cursor = LocalDate.of(2026, 1, 31)
        val actual = mutableListOf<LocalDate>()
        repeat(12) {
            cursor = RepeatLogic.nextAfterCompletion(
                current = cursor,
                today = cursor,
                repeatType = "MONTHLY",
                interval = 1,
                anchorDay = 31,
            )!!
            actual.add(cursor)
        }
        assertEquals(
            listOf(
                LocalDate.of(2026, 2, 28),
                LocalDate.of(2026, 3, 31),
                LocalDate.of(2026, 4, 30),
                LocalDate.of(2026, 5, 31),
                LocalDate.of(2026, 6, 30),
                LocalDate.of(2026, 7, 31),
                LocalDate.of(2026, 8, 31),
                LocalDate.of(2026, 9, 30),
                LocalDate.of(2026, 10, 31),
                LocalDate.of(2026, 11, 30),
                LocalDate.of(2026, 12, 31),
                LocalDate.of(2027, 1, 31),
            ),
            actual,
        )
    }

    @Test
    fun yearlyRepeatKeepsTheLeapDay() {
        var cursor = LocalDate.of(2024, 2, 29)
        val actual = mutableListOf<LocalDate>()
        repeat(4) {
            cursor = RepeatLogic.nextAfterCompletion(
                current = cursor,
                today = cursor,
                repeatType = "YEARLY",
                interval = 1,
                anchorDay = 29,
            )!!
            actual.add(cursor)
        }
        assertEquals(
            listOf(
                LocalDate.of(2025, 2, 28),
                LocalDate.of(2026, 2, 28),
                LocalDate.of(2027, 2, 28),
                LocalDate.of(2028, 2, 29),
            ),
            actual,
        )
    }

    @Test
    fun monthlyExpandKeepsTheAnchorDay() {
        val result = RepeatLogic.expand(
            start = LocalDate.of(2026, 1, 31),
            repeatType = "MONTHLY",
            interval = 1,
            weekdaysBitmask = 0,
            fromInclusive = LocalDate.of(2026, 1, 1),
            toInclusive = LocalDate.of(2026, 4, 30),
            anchorDay = 31,
        )
        assertEquals(
            listOf(
                LocalDate.of(2026, 1, 31),
                LocalDate.of(2026, 2, 28),
                LocalDate.of(2026, 3, 31),
                LocalDate.of(2026, 4, 30),
            ),
            result,
        )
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

    @Test
    fun taskOrderRanksKeepUntimedAndUnorderedLast() {
        assertEquals(Int.MAX_VALUE, TaskOrder.timeRank(-1))
        assertEquals(540, TaskOrder.timeRank(540))
        assertEquals(Int.MAX_VALUE, TaskOrder.manualRank(0))
        assertEquals(Int.MAX_VALUE, TaskOrder.manualRank(-2))
        assertEquals(3, TaskOrder.manualRank(3))
    }

    @Test
    fun taskOrderMoveShiftsOneItem() {
        assertEquals(listOf("b", "a", "c"), TaskOrder.move(listOf("a", "b", "c"), 0, 1))
        assertEquals(listOf("a", "c", "b"), TaskOrder.move(listOf("a", "b", "c"), 2, 1))
        assertEquals(listOf("a", "b", "c"), TaskOrder.move(listOf("a", "b", "c"), 1, 1))
        assertEquals(listOf("a", "b", "c"), TaskOrder.move(listOf("a", "b", "c"), 0, 9))
        assertEquals(listOf("a", "b", "c"), TaskOrder.move(listOf("a", "b", "c"), -1, 0))
    }

    @Test
    fun taskOrderDragTargetWalksRowHeights() {
        val order = listOf(1L, 2L, 3L)
        val heights = mapOf(1L to 100, 2L to 100, 3L to 100)
        assertEquals(0 to 10f, TaskOrder.dragTarget(order, 0, 10f, heights))
        assertEquals(1 to -40f, TaskOrder.dragTarget(order, 0, 60f, heights))
        assertEquals(2 to -40f, TaskOrder.dragTarget(order, 0, 160f, heights))
        assertEquals(0 to 40f, TaskOrder.dragTarget(order, 1, -60f, heights))
        assertEquals(1 to 30f, TaskOrder.dragTarget(order, 1, 30f, emptyMap()))
        assertEquals(0 to -20f, TaskOrder.dragTarget(order, 0, -20f, heights))
    }

    @Test
    fun backTransformFollowsGestureProgress() {
        val idle = backTransform(0f)
        assertEquals(1f, idle.scale, 0.0001f)
        assertEquals(1f, idle.alpha, 0.0001f)
        assertEquals(0f, idle.slide, 0.0001f)

        val half = backTransform(0.5f)
        assertEquals(0.96f, half.scale, 0.0001f)
        assertEquals(0.75f, half.alpha, 0.0001f)
        assertEquals(0.5f, half.slide, 0.0001f)

        val full = backTransform(1f)
        assertEquals(0.92f, full.scale, 0.0001f)
        assertEquals(0.5f, full.alpha, 0.0001f)
        assertEquals(1f, full.slide, 0.0001f)
    }

    @Test
    fun backTransformClampsOutOfRangeProgress() {
        assertEquals(backTransform(0f), backTransform(-0.4f))
        assertEquals(backTransform(1f), backTransform(2f))
    }

    @Test
    fun weekStripRunsMondayToSunday() {
        val week = weekOf(LocalDate.of(2026, 1, 7))
        assertEquals(7, week.size)
        assertEquals(LocalDate.of(2026, 1, 5), week.first())
        assertEquals(LocalDate.of(2026, 1, 11), week.last())
        assertEquals(LocalDate.of(2025, 12, 29), weekOf(LocalDate.of(2026, 1, 1)).first())
        assertEquals(LocalDate.of(2026, 1, 5), weekOf(LocalDate.of(2026, 1, 11)).first())
    }

    @Test
    fun searchNeedsTwoNonBlankCharacters() {
        assertTrue(SearchLogic.isActive("ab"))
        assertTrue(SearchLogic.isActive("  ab  "))
        assertTrue(SearchLogic.isActive("7 d"))
        assertFalse(SearchLogic.isActive(""))
        assertFalse(SearchLogic.isActive(" a "))
        assertFalse(SearchLogic.isActive("   "))
    }

    @Test
    fun searchMatchesIgnoreCaseAndSpaces() {
        assertTrue(SearchLogic.matches("Buy milk", "MILK"))
        assertTrue(SearchLogic.matches("Rapat tim", " rapat "))
        assertFalse(SearchLogic.matches("Buy milk", "bread"))
        assertFalse(SearchLogic.matches("Buy milk", "  "))
    }
}
