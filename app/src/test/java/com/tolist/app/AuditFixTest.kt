package com.tolist.app

import com.tolist.app.domain.AttachmentFiles
import com.tolist.app.domain.RepeatLogic
import com.tolist.app.domain.WidgetMask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Pure logic behind the critical audit fixes: the next date of a completed
 * repeating task, attachment file planning for duplicates and backups, and
 * what a home screen widget may show while the app is locked.
 */
class AuditFixTest {
    private val today = LocalDate.of(2026, 6, 15)

    // B1: completing a repeating task must always move it forward.

    @Test
    fun futureDailyTaskMovesOneStepForward() {
        val current = today.plusDays(3)
        assertEquals(
            current.plusDays(1),
            RepeatLogic.nextAfterCompletion(current, today, "DAILY", 1),
        )
        assertEquals(
            current.plusDays(4),
            RepeatLogic.nextAfterCompletion(current, today, "DAILY", 4),
        )
    }

    @Test
    fun todaysDailyTaskMovesToTomorrow() {
        assertEquals(
            today.plusDays(1),
            RepeatLogic.nextAfterCompletion(today, today, "DAILY", 1),
        )
    }

    @Test
    fun overdueTaskBeyondOneThousandDaysStillMovesForward() {
        val current = today.minusDays(1500)
        val next = RepeatLogic.nextAfterCompletion(current, today, "DAILY", 1)
        // Today's occurrence is still due, so it is kept, never a past date.
        assertEquals(today, next)
    }

    @Test
    fun ancientTaskStillMovesForward() {
        val current = LocalDate.of(1900, 1, 1)
        val next = RepeatLogic.nextAfterCompletion(current, today, "DAILY", 1)
        assertTrue(next != null && !next.isBefore(today))
    }

    @Test
    fun overdueWeeklyTaskLandsAfterTodayOnItsOwnGrid() {
        val current = today.minusDays(30)
        val next = RepeatLogic.nextAfterCompletion(current, today, "WEEKLY", 1)!!
        assertTrue(next.isAfter(today))
        assertEquals(0L, (next.toEpochDay() - current.toEpochDay()) % 7L)
        // The previous weekly step is on or before today, so nothing was skipped.
        assertTrue(!next.minusWeeks(1).isAfter(today))
    }

    @Test
    fun overdueBiweeklyTaskKeepsItsInterval() {
        val current = today.minusDays(100)
        val next = RepeatLogic.nextAfterCompletion(current, today, "WEEKLY", 2)!!
        assertTrue(next.isAfter(today))
        assertEquals(0L, (next.toEpochDay() - current.toEpochDay()) % 14L)
    }

    @Test
    fun overdueMonthlyAndYearlyTasksMoveForward() {
        // Never a past date: today's occurrence is kept when it is the one due.
        assertTrue(!RepeatLogic.nextAfterCompletion(today.minusMonths(40), today, "MONTHLY", 1)!!.isBefore(today))
        assertTrue(!RepeatLogic.nextAfterCompletion(today.minusYears(20), today, "YEARLY", 1)!!.isBefore(today))
    }

    @Test
    fun monthlyTaskDoesNotSkipAnOccurrenceAtTheEdge() {
        // Jan 31 plus one month clamps to Feb 28, which is the first step
        // after a bound of Feb 1, so it must not jump to Mar 31.
        val current = LocalDate.of(2026, 1, 31)
        val bound = LocalDate.of(2026, 2, 1)
        assertEquals(
            LocalDate.of(2026, 2, 28),
            RepeatLogic.nextAfterCompletion(current, bound, "MONTHLY", 1),
        )
    }

    @Test
    fun customRepeatRespectsTheWeekdayMask() {
        // Monday, Wednesday and Friday only.
        val mask = RepeatLogic.weekdayBit(DayOfWeek.MONDAY) or
            RepeatLogic.weekdayBit(DayOfWeek.WEDNESDAY) or
            RepeatLogic.weekdayBit(DayOfWeek.FRIDAY)
        var current = today
        repeat(6) {
            val next = RepeatLogic.nextAfterCompletion(current, today, "CUSTOM", 1, mask)!!
            assertTrue(next.isAfter(current))
            assertTrue(mask and RepeatLogic.weekdayBit(next.dayOfWeek) != 0)
            current = next
        }
        // An overdue custom task starts from today, not from its old date, and
        // today itself is kept when it is a selected day.
        val overdue = RepeatLogic.nextAfterCompletion(today.minusDays(1500), today, "CUSTOM", 1, mask)!!
        assertTrue(!overdue.isBefore(today))
        assertTrue(mask and RepeatLogic.weekdayBit(overdue.dayOfWeek) != 0)
    }

    @Test
    fun customRepeatWithoutADayIsNotRescheduled() {
        assertNull(RepeatLogic.nextAfterCompletion(today, today, "CUSTOM", 1, 0))
    }

    @Test
    fun nonRepeatingTaskHasNoNextDate() {
        assertNull(RepeatLogic.nextAfterCompletion(today, today, "NONE", 1))
    }

    // B2: duplicated tasks must not share attachment files.

    @Test
    fun duplicateCopyNamesNeverReuseATakenName() {
        val names = AttachmentFiles.copyNames(
            names = listOf("photo.jpg", "photo.jpg", "voice.m4a"),
            taken = setOf("photo.jpg", "photo-1.jpg"),
        )
        assertEquals(listOf("photo-2.jpg", "photo-3.jpg", "voice.m4a"), names)
        assertEquals(names.size, names.toSet().size)
    }

    @Test
    fun duplicateCopyNamesKeepTheExtension() {
        assertEquals(
            listOf("clip-1.mp4", "noext-1"),
            AttachmentFiles.copyNames(listOf("clip.mp4", "noext"), setOf("clip.mp4", "noext")),
        )
    }

    @Test
    fun zipEntriesSkipRepeatedNamesAndMissingFiles() {
        val existing = setOf("/files/a.jpg", "/files/b.mp3")
        val entries = AttachmentFiles.zipEntries(
            paths = listOf("/files/a.jpg", "/files/a.jpg", "/files/gone.jpg", "/files/b.mp3", ""),
            exists = { it in existing },
        )
        assertEquals(listOf("/files/a.jpg" to "a.jpg", "/files/b.mp3" to "b.mp3"), entries)
    }

    // S1: widgets must not show task titles while a PIN is set.

    @Test
    fun widgetBodiesAreMaskedWhileLocked() {
        assertEquals("Locked", WidgetMask.body(pinSet = true, content = "Pay rent", lockedText = "Locked"))
        assertEquals("Locked", WidgetMask.body(pinSet = true, content = "", lockedText = "Locked"))
        assertEquals("Pay rent", WidgetMask.body(pinSet = false, content = "Pay rent", lockedText = "Locked"))
        assertEquals("", WidgetMask.body(pinSet = false, content = "", lockedText = "Locked"))
    }

    @Test
    fun widgetCountsAreHiddenWhileLocked() {
        assertEquals(0, WidgetMask.count(pinSet = true, value = 7))
        assertEquals(7, WidgetMask.count(pinSet = false, value = 7))
        assertEquals(listOf(0, 0, 0), WidgetMask.counts(pinSet = true, values = listOf(1, 2, 3)))
        assertEquals(listOf(1, 2, 3), WidgetMask.counts(pinSet = false, values = listOf(1, 2, 3)))
    }
}
