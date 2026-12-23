package com.tolist.app

import com.tolist.app.domain.FocusSessionLogic
import com.tolist.app.domain.HabitLogic
import com.tolist.app.domain.ReminderAction
import com.tolist.app.domain.ReminderText
import com.tolist.app.domain.RepeatLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

/**
 * Phase 4 of the deep audit: the occurrence kept after a completion, the
 * weekly target in a habit streak, a notification action that must only
 * apply to the occurrence it was posted for, the locale of a notification
 * date, and the focus end tone.
 */
class AuditPhase4Test {
    private val today = LocalDate.of(2026, 6, 15)

    // B18: completing an overdue daily task keeps today's occurrence.

    @Test
    fun oneDayOverdueDailyTaskLandsOnToday() {
        assertEquals(
            today,
            RepeatLogic.nextAfterCompletion(today.minusDays(1), today, "DAILY", 1),
        )
    }

    @Test
    fun longOverdueDailyTaskLandsOnToday() {
        assertEquals(
            today,
            RepeatLogic.nextAfterCompletion(today.minusDays(1500), today, "DAILY", 1),
        )
    }

    @Test
    fun dailyTaskCompletedTodayStillMovesToTomorrow() {
        assertEquals(
            today.plusDays(1),
            RepeatLogic.nextAfterCompletion(today, today, "DAILY", 1),
        )
    }

    @Test
    fun weeklyTaskOnlyKeepsTodayWhenTodayIsOnItsGrid() {
        // Due last Monday, today is Monday: today's occurrence is kept.
        val due = today.minusWeeks(1)
        assertEquals(today, RepeatLogic.nextAfterCompletion(due, today, "WEEKLY", 1))
        // One day later today is not an occurrence, so the next Monday stays.
        assertEquals(
            today.plusWeeks(1),
            RepeatLogic.nextAfterCompletion(due, today.plusDays(1), "WEEKLY", 1),
        )
    }

    @Test
    fun customRepeatKeepsTodayWhenItIsSelected() {
        val mask = RepeatLogic.weekdayBit(DayOfWeek.MONDAY) or RepeatLogic.weekdayBit(DayOfWeek.WEDNESDAY)
        assertEquals(
            today,
            RepeatLogic.nextAfterCompletion(today.minusDays(2), today, "CUSTOM", 1, mask),
        )
    }

    @Test
    fun intervalStillSkipsKeptOccurrences() {
        // Every two days from yesterday: today is not an occurrence.
        assertEquals(
            today.plusDays(1),
            RepeatLogic.nextAfterCompletion(today.minusDays(1), today, "DAILY", 2),
        )
    }

    // B19: a weekly target counts weeks, not days.

    @Test
    fun weeklyTargetCountsWeeksThatReachIt() {
        val monday = LocalDate.of(2026, 6, 15)
        val days = buildSet {
            // Current week is in progress: one day so far.
            add(monday)
            // The two weeks before it each reached three days.
            for (week in 1..2) {
                val start = monday.minusWeeks(week.toLong())
                add(start)
                add(start.plusDays(1))
                add(start.plusDays(2))
            }
            // The week before that only reached one.
            add(monday.minusWeeks(3))
        }
        assertEquals(2, HabitLogic.streak(days, monday.plusDays(2), targetPerWeek = 3))
    }

    @Test
    fun inProgressWeekDoesNotBreakAStreak() {
        val monday = LocalDate.of(2026, 6, 15)
        val days = setOf(monday.minusDays(1), monday.minusDays(2), monday.minusDays(3))
        // Last week reached the target, this week has nothing yet.
        assertEquals(1, HabitLogic.streak(days, monday, targetPerWeek = 3))
    }

    @Test
    fun currentWeekCountsOnceItReachesTheTarget() {
        val monday = LocalDate.of(2026, 6, 15)
        // This week has two days, last week has two, the one before has one.
        val days = setOf(
            monday, monday.plusDays(1),
            monday.minusDays(1), monday.minusDays(2),
            monday.minusDays(8),
        )
        assertEquals(2, HabitLogic.streak(days, monday, targetPerWeek = 2))
    }

    @Test
    fun fullWeekTargetKeepsTheDayStreak() {
        val days = setOf(today, today.minusDays(1), today.minusDays(2))
        assertEquals(3, HabitLogic.streak(days, today, targetPerWeek = 7))
    }

    @Test
    fun bestWeeklyStreakFindsTheLongestRunOfWeeks() {
        val monday = LocalDate.of(2026, 6, 15)
        val days = buildSet {
            for (week in 0..1) {
                val start = monday.minusWeeks(week.toLong())
                add(start)
                add(start.plusDays(1))
            }
            add(monday.minusWeeks(2))
            for (week in 3..5) {
                val start = monday.minusWeeks(week.toLong())
                add(start)
                add(start.plusDays(1))
            }
        }
        assertEquals(3, HabitLogic.bestWeekStreak(days, 2))
    }

    // B08: an action only applies to the occurrence it was posted for.

    @Test
    fun actionMatchesOnlyItsOwnOccurrence() {
        assertTrue(ReminderAction.matchesOccurrence(100L, 100L))
        assertFalse(ReminderAction.matchesOccurrence(100L, 101L))
        // An old notification without the extra keeps working.
        assertTrue(ReminderAction.matchesOccurrence(100L, null))
    }

    // B13: notification dates follow the app language, never ISO.

    @Test
    fun notificationDateIsLocalizedNotIso() {
        val day = LocalDate.of(2026, 12, 23).toEpochDay()
        val english = ReminderText.dateText(day, Locale.ENGLISH)
        val indonesian = ReminderText.dateText(day, Locale.forLanguageTag("id-ID"))
        assertNotEquals("2026-12-23", english)
        assertTrue(english.contains("2026"))
        assertTrue(indonesian.contains("2026"))
        assertNotEquals(english, indonesian)
    }

    // B10: the focus end tone plays once, and only for an automatic finish.

    @Test
    fun endToneOnlyPlaysForAnAutomaticFinish() {
        assertTrue(FocusSessionLogic.shouldPlayEndTone(autoFinished = true, alreadyPlaying = false))
        assertFalse(FocusSessionLogic.shouldPlayEndTone(autoFinished = true, alreadyPlaying = true))
        assertFalse(FocusSessionLogic.shouldPlayEndTone(autoFinished = false, alreadyPlaying = false))
        assertFalse(FocusSessionLogic.shouldPlayEndTone(autoFinished = false, alreadyPlaying = true))
    }
}
