package com.tolist.app.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.provider.CalendarContract
import com.tolist.app.domain.CalendarLogic
import java.time.ZoneId
import java.util.TimeZone

object CalendarSync {
    /**
     * The first writable calendar, or 0 when none allows edits. Never falls
     * back to a read-only calendar, and a provider failure reads as no
     * calendar instead of crashing the app.
     */
    private fun firstCalendarId(context: Context): Long {
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
        )
        val rows = mutableListOf<CalendarLogic.CalendarRow>()
        try {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.VISIBLE} = 1",
                null,
                "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} DESC, ${CalendarContract.Calendars._ID} ASC",
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    rows.add(CalendarLogic.CalendarRow(cursor.getLong(0), cursor.getInt(1)))
                }
            }
        } catch (e: Exception) {
            return 0L
        }
        return CalendarLogic.writableCalendarId(rows)
    }

    /**
     * Updates the task's event in place when it already exists, otherwise
     * inserts one. Returns the event id, or 0 when nothing could be written.
     */
    fun upsert(context: Context, task: TaskEntity): Long {
        val resolver = context.contentResolver
        val (startMs, endMs) = CalendarLogic.eventWindow(
            task.dateEpochDay,
            task.timeMinutes,
            ZoneId.systemDefault(),
        )
        val values = ContentValues().apply {
            put(CalendarContract.Events.TITLE, task.title)
            // Always written so an in-place update clears old notes too.
            put(CalendarContract.Events.DESCRIPTION, task.notes)
            put(CalendarContract.Events.DTSTART, startMs)
            put(CalendarContract.Events.DTEND, endMs)
            put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
            put(CalendarContract.Events.ALL_DAY, 0)
            put(CalendarContract.Events.HAS_ALARM, if (task.reminderMinutesBefore >= 0) 1 else 0)
        }

        var eventId = task.calendarEventId
        if (eventId > 0L) {
            val updated = try {
                resolver.update(
                    ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId),
                    values,
                    null,
                    null,
                )
            } catch (e: Exception) {
                // The old event may still exist, so inserting here could
                // leave a duplicate. Keep the stored id and try again later.
                return 0L
            }
            if (CalendarLogic.eventAction(eventId, updated) == CalendarLogic.EventAction.INSERT) {
                eventId = 0L
            }
        }
        if (eventId <= 0L) {
            val calendarId = firstCalendarId(context)
            if (calendarId <= 0L) return 0L
            values.put(CalendarContract.Events.CALENDAR_ID, calendarId)
            val uri = try {
                resolver.insert(CalendarContract.Events.CONTENT_URI, values)
            } catch (e: Exception) {
                null
            } ?: return 0L
            eventId = ContentUris.parseId(uri)
        }
        replaceReminder(context, task, eventId)
        return eventId
    }

    /**
     * Keeps exactly one reminder for the event, so an update does not stack a
     * second alert on top of the old one.
     */
    private fun replaceReminder(context: Context, task: TaskEntity, eventId: Long) {
        if (eventId <= 0L) return
        try {
            val resolver = context.contentResolver
            resolver.delete(
                CalendarContract.Reminders.CONTENT_URI,
                "${CalendarContract.Reminders.EVENT_ID} = ?",
                arrayOf(eventId.toString()),
            )
            if (task.reminderMinutesBefore >= 0) {
                val reminderValues = ContentValues().apply {
                    put(CalendarContract.Reminders.EVENT_ID, eventId)
                    put(CalendarContract.Reminders.MINUTES, task.reminderMinutesBefore)
                    put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
                }
                resolver.insert(CalendarContract.Reminders.CONTENT_URI, reminderValues)
            }
        } catch (e: Exception) {
            // The event itself is still useful without a device reminder.
        }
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
