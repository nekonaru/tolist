package com.tolist.app

import com.tolist.app.data.FocusSessionEntity
import com.tolist.app.data.HabitEntity
import com.tolist.app.data.HabitLogEntity
import com.tolist.app.data.TaskCompletionEntity
import com.tolist.app.data.TaskEntity
import com.tolist.app.domain.WeeklyStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class WeeklyStatsTest {
    // A Thursday, so the window is not aligned to a week boundary and the
    // range edges are really tested.
    private val today = LocalDate.parse("2026-05-14")
    private val zone: ZoneId = ZoneId.systemDefault()

    private fun day(value: String): LocalDate = LocalDate.parse(value)

    private fun at(value: String, hour: Int = 12): Long =
        day(value).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    private fun completion(taskId: Long, value: String, hour: Int = 12) = TaskCompletionEntity(
        taskId = taskId,
        dateEpochDay = day(value).toEpochDay(),
        completedAtEpochMs = at(value, hour),
    )

    private fun habit(id: Long, name: String = "Habit $id", target: Int = 7) =
        HabitEntity(id = id, name = name, colorHex = 0L, targetPerWeek = target)

    private fun log(habitId: Long, value: String) =
        HabitLogEntity(habitId = habitId, dateEpochDay = day(value).toEpochDay())

    private fun focus(value: String, seconds: Int) = FocusSessionEntity(
        label = "",
        plannedMinutes = 25,
        elapsedSeconds = seconds,
        startedAtEpochMs = at(value) - seconds * 1000L,
        finishedAtEpochMs = at(value),
        completed = true,
    )

    @Test
    fun emptyDataHasNoActivity() {
        val result = WeeklyStats.calculate(today = today)
        assertFalse(result.hasData)
        assertEquals(7, result.days.size)
        assertEquals(today, result.days.last().date)
        assertEquals(today.minusDays(6), result.days.first().date)
        assertTrue(result.days.all { it.tasks == 0 && it.focusMinutes == 0 })
        assertEquals(0, result.current.tasksCompleted)
        assertEquals(0, result.current.focusMinutes)
        assertEquals(0f, result.current.habitRate, 0.0001f)
        assertNull(result.current.bestDay)
        assertEquals(0, result.longestStreak)
        assertTrue(result.habits.isEmpty())
    }

    @Test
    fun normalWeekCountsTasksFocusAndHabits() {
        val result = WeeklyStats.calculate(
            today = today,
            completions = listOf(
                completion(1, "2026-05-12"),
                completion(2, "2026-05-12"),
                completion(3, "2026-05-14"),
            ),
            habits = listOf(habit(1), habit(2)),
            habitLogs = listOf(log(1, "2026-05-12"), log(1, "2026-05-13"), log(2, "2026-05-14")),
            focusSessions = listOf(focus("2026-05-12", 1500), focus("2026-05-14", 600)),
        )
        assertTrue(result.hasData)
        assertEquals(3, result.current.tasksCompleted)
        assertEquals(35, result.current.focusMinutes)
        // Three logged slots out of two habits times seven days.
        assertEquals(3f / 14f, result.current.habitRate, 0.0001f)
        assertEquals(3, result.days.sumOf { it.tasks })
        assertEquals(35, result.days.sumOf { it.focusMinutes })
        assertEquals(2, result.days.first { it.date == day("2026-05-12") }.tasks)
        assertEquals(25, result.days.first { it.date == day("2026-05-12") }.focusMinutes)
        assertEquals(1, result.days.first { it.date == day("2026-05-14") }.tasks)
        assertEquals(2, result.habits.size)
    }

    @Test
    fun deltasCompareWithThePreviousWeek() {
        val result = WeeklyStats.calculate(
            today = today,
            completions = listOf(
                // Previous window.
                completion(1, "2026-05-05"),
                // Current window.
                completion(2, "2026-05-12"),
                completion(3, "2026-05-12"),
                completion(4, "2026-05-13"),
            ),
            habits = listOf(habit(1), habit(2)),
            habitLogs = listOf(
                log(1, "2026-05-02"),
                log(1, "2026-05-12"),
                log(2, "2026-05-13"),
                log(1, "2026-05-14"),
            ),
            focusSessions = listOf(focus("2026-05-05", 1800), focus("2026-05-12", 2100)),
        )
        assertEquals(1, result.previous.tasksCompleted)
        assertEquals(2, result.taskDelta)
        assertEquals(30, result.previous.focusMinutes)
        assertEquals(5, result.focusDelta)
        // Previous 1/14, current 3/14.
        assertEquals(2f / 14f, result.habitRateDelta, 0.0001f)
        assertEquals(3, result.current.tasksCompleted)
        assertEquals(35, result.current.focusMinutes)
    }

    @Test
    fun bestDayIsTheBusiestDayAndPrefersTheNewestOnATie() {
        val busy = WeeklyStats.calculate(
            today = today,
            completions = listOf(completion(1, "2026-05-10"), completion(2, "2026-05-10"), completion(3, "2026-05-13")),
        )
        assertEquals(day("2026-05-10"), busy.current.bestDay)

        val tie = WeeklyStats.calculate(
            today = today,
            completions = listOf(
                completion(1, "2026-05-10"),
                completion(2, "2026-05-10"),
                completion(3, "2026-05-13"),
                completion(4, "2026-05-13"),
            ),
        )
        assertEquals(day("2026-05-13"), tie.current.bestDay)
    }

    @Test
    fun habitRateCountsEachDayOnceIsCappedAndNeedsHabits() {
        val duplicated = WeeklyStats.calculate(
            today = today,
            habits = listOf(habit(1)),
            habitLogs = listOf(log(1, "2026-05-12"), log(1, "2026-05-12")),
        )
        assertEquals(1f / 7f, duplicated.current.habitRate, 0.0001f)

        val capped = WeeklyStats.calculate(
            today = today,
            habits = listOf(habit(1, target = 3)),
            habitLogs = listOf(
                log(1, "2026-05-08"), log(1, "2026-05-09"), log(1, "2026-05-10"),
                log(1, "2026-05-11"), log(1, "2026-05-12"), log(1, "2026-05-13"),
                log(1, "2026-05-14"),
                // A stale log for a habit that no longer exists still cannot
                // push the rate past a full week.
                log(2, "2026-05-12"),
            ),
        )
        assertEquals(1f, capped.current.habitRate, 0.0001f)

        val noHabits = WeeklyStats.calculate(
            today = today,
            habitLogs = listOf(log(9, "2026-05-12")),
        )
        assertEquals(0f, noHabits.current.habitRate, 0.0001f)
    }

    @Test
    fun theWindowEdgesBelongToTheRightWeek() {
        val result = WeeklyStats.calculate(
            today = today,
            completions = listOf(
                completion(1, "2026-05-07"),
                completion(2, "2026-05-08"),
                completion(3, "2026-05-15"),
            ),
            focusSessions = listOf(focus("2026-04-30", 600)),
        )
        assertEquals(1, result.previous.tasksCompleted)
        assertEquals(1, result.current.tasksCompleted)
        assertEquals(0, result.current.focusMinutes)
        assertEquals(0, result.previous.focusMinutes)
    }

    @Test
    fun aTaskFinishedBeforeTheHistoryExistedStillCountsOnce() {
        val task = TaskEntity(
            id = 5,
            title = "Legacy",
            dateEpochDay = day("2026-05-12").toEpochDay(),
            completed = true,
            completedAtEpochMs = at("2026-05-12"),
        )
        val withoutHistory = WeeklyStats.calculate(today = today, tasks = listOf(task))
        assertEquals(1, withoutHistory.current.tasksCompleted)

        // The same completion in the history table must not be counted twice.
        val withHistory = WeeklyStats.calculate(
            today = today,
            tasks = listOf(task),
            completions = listOf(completion(5, "2026-05-12")),
        )
        assertEquals(1, withHistory.current.tasksCompleted)
    }

    @Test
    fun streaksComeFromTheHabitLogs() {
        val result = WeeklyStats.calculate(
            today = today,
            habits = listOf(habit(1), habit(2)),
            habitLogs = listOf(
                log(1, "2026-05-12"),
                log(1, "2026-05-13"),
                log(1, "2026-05-14"),
                log(2, "2026-05-14"),
            ),
        )
        val first = result.habits.first { it.habitId == 1L }
        assertEquals(3, first.streak)
        assertEquals(setOf(day("2026-05-12"), day("2026-05-13"), day("2026-05-14")), first.doneDays)
        assertEquals(3, result.longestStreak)
    }

    @Test
    fun focusMinutesRoundPerDay() {
        val result = WeeklyStats.calculate(
            today = today,
            focusSessions = listOf(focus("2026-05-12", 90), focus("2026-05-12", 90), focus("2026-05-13", 59)),
        )
        assertEquals(3, result.days.first { it.date == day("2026-05-12") }.focusMinutes)
        assertEquals(0, result.days.first { it.date == day("2026-05-13") }.focusMinutes)
        assertEquals(3, result.current.focusMinutes)
    }
}
