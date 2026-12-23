package com.tolist.app.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * When a task reminder fires. The editor and quick add share this rule:
 * a task without a time is treated as 09:00 on its date.
 */
object ReminderTime {
    /** The moment a reminder fires for a task, using its time or 09:00 when it has none. */
    fun trigger(dateEpochDay: Long, timeMinutes: Int, reminderMinutesBefore: Int): LocalDateTime {
        val base = if (timeMinutes in 0..1439) {
            LocalTime.of(timeMinutes / 60, timeMinutes % 60)
        } else {
            LocalTime.of(9, 0)
        }
        return LocalDateTime.of(LocalDate.ofEpochDay(dateEpochDay), base)
            .minusMinutes(reminderMinutesBefore.toLong())
    }

    /** True when a reminder is set and its trigger is not in the future. */
    fun isPast(
        dateEpochDay: Long,
        timeMinutes: Int,
        reminderMinutesBefore: Int,
        now: LocalDateTime = LocalDateTime.now(),
    ): Boolean {
        if (reminderMinutesBefore < 0) return false
        return !trigger(dateEpochDay, timeMinutes, reminderMinutesBefore).isAfter(now)
    }
}

/**
 * A notification action belongs to the occurrence it was posted for. A
 * repeating task moves on after a completion while the old notification can
 * still be on screen, so its Done action must not complete the next one.
 */
object ReminderAction {
    fun matchesOccurrence(taskDateEpochDay: Long, intentDateEpochDay: Long?): Boolean =
        intentDateEpochDay == null || intentDateEpochDay == taskDateEpochDay
}

/** User facing text of a reminder notification, in the app language. */
object ReminderText {
    /** The task date as a localized date, never the ISO form. */
    fun dateText(epochDay: Long, locale: Locale): String =
        LocalDate.ofEpochDay(epochDay)
            .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
}

/**
 * Rules for delivering a reminder that was missed while the device was off.
 * A reminder is only posted once per trigger time, so a boot, a date change
 * or a second boot in the same day cannot post it again.
 */
object ReminderDedupe {
    /** How far back a missed reminder is still worth posting. */
    const val MISSED_WINDOW_MS: Long = 24L * 60L * 60L * 1000L

    /** True when [triggerMs] fired recently enough to be delivered late. */
    fun isMissed(triggerMs: Long, nowMs: Long, windowMs: Long = MISSED_WINDOW_MS): Boolean {
        if (triggerMs == Long.MAX_VALUE) return false
        return triggerMs in (nowMs - windowMs)..nowMs
    }

    /**
     * True when nothing has been posted for this task at or after [triggerMs].
     * [lastNotifiedMs] is the time of the last posted notification, so a snooze
     * that fired later also counts as already delivered.
     */
    fun shouldPost(triggerMs: Long, lastNotifiedMs: Long): Boolean {
        if (triggerMs == Long.MAX_VALUE) return false
        return lastNotifiedMs < triggerMs
    }
}
