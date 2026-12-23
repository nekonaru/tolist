package com.tolist.app.domain

import com.tolist.app.data.FocusSessionEntity
import com.tolist.app.data.HabitEntity
import com.tolist.app.data.HabitLogEntity
import com.tolist.app.data.TaskCompletionEntity
import com.tolist.app.data.TaskEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Seven day activity summary for the statistics screen.
 *
 * The current window is the seven days up to and including [today], and the
 * previous window is the seven days right before it. A completion counts on
 * the day it was checked off, so a repeated occurrence finished late still
 * lands on the day the work happened. Focus time counts on the day the
 * session finished. The habit rate is the share of habit slots (one per
 * habit per day) that were logged.
 *
 * Everything is pure and takes plain lists, so each rule is covered by JVM
 * unit tests.
 */
object WeeklyStats {
    const val DAYS = 7

    /** One day of the current window: tasks finished and focus minutes. */
    data class Day(val date: LocalDate, val tasks: Int, val focusMinutes: Int)

    /** Totals for one seven day window. */
    data class Week(
        val tasksCompleted: Int,
        val focusMinutes: Int,
        val habitRate: Float,
        val bestDay: LocalDate?,
    )

    /** One habit in the current window: which days were logged and its streak. */
    data class HabitWeek(
        val habitId: Long,
        val name: String,
        val doneDays: Set<LocalDate>,
        val streak: Int,
    )

    data class Result(
        val days: List<Day>,
        val current: Week,
        val previous: Week,
        val taskDelta: Int,
        val focusDelta: Int,
        val habitRateDelta: Float,
        val habits: List<HabitWeek>,
        val longestStreak: Int,
        val hasData: Boolean,
    )

    fun calculate(
        today: LocalDate,
        tasks: List<TaskEntity> = emptyList(),
        completions: List<TaskCompletionEntity> = emptyList(),
        habits: List<HabitEntity> = emptyList(),
        habitLogs: List<HabitLogEntity> = emptyList(),
        focusSessions: List<FocusSessionEntity> = emptyList(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Result {
        val completedDays = completedDays(tasks, completions, zone)
        val focusSeconds = focusSecondsByDay(focusSessions, zone)
        // The unique index already keeps one row per habit and day, the
        // distinct is a guard so a caller with a loose list cannot inflate.
        val donePerHabit = habitLogs
            .filter { it.done }
            .distinctBy { it.habitId to it.dateEpochDay }
            .groupBy({ it.habitId }, { LocalDate.ofEpochDay(it.dateEpochDay) })

        val currentStart = today.minusDays((DAYS - 1).toLong())
        val previousStart = currentStart.minusDays(DAYS.toLong())

        val current = week(currentStart, completedDays, focusSeconds, donePerHabit, habits.size)
        val previous = week(previousStart, completedDays, focusSeconds, donePerHabit, habits.size)

        val days = (0 until DAYS).map { offset ->
            val date = currentStart.plusDays(offset.toLong())
            Day(
                date = date,
                tasks = completedDays.count { it == date },
                focusMinutes = (focusSeconds[date] ?: 0) / 60,
            )
        }
        val habitWeeks = habits.map { habit ->
            val done = donePerHabit[habit.id].orEmpty()
            HabitWeek(
                habitId = habit.id,
                name = habit.name,
                doneDays = done.filter { it in currentStart..today }.toSet(),
                streak = HabitLogic.streak(done.toSet(), today, habit.targetPerWeek),
            )
        }
        return Result(
            days = days,
            current = current,
            previous = previous,
            taskDelta = current.tasksCompleted - previous.tasksCompleted,
            focusDelta = current.focusMinutes - previous.focusMinutes,
            habitRateDelta = current.habitRate - previous.habitRate,
            habits = habitWeeks,
            longestStreak = habitWeeks.maxOfOrNull { it.streak } ?: 0,
            hasData = current.tasksCompleted > 0 || current.focusMinutes > 0 || current.habitRate > 0f,
        )
    }

    /**
     * Days with a finished task, from the completion history plus any task
     * completed before that history existed. A task already in the history
     * is never counted twice.
     */
    private fun completedDays(
        tasks: List<TaskEntity>,
        completions: List<TaskCompletionEntity>,
        zone: ZoneId,
    ): List<LocalDate> {
        fun dayOf(epochMs: Long): LocalDate = Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate()
        val fromHistory = completions.map { completion ->
            if (completion.completedAtEpochMs > 0) {
                dayOf(completion.completedAtEpochMs)
            } else {
                LocalDate.ofEpochDay(completion.dateEpochDay)
            }
        }
        val recorded = completions.map { it.taskId to it.dateEpochDay }.toSet()
        val fromTasks = tasks
            .filter { it.completed && it.completedAtEpochMs > 0 && (it.id to it.dateEpochDay) !in recorded }
            .map { dayOf(it.completedAtEpochMs) }
        return fromHistory + fromTasks
    }

    private fun focusSecondsByDay(sessions: List<FocusSessionEntity>, zone: ZoneId): Map<LocalDate, Int> {
        val seconds = mutableMapOf<LocalDate, Int>()
        sessions.forEach { session ->
            if (session.finishedAtEpochMs <= 0 || session.elapsedSeconds <= 0) return@forEach
            val day = Instant.ofEpochMilli(session.finishedAtEpochMs).atZone(zone).toLocalDate()
            seconds[day] = (seconds[day] ?: 0) + session.elapsedSeconds
        }
        return seconds
    }

    private fun week(
        start: LocalDate,
        completedDays: List<LocalDate>,
        focusSeconds: Map<LocalDate, Int>,
        habitDays: Map<Long, List<LocalDate>>,
        habitCount: Int,
    ): Week {
        val end = start.plusDays((DAYS - 1).toLong())
        val dates = (0 until DAYS).map { start.plusDays(it.toLong()) }
        val tasks = completedDays.count { it in start..end }
        val focus = dates.sumOf { focusSeconds[it] ?: 0 } / 60
        val habitDone = habitDays.values.sumOf { days -> days.count { it in start..end } }
        val rate = if (habitCount <= 0) {
            0f
        } else {
            (habitDone.toFloat() / (habitCount * DAYS)).coerceIn(0f, 1f)
        }
        val bestDay = dates
            .maxWithOrNull(
                compareBy(
                    { day: LocalDate -> completedDays.count { it == day } },
                    { day: LocalDate -> day.toEpochDay() },
                ),
            )
            ?.takeIf { day -> completedDays.any { it == day } }
        return Week(tasksCompleted = tasks, focusMinutes = focus, habitRate = rate, bestDay = bestDay)
    }
}
