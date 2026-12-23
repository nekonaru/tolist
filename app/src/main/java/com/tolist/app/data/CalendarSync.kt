package com.tolist.app.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.provider.CalendarContract
import com.tolist.app.domain.CalendarLogic
import java.time.ZoneId

object CalendarSync {
    /** A calendar on the device that tasks can be written to. */
    data class DeviceCalendar(val id: Long, val name: String, val account: String)

    /**
     * Every visible calendar row, best access first. A provider failure reads
     * as no calendar instead of crashing the app, and without the calendar
     * permission the query returns nothing.
     */
    private fun calendarRows(context: Context): List<CalendarLogic.CalendarRow> {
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
            return emptyList()
        }
        return rows
    }

    /**
     * The calendars the user can pick from, with their display name and
     * account, in the same order as [calendarRows]. Read-only calendars are
     * left out because an event could never be written to them.
     */
    fun writableCalendars(context: Context): List<DeviceCalendar> {
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
        )
        val result = mutableListOf<DeviceCalendar>()
        try {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.VISIBLE} = 1",
                null,
                "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} DESC, ${CalendarContract.Calendars._ID} ASC",
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val row = CalendarLogic.CalendarRow(cursor.getLong(0), cursor.getInt(1))
                    if (!CalendarLogic.isWritable(row)) continue
                    result.add(
                        DeviceCalendar(
                            id = row.id,
                            name = cursor.getString(2) ?: "",
                            account = cursor.getString(3) ?: "",
                        ),
                    )
                }
            }
        } catch (e: Exception) {
            return emptyList()
        }
        return result
    }

    /**
     * Updates the task's event in place when it already exists, otherwise
     * inserts one into [preferredCalendarId] (or the first writable calendar
     * when that one is gone or read-only). A task without a time becomes an
     * all-day event. The device reminder is only written when [withReminder]
     * is true, because tolist already notifies on its own. Returns the event
     * id, or 0 when nothing could be written.
     */
    fun upsert(
        context: Context,
        task: TaskEntity,
        withReminder: Boolean = false,
        preferredCalendarId: Long = 0L,
    ): Long {
        val resolver = context.contentResolver
        val window = CalendarLogic.eventWindow(
            task.dateEpochDay,
            task.timeMinutes,
            ZoneId.systemDefault(),
        )
        val values = ContentValues().apply {
            put(CalendarContract.Events.TITLE, task.title)
            // Always written so an in-place update clears old notes too.
            put(CalendarContract.Events.DESCRIPTION, task.notes)
            put(CalendarContract.Events.DTSTART, window.startMs)
            put(CalendarContract.Events.DTEND, window.endMs)
            put(CalendarContract.Events.EVENT_TIMEZONE, window.timeZone)
            put(CalendarContract.Events.ALL_DAY, if (window.allDay) 1 else 0)
            put(CalendarContract.Events.HAS_ALARM, if (withReminder && task.reminderMinutesBefore >= 0) 1 else 0)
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
            val calendarId = CalendarLogic.chooseCalendarId(preferredCalendarId, calendarRows(context))
            if (calendarId <= 0L) return 0L
            values.put(CalendarContract.Events.CALENDAR_ID, calendarId)
            val uri = try {
                resolver.insert(CalendarContract.Events.CONTENT_URI, values)
            } catch (e: Exception) {
                null
            } ?: return 0L
            eventId = ContentUris.parseId(uri)
        }
        replaceReminder(context, task, eventId, withReminder)
        return eventId
    }

    /**
     * Keeps at most one reminder for the event, so an update does not stack a
     * second alert on top of the old one. With [withReminder] off, any old
     * device reminder is removed instead.
     */
    private fun replaceReminder(context: Context, task: TaskEntity, eventId: Long, withReminder: Boolean) {
        if (eventId <= 0L) return
        try {
            val resolver = context.contentResolver
            resolver.delete(
                CalendarContract.Reminders.CONTENT_URI,
                "${CalendarContract.Reminders.EVENT_ID} = ?",
                arrayOf(eventId.toString()),
            )
            if (withReminder && task.reminderMinutesBefore >= 0) {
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
