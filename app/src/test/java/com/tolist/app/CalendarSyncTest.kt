package com.tolist.app

import android.content.Context
import android.provider.CalendarContract
import androidx.test.core.app.ApplicationProvider
import com.tolist.app.data.CalendarSync
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** Reads the device calendar list through a fake provider cursor. */
// RoboCursor and ShadowContentResolver.setCursor are the only way to feed a
// cursor to a ContentResolver query in Robolectric 4.14.
@Suppress("DEPRECATION")
@RunWith(RobolectricTestRunner::class)
class CalendarSyncTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun cursor(vararg rows: Triple<Long, Int, String>): org.robolectric.fakes.RoboCursor {
        val cursor = org.robolectric.fakes.RoboCursor()
        cursor.setColumnNames(
            listOf(
                CalendarContract.Calendars._ID,
                CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
                CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
                CalendarContract.Calendars.ACCOUNT_NAME,
            ),
        )
        cursor.setResults(
            rows.map { (id, access, name) ->
                arrayOf<Any>(id, access, name, "account@example.com")
            }.toTypedArray(),
        )
        return cursor
    }

    @Test
    fun readOnlyCalendarsAreNotOffered() {
        shadowOf(context.contentResolver).setCursor(
            CalendarContract.Calendars.CONTENT_URI,
            cursor(
                Triple(3L, 700, "Personal"),
                Triple(9L, 200, "Holidays"),
                Triple(12L, 500, "Work"),
            ),
        )
        val calendars = CalendarSync.writableCalendars(context)
        assertEquals(listOf(3L, 12L), calendars.map { it.id })
        assertEquals(listOf("Personal", "Work"), calendars.map { it.name })
    }

    @Test
    fun aProviderFailureReadsAsNoCalendar() {
        // No cursor is registered for the calendar authority, which is what a
        // failing or missing provider looks like to the query.
        assertEquals(emptyList<CalendarSync.DeviceCalendar>(), CalendarSync.writableCalendars(context))
    }
}
