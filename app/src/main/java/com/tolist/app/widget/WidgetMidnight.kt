package com.tolist.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.tolist.app.data.RepositoryProvider
import com.tolist.app.domain.WidgetClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.ZoneId

/**
 * Reloads the widgets just after midnight. ACTION_DATE_CHANGED is not
 * delivered to manifest receivers on modern Android, so an inexact alarm (no
 * exact alarm permission needed) is armed instead and re-arms itself each
 * time it fires.
 */
object WidgetMidnight {
    const val ACTION = "com.tolist.app.WIDGET_MIDNIGHT"
    private const val REQUEST_CODE = 910010

    fun schedule(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, WidgetMidnightReceiver::class.java).setAction(ACTION)
        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val triggerAt = WidgetClock.nextMidnightMs(nowMs, ZoneId.systemDefault())
        try {
            // Inexact on purpose: five seconds after midnight is enough and
            // works without the exact alarm permission.
            alarmManager.set(AlarmManager.RTC, triggerAt, pending)
        } catch (e: SecurityException) {
            // A restricted device may refuse the alarm. The widgets still
            // reload the next time the app opens, so nothing is lost.
        }
    }
}

class WidgetMidnightReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != WidgetMidnight.ACTION) return
        WidgetMidnight.schedule(context)
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = RepositoryProvider.get(context)
                val tasks = repo.openTasksOnce()
                val pinSet = repo.prefs.current().pinHash.isNotBlank()
                WidgetUpdater.refreshFromTasks(context, tasks, pinSet)
                WidgetUpdater.updateAll(context)
            } catch (e: Exception) {
                android.util.Log.e("tolist", "widget midnight refresh failed", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
