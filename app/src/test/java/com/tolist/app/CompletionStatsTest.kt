package com.tolist.app

import com.tolist.app.domain.CompletionStats
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CompletionStatsTest {
    private fun day(value: String): Long = LocalDate.parse(value).toEpochDay()

    @Test
    fun gapFollowsTheRepeatSchedule() {
        assertEquals(1L, CompletionStats.maxGapDays("DAILY", 1))
        assertEquals(3L, CompletionStats.maxGapDays("DAILY", 3))
        assertEquals(7L, CompletionStats.maxGapDays("WEEKLY", 1))
        assertEquals(14L, CompletionStats.maxGapDays("WEEKLY", 2))
        assertEquals(31L, CompletionStats.maxGapDays("MONTHLY", 1))
        assertEquals(366L, CompletionStats.maxGapDays("YEARLY", 1))
        assertEquals(0L, CompletionStats.maxGapDays("NONE", 1))
    }

    @Test
    fun customRepeatUsesTheWidestGapBetweenChosenDays() {
        // Monday and Friday: four days from Monday to Friday, three back.
        val monday = 1 shl 0
        val friday = 1 shl 4
        assertEquals(4L, CompletionStats.maxGapDays("CUSTOM", 1, monday or friday))
        // Every day: the gap is one day.
        assertEquals(1L, CompletionStats.maxGapDays("CUSTOM", 1, 127))
        // One day a week: the gap is a full week.
        assertEquals(7L, CompletionStats.maxGapDays("CUSTOM", 1, monday))
        // No day selected falls back to a week instead of dividing by zero.
        assertEquals(7L, CompletionStats.maxGapDays("CUSTOM", 1, 0))
    }

    @Test
    fun streakCountsBackFromTheNewestCompletion() {
        val days = listOf(
            day("2026-05-08"),
            day("2026-05-07"),
            day("2026-05-06"),
            day("2026-04-01"),
        )
        assertEquals(3, CompletionStats.currentStreak(days, "DAILY", 1))
    }

    @Test
    fun aSkippedOccurrenceBreaksTheStreak() {
        val days = listOf(
            day("2026-05-08"),
            day("2026-05-06"),
            day("2026-05-05"),
        )
        assertEquals(1, CompletionStats.currentStreak(days, "DAILY", 1))
        // The same history fits a weekly task with room to spare.
        assertEquals(3, CompletionStats.currentStreak(days, "WEEKLY", 1))
    }

    @Test
    fun duplicateDaysCountOnce() {
        val days = listOf(day("2026-05-08"), day("2026-05-08"), day("2026-05-07"))
        assertEquals(2, CompletionStats.currentStreak(days, "DAILY", 1))
        assertEquals(listOf(day("2026-05-08"), day("2026-05-07")), CompletionStats.distinctDescending(days))
    }

    @Test
    fun weeklyStreakToleratesTheNormalGap() {
        val days = listOf(day("2026-05-11"), day("2026-05-04"), day("2026-04-27"))
        assertEquals(3, CompletionStats.currentStreak(days, "WEEKLY", 1))
    }

    @Test
    fun emptyHistoryHasNoStreak() {
        assertEquals(0, CompletionStats.currentStreak(emptyList(), "DAILY", 1))
    }

    @Test
    fun countBetweenIncludesBothEnds() {
        val times = listOf(100L, 200L, 300L, 400L)
        assertEquals(3, CompletionStats.countBetween(times, 100L, 300L))
        assertEquals(0, CompletionStats.countBetween(times, 301L, 399L))
        assertEquals(2, CompletionStats.countBetween(times, 150L, 350L))
        // An inverted range counts nothing instead of failing.
        assertEquals(0, CompletionStats.countBetween(times, 400L, 100L))
    }
}
