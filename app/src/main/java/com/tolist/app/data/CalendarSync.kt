package com.tolist.app.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.provider.CalendarContract
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.TimeZone

object CalendarSync {
    private fun firstCalendarId(context: Context): Long {
        val projection = arrayOf(CalendarContract.Calendars._ID)
        context.contentResolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            projection,
            "${CalendarContract.Calendars.VISIBLE} = 1",
            null,
            "${CalendarContract.Calendars._ID} ASC",
        )?.use { cursor ->
            if (cursor.moveToFirst()) return cursor.getLong(0)
        }
        return 0L
    }

    fun upsert(context: Context, task: TaskEntity): Long {
        val calendarId = firstCalendarId(context)
        if (calendarId <= 0L) return 0L
        if (task.calendarEventId > 0L) delete(context, task.calendarEventId)
        val date = LocalDate.ofEpochDay(task.dateEpochDay)
        val startTime = if (task.timeMinutes >= 0) {
            LocalDateTime.of(date, java.time.LocalTime.of(task.timeMinutes / 60, task.timeMinutes % 60))
        } else {
            LocalDateTime.of(date, java.time.LocalTime.of(9, 0))
        }
        val startMs = startTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val endMs = startMs + 60L * 60_000L
        val values = ContentValues().apply {
            put(CalendarContract.Events.TITLE, task.title)
            if (task.notes.isNotBlank()) put(CalendarContract.Events.DESCRIPTION, task.notes)
            put(CalendarContract.Events.DTSTART, startMs)
            put(CalendarContract.Events.DTEND, endMs)
            put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
            put(CalendarContract.Events.CALENDAR_ID, calendarId)
            put(CalendarContract.Events.ALL_DAY, 0)
            put(CalendarContract.Events.HAS_ALARM, if (task.reminderMinutesBefore >= 0) 1 else 0)
        }
        val uri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values) ?: return 0L
        val eventId = ContentUris.parseId(uri)
        if (task.reminderMinutesBefore >= 0 && eventId > 0L) {
            val reminderValues = ContentValues().apply {
                put(CalendarContract.Reminders.EVENT_ID, eventId)
                put(CalendarContract.Reminders.MINUTES, task.reminderMinutesBefore)
                put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
            }
            try {
                context.contentResolver.insert(CalendarContract.Reminders.CONTENT_URI, reminderValues)
            } catch (e: Exception) {
                // The event itself is still useful without a device reminder.
            }
        }
        return eventId
    }

    fun delete(context: Context, eventId: Long) {
        if (eventId <= 0L) return
        try {
            val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
            context.contentResolver.delete(uri, null, null)
        } catch (e: Exception) {
            // Event may already be gone.
        }
    }
}
