package com.tolist.app

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.tolist.app.domain.WidgetClock
import com.tolist.app.widget.WidgetMidnight
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class WidgetMidnightTest {
    @Test
    fun scheduleArmsAnInexactAlarmForJustAfterMidnight() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val now = System.currentTimeMillis()
        WidgetMidnight.schedule(context, now)
        val shadow = Shadows.shadowOf(context.getSystemService(AlarmManager::class.java))
        val alarm = requireNotNull(shadow.scheduledAlarms.firstOrNull())
        // Inexact RTC, so no exact alarm permission is needed and the device
        // is not woken while the screen is off.
        assertEquals(AlarmManager.RTC, alarm.getType())
        assertEquals(WidgetClock.nextMidnightMs(now, ZoneId.systemDefault()), alarm.getTriggerAtMs())
    }
}
