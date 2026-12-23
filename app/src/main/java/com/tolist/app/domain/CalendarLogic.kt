package com.tolist.app.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Pure calendar decisions, kept apart from the ContentResolver code so they
 * can be unit tested without a device.
 */
object CalendarLogic {
    /** CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR, the lowest write level. */
    const val ACCESS_CONTRIBUTOR = 500

    data class CalendarRow(val id: Long, val accessLevel: Int)

    enum class EventAction { UPDATE, INSERT }

    /**
     * The first writable calendar in [rows], or 0 when every calendar is read
     * only. A read-only calendar is never used as a fallback.
     */
    fun writableCalendarId(rows: List<CalendarRow>): Long =
        writableCalendars(rows).firstOrNull()?.id ?: 0L

    /** Every calendar a task may be written to, in the order they were given. */
    fun writableCalendars(rows: List<CalendarRow>): List<CalendarRow> = rows.filter(::isWritable)

    /** True for a calendar row that exists and allows at least contributions. */
    fun isWritable(row: CalendarRow): Boolean =
        row.id > 0L && row.accessLevel >= ACCESS_CONTRIBUTOR

    /**
     * The calendar the user picked when it is still writable, otherwise the
     * first writable one. A deleted or now read-only calendar never blocks a
     * sync, and a stale id is never written to.
     */
    fun chooseCalendarId(preferredId: Long, rows: List<CalendarRow>): Long {
        val writable = writableCalendars(rows)
        if (writable.any { it.id == preferredId }) return preferredId
        return writable.firstOrNull()?.id ?: 0L
    }

    /**
     * One calendar event: a one hour event at the task time, or a whole day
     * event when the task has no time. All-day events must be stored at
     * midnight UTC with the UTC time zone, as CalendarContract requires.
     */
    data class EventWindow(
        val startMs: Long,
        val endMs: Long,
        val allDay: Boolean,
        val timeZone: String,
    )

    fun eventWindow(dateEpochDay: Long, timeMinutes: Int, zone: ZoneId): EventWindow {
        val date = LocalDate.ofEpochDay(dateEpochDay)
        if (timeMinutes !in 0..1439) {
            val start = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            return EventWindow(start, start + 24L * 60L * 60_000L, allDay = true, timeZone = "UTC")
        }
        val time = LocalTime.of(timeMinutes / 60, timeMinutes % 60)
        val start = LocalDateTime.of(date, time).atZone(zone).toInstant().toEpochMilli()
        return EventWindow(start, start + 60L * 60_000L, allDay = false, timeZone = zone.id)
    }

    /**
     * Update the stored event in place when it exists and the update touched a
     * row, otherwise insert. A stale id (the event is gone) inserts again.
     */
    fun eventAction(existingEventId: Long, updatedRows: Int): EventAction =
        if (existingEventId > 0L && updatedRows > 0) EventAction.UPDATE else EventAction.INSERT
}
