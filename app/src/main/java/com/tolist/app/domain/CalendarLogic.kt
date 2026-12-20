package com.tolist.app.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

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
        rows.firstOrNull { it.id > 0L && it.accessLevel >= ACCESS_CONTRIBUTOR }?.id ?: 0L

    /** Start and end in epoch millis for a one hour event. */
    fun eventWindow(dateEpochDay: Long, timeMinutes: Int, zone: ZoneId): Pair<Long, Long> {
        val date = LocalDate.ofEpochDay(dateEpochDay)
        val time = if (timeMinutes in 0..1439) {
            LocalTime.of(timeMinutes / 60, timeMinutes % 60)
        } else {
            LocalTime.of(9, 0)
        }
        val start = LocalDateTime.of(date, time).atZone(zone).toInstant().toEpochMilli()
        return start to start + 60L * 60_000L
    }

    /**
     * Update the stored event in place when it exists and the update touched a
     * row, otherwise insert. A stale id (the event is gone) inserts again.
     */
    fun eventAction(existingEventId: Long, updatedRows: Int): EventAction =
        if (existingEventId > 0L && updatedRows > 0) EventAction.UPDATE else EventAction.INSERT
}
