package com.tolist.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.tolist.app.MainActivity
import com.tolist.app.R
import com.tolist.app.data.TaskEntity
import com.tolist.app.data.ToListRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

object WidgetUpdater {
    private const val PREFS = "widget_cache"
    private const val KEY_BODY = "today_body"
    private const val KEY_DATE = "today_date"

    fun openAppIntent(context: Context, action: String?): Intent {
        return Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (action != null) putExtra("shortcut_action", action)
        }
    }

    fun refreshFromTasks(context: Context, tasks: List<TaskEntity>, pinSet: Boolean = false) {
        val today = LocalDate.now()
        val todayTasks = tasks
            .filter { !it.completed && it.dateEpochDay <= today.toEpochDay() }
            .sortedWith(compareBy({ it.dateEpochDay }, { if (it.timeMinutes < 0) Int.MAX_VALUE else it.timeMinutes }, { it.id }))
            .take(6)
        val lines = todayTasks.map { task ->
            val prefix = when {
                task.dateEpochDay < today.toEpochDay() -> "!"
                else -> "-"
            }
            val timeText = if (task.timeMinutes in 0..1439) {
                " " + LocalTime.of(task.timeMinutes / 60, task.timeMinutes % 60)
                    .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale.getDefault()))
            } else {
                ""
            }
            "$prefix ${task.title}$timeText"
        }
        val body = when {
            pinSet -> context.getString(R.string.widget_locked)
            lines.isEmpty() -> context.getString(R.string.widget_empty)
            else -> lines.joinToString("\n")
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BODY, body)
            .putString(KEY_DATE, today.toString())
            .apply()
    }

    fun isCacheCurrent(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getString(KEY_DATE, "") == LocalDate.now().toString()
    }

    fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val todayIds = manager.getAppWidgetIds(ComponentName(context, TodayWidgetProvider::class.java))
        todayIds.forEach { updateTodayWidget(context, manager, it) }
        val quickIds = manager.getAppWidgetIds(ComponentName(context, QuickCaptureWidgetProvider::class.java))
        quickIds.forEach { updateQuickWidget(context, manager, it) }
    }

    fun updateTodayWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val cachedDate = prefs.getString(KEY_DATE, "")
        val body = if (cachedDate == LocalDate.now().toString()) {
            prefs.getString(KEY_BODY, null) ?: context.getString(R.string.widget_empty)
        } else {
            context.getString(R.string.widget_empty)
        }
        val views = RemoteViews(context.packageName, R.layout.widget_today)
        val dateText = LocalDate.now()
            .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault()))
        views.setTextViewText(R.id.widget_title, "${context.getString(R.string.widget_today_title)} - $dateText")
        views.setTextViewText(R.id.widget_body, body)
        val openPending = PendingIntent.getActivity(
            context,
            1001,
            openAppIntent(context, null),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_root, openPending)
        views.setOnClickPendingIntent(R.id.widget_title, openPending)
        views.setOnClickPendingIntent(R.id.widget_body, openPending)
        val addPending = PendingIntent.getActivity(
            context,
            1002,
            openAppIntent(context, "create"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_add, addPending)
        manager.updateAppWidget(widgetId, views)
    }

    fun updateQuickWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val views = RemoteViews(context.packageName, R.layout.widget_quick)
        val addPending = PendingIntent.getActivity(
            context,
            1003,
            openAppIntent(context, "create"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_quick_root, addPending)
        views.setOnClickPendingIntent(R.id.widget_quick_title, addPending)
        manager.updateAppWidget(widgetId, views)
    }
}

class TodayWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == AppWidgetManager.ACTION_APPWIDGET_UPDATE && !WidgetUpdater.isCacheCurrent(context)) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val repo = ToListRepository(context)
                    val tasks = repo.tasks.first()
                    val currentSettings = repo.prefs.current()
                    WidgetUpdater.refreshFromTasks(context, tasks, currentSettings.pinHash.isNotBlank())
                    WidgetUpdater.updateAll(context)
                } catch (e: Exception) {
                    android.util.Log.e("tolist", "widget refresh failed", e)
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }
        super.onReceive(context, intent)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetUpdater.updateTodayWidget(context, appWidgetManager, it) }
    }
}

class QuickCaptureWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetUpdater.updateQuickWidget(context, appWidgetManager, it) }
    }
}
