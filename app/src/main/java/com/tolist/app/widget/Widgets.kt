package com.tolist.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import com.tolist.app.MainActivity
import com.tolist.app.R
import com.tolist.app.data.LanguagePrefs
import com.tolist.app.data.RepositoryProvider
import com.tolist.app.data.TaskEntity
import com.tolist.app.domain.RepeatLogic
import com.tolist.app.domain.WidgetMask
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val DEFAULT_WIDGET_ACCENT = 0xFF2563EB.toInt()

/**
 * Colors for one configured widget. Null means the widget was never
 * configured and its layout keeps the original look.
 */
private data class WidgetLook(
    val accent: Int,
    val text: Int,
    val body: Int,
    val muted: Int,
    val warning: Int,
    val background: Int,
)

private fun lookFor(context: Context, widgetId: Int): WidgetLook? {
    val prefs = context.getSharedPreferences(WidgetAppearance.PREFS, Context.MODE_PRIVATE)
    val hasAccent = prefs.contains(WidgetAppearance.accentKey(widgetId))
    val hasBackground = prefs.contains(WidgetAppearance.darkKey(widgetId))
    if (!hasAccent && !hasBackground) return null
    val dark = prefs.getBoolean(WidgetAppearance.darkKey(widgetId), false)
    val saved = prefs.getInt(WidgetAppearance.accentKey(widgetId), 0)
    val baseAccent = if (saved != 0) saved else DEFAULT_WIDGET_ACCENT
    return WidgetLook(
        // Blend toward white on dark backgrounds so accent text stays readable.
        accent = if (dark) ColorUtils.blendARGB(baseAccent, android.graphics.Color.WHITE, 0.35f) else baseAccent,
        text = if (dark) 0xFFF1F5F9.toInt() else 0xFF111827.toInt(),
        body = if (dark) 0xFFE2E8F0.toInt() else 0xFF374151.toInt(),
        muted = if (dark) 0xFF94A3B8.toInt() else 0xFF6B7280.toInt(),
        warning = if (dark) 0xFFF87171.toInt() else 0xFFDC2626.toInt(),
        background = if (dark) R.drawable.widget_bg_dark else R.drawable.widget_bg,
    )
}

private fun RemoteViews.applyLook(
    look: WidgetLook?,
    rootId: Int,
    accentIds: IntArray = IntArray(0),
    textIds: IntArray = IntArray(0),
    bodyIds: IntArray = IntArray(0),
    mutedIds: IntArray = IntArray(0),
) {
    if (look == null) return
    setInt(rootId, "setBackgroundResource", look.background)
    accentIds.forEach { setTextColor(it, look.accent) }
    textIds.forEach { setTextColor(it, look.text) }
    bodyIds.forEach { setTextColor(it, look.body) }
    mutedIds.forEach { setTextColor(it, look.muted) }
}

/**
 * How many open tasks fall on each day of [from]..[to], repeating tasks
 * expanded. Completed tasks are skipped, so the week and month widgets agree
 * with the count widget.
 */
internal fun openOccurrenceCounts(
    tasks: List<TaskEntity>,
    from: LocalDate,
    to: LocalDate,
): Map<LocalDate, Int> {
    val counts = mutableMapOf<LocalDate, Int>()
    tasks.filter { !it.completed }.forEach { task ->
        RepeatLogic.expand(
            start = LocalDate.ofEpochDay(task.dateEpochDay),
            repeatType = task.repeatType,
            interval = task.repeatInterval,
            weekdaysBitmask = task.repeatWeekdays,
            fromInclusive = from,
            toInclusive = to,
            anchorDay = task.repeatAnchorDay,
        ).forEach { day -> counts[day] = (counts[day] ?: 0) + 1 }
    }
    return counts
}

object WidgetUpdater {
    private const val PREFS = "widget_cache"
    private const val KEY_BODY = "today_body"
    private const val KEY_DATE = "today_date"
    private const val KEY_TODAY_COUNT = "today_count"
    private const val KEY_OVERDUE_COUNT = "overdue_count"
    private const val KEY_WEEK_COUNTS = "week_counts"
    private const val KEY_MONTH_COUNTS = "month_counts"
    private const val KEY_MONTH_KEY = "month_key"
    private const val KEY_NEXT_BODY = "next_body"

    fun openAppIntent(context: Context, action: String?): Intent {
        return Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (action != null) putExtra("shortcut_action", action)
        }
    }

    fun refreshFromTasks(context: Context, tasks: List<TaskEntity>, pinSet: Boolean) {
        // A widget receiver is not an activity: read text in the in-app
        // language and format dates with the same locale.
        val ui = LanguagePrefs.wrap(context)
        val locale = LanguagePrefs.locale(context)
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
                    .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
            } else {
                ""
            }
            "$prefix ${task.title}$timeText"
        }
        val lockedText = ui.getString(R.string.widget_locked)
        val todayContent = if (lines.isEmpty()) ui.getString(R.string.widget_empty) else lines.joinToString("\n")
        val body = WidgetMask.body(pinSet, todayContent, lockedText)
        val openTasks = tasks.filter { !it.completed }
        val todayCount = openTasks.count { it.dateEpochDay == today.toEpochDay() }
        val overdueCount = openTasks.count { it.dateEpochDay < today.toEpochDay() }
        val weekStart = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        val weekEnd = weekStart.plusDays(6)
        val weekOccurrences = openOccurrenceCounts(tasks, weekStart, weekEnd)
        val weekCounts = IntArray(7) { weekOccurrences[weekStart.plusDays(it.toLong())] ?: 0 }
        val month = java.time.YearMonth.now()
        val monthStart = month.atDay(1)
        val monthEnd = month.atEndOfMonth()
        val monthOccurrences = openOccurrenceCounts(tasks, monthStart, monthEnd)
        val monthCounts = IntArray(month.lengthOfMonth()) { monthOccurrences[month.atDay(it + 1)] ?: 0 }
        val upcomingLines = tasks
            .filter { !it.completed && it.dateEpochDay > today.toEpochDay() }
            .sortedWith(compareBy({ it.dateEpochDay }, { if (it.timeMinutes < 0) Int.MAX_VALUE else it.timeMinutes }, { it.id }))
            .take(5)
            .map { task ->
                val day = LocalDate.ofEpochDay(task.dateEpochDay)
                val dateText = day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale))
                val timeText = if (task.timeMinutes in 0..1439) {
                    " " + LocalTime.of(task.timeMinutes / 60, task.timeMinutes % 60)
                        .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
                } else {
                    ""
                }
                "- ${task.title} ($dateText$timeText)"
            }
        val nextContent = if (upcomingLines.isEmpty()) {
            ui.getString(R.string.widget_next_empty)
        } else {
            upcomingLines.joinToString("\n")
        }
        val nextBody = WidgetMask.body(pinSet, nextContent, lockedText)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_NEXT_BODY, nextBody)
            .putString(KEY_BODY, body)
            .putString(KEY_DATE, today.toString())
            .putInt(KEY_TODAY_COUNT, WidgetMask.count(pinSet, todayCount))
            .putInt(KEY_OVERDUE_COUNT, WidgetMask.count(pinSet, overdueCount))
            .putString(KEY_WEEK_COUNTS, WidgetMask.counts(pinSet, weekCounts.toList()).joinToString(","))
            .putString(KEY_MONTH_COUNTS, WidgetMask.counts(pinSet, monthCounts.toList()).joinToString(","))
            .putString(KEY_MONTH_KEY, month.toString())
            .apply()
    }

    fun isCacheCurrent(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getString(KEY_DATE, "") == LocalDate.now().toString()
    }

    fun updateAll(context: Context) {
        // Keep the midnight reload armed on every path that updates widgets:
        // app start, boot, a task change and the midnight alarm itself.
        WidgetMidnight.schedule(context)
        val manager = AppWidgetManager.getInstance(context)
        val todayIds = manager.getAppWidgetIds(ComponentName(context, TodayWidgetProvider::class.java))
        todayIds.forEach { updateTodayWidget(context, manager, it) }
        val quickIds = manager.getAppWidgetIds(ComponentName(context, QuickCaptureWidgetProvider::class.java))
        quickIds.forEach { updateQuickWidget(context, manager, it) }
        val countIds = manager.getAppWidgetIds(ComponentName(context, CountWidgetProvider::class.java))
        countIds.forEach { updateCountWidget(context, manager, it) }
        val weekIds = manager.getAppWidgetIds(ComponentName(context, WeekWidgetProvider::class.java))
        weekIds.forEach { updateWeekWidget(context, manager, it) }
        val monthIds = manager.getAppWidgetIds(ComponentName(context, MonthWidgetProvider::class.java))
        monthIds.forEach { updateMonthWidget(context, manager, it) }
        val inspirationIds = manager.getAppWidgetIds(ComponentName(context, InspirationWidgetProvider::class.java))
        inspirationIds.forEach { updateInspirationWidget(context, manager, it) }
        val nextIds = manager.getAppWidgetIds(ComponentName(context, NextWidgetProvider::class.java))
        nextIds.forEach { updateNextWidget(context, manager, it) }
    }

    fun updateNextWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val ui = LanguagePrefs.wrap(context)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val body = prefs.getString(KEY_NEXT_BODY, null) ?: ui.getString(R.string.widget_next_empty)
        val views = RemoteViews(context.packageName, R.layout.widget_next)
        views.setTextViewText(R.id.widget_next_body, body)
        val openPending = PendingIntent.getActivity(
            context,
            1008,
            openAppIntent(context, null),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_next_root, openPending)
        views.setOnClickPendingIntent(R.id.widget_next_title, openPending)
        views.setOnClickPendingIntent(R.id.widget_next_body, openPending)
        views.applyLook(
            lookFor(context, widgetId),
            rootId = R.id.widget_next_root,
            accentIds = intArrayOf(R.id.widget_next_title),
            bodyIds = intArrayOf(R.id.widget_next_body),
        )
        manager.updateAppWidget(widgetId, views)
    }

    fun updateInspirationWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val ui = LanguagePrefs.wrap(context)
        val quotes = ui.resources.getStringArray(R.array.inspiration_quotes)
        val dayOfYear = LocalDate.now().dayOfYear
        val quote = if (quotes.isEmpty()) "" else quotes[dayOfYear % quotes.size]
        val views = RemoteViews(context.packageName, R.layout.widget_inspiration)
        views.setTextViewText(R.id.widget_inspiration_text, quote)
        views.setTextViewText(
            R.id.widget_inspiration_date,
            LocalDate.now().format(
                DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(LanguagePrefs.locale(context)),
            ),
        )
        val openPending = PendingIntent.getActivity(
            context,
            1007,
            openAppIntent(context, null),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_inspiration_root, openPending)
        views.setOnClickPendingIntent(R.id.widget_inspiration_text, openPending)
        views.applyLook(
            lookFor(context, widgetId),
            rootId = R.id.widget_inspiration_root,
            accentIds = intArrayOf(R.id.widget_inspiration_title),
            textIds = intArrayOf(R.id.widget_inspiration_text),
            mutedIds = intArrayOf(R.id.widget_inspiration_date),
        )
        manager.updateAppWidget(widgetId, views)
    }

    fun updateMonthWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val month = java.time.YearMonth.now()
        val counts = if (prefs.getString(KEY_MONTH_KEY, "") == month.toString()) {
            (prefs.getString(KEY_MONTH_COUNTS, "") ?: "").split(",").mapNotNull { it.toIntOrNull() }
        } else {
            emptyList()
        }
        val views = RemoteViews(context.packageName, R.layout.widget_month)
        val monthTitle = month.format(
            java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", LanguagePrefs.locale(context)),
        )
        views.setTextViewText(R.id.month_title, monthTitle)
        val firstDayOffset = month.atDay(1).dayOfWeek.value - 1
        val length = month.lengthOfMonth()
        val today = LocalDate.now()
        val look = lookFor(context, widgetId)
        val highlight = look?.accent ?: context.getColor(com.tolist.app.R.color.widget_highlight)
        val normal = look?.body ?: context.getColor(com.tolist.app.R.color.widget_day)
        for (index in 0..41) {
            val id = context.resources.getIdentifier("month_day_$index", "id", context.packageName)
            val day = index - firstDayOffset + 1
            if (day in 1..length) {
                val count = counts.getOrNull(day - 1) ?: 0
                val isToday = today.year == month.year && today.monthValue == month.monthValue && today.dayOfMonth == day
                views.setTextViewText(id, if (count > 0) "$day •" else day.toString())
                views.setTextColor(id, if (isToday) highlight else normal)
            } else {
                views.setTextViewText(id, "")
            }
        }
        val openPending = PendingIntent.getActivity(
            context,
            1006,
            openAppIntent(context, "calendar"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.month_root, openPending)
        views.setOnClickPendingIntent(R.id.month_title, openPending)
        val weekdayIds = IntArray(7) { context.resources.getIdentifier("month_weekday_$it", "id", context.packageName) }
        views.applyLook(
            look,
            rootId = R.id.month_root,
            textIds = intArrayOf(R.id.month_title),
            mutedIds = weekdayIds,
        )
        manager.updateAppWidget(widgetId, views)
    }

    fun updateCountWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val ui = LanguagePrefs.wrap(context)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val current = prefs.getString(KEY_DATE, "") == LocalDate.now().toString()
        val todayCount = if (current) prefs.getInt(KEY_TODAY_COUNT, 0) else 0
        val overdueCount = if (current) prefs.getInt(KEY_OVERDUE_COUNT, 0) else 0
        val views = RemoteViews(context.packageName, R.layout.widget_count)
        views.setTextViewText(R.id.widget_count_number, (todayCount + overdueCount).toString())
        views.setTextViewText(R.id.widget_count_label, ui.getString(R.string.widget_count_title))
        views.setTextViewText(
            R.id.widget_count_overdue,
            if (overdueCount > 0) {
                ui.resources.getQuantityString(R.plurals.widget_count_overdue, overdueCount, overdueCount)
            } else {
                ""
            },
        )
        views.setContentDescription(
            R.id.widget_count_root,
            if (overdueCount > 0) {
                ui.resources.getQuantityString(
                    R.plurals.widget_count_description_overdue,
                    todayCount + overdueCount,
                    todayCount + overdueCount,
                    overdueCount,
                )
            } else {
                ui.resources.getQuantityString(
                    R.plurals.widget_count_description,
                    todayCount + overdueCount,
                    todayCount + overdueCount,
                )
            },
        )
        val openPending = PendingIntent.getActivity(
            context,
            1004,
            openAppIntent(context, "calendar"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_count_root, openPending)
        views.setOnClickPendingIntent(R.id.widget_count_number, openPending)
        val look = lookFor(context, widgetId)
        views.applyLook(
            look,
            rootId = R.id.widget_count_root,
            accentIds = intArrayOf(R.id.widget_count_number),
            textIds = intArrayOf(R.id.widget_count_label),
        )
        if (look != null) views.setTextColor(R.id.widget_count_overdue, look.warning)
        manager.updateAppWidget(widgetId, views)
    }

    fun updateWeekWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val current = prefs.getString(KEY_DATE, "") == LocalDate.now().toString()
        val counts = if (current) {
            (prefs.getString(KEY_WEEK_COUNTS, "") ?: "").split(",").mapNotNull { it.toIntOrNull() }
        } else {
            emptyList()
        }
        val views = RemoteViews(context.packageName, R.layout.widget_week)
        val weekStart = LocalDate.now().with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        val dayIds = intArrayOf(
            R.id.widget_week_day_0, R.id.widget_week_day_1, R.id.widget_week_day_2, R.id.widget_week_day_3,
            R.id.widget_week_day_4, R.id.widget_week_day_5, R.id.widget_week_day_6,
        )
        val countIds = intArrayOf(
            R.id.widget_week_count_0, R.id.widget_week_count_1, R.id.widget_week_count_2, R.id.widget_week_count_3,
            R.id.widget_week_count_4, R.id.widget_week_count_5, R.id.widget_week_count_6,
        )
        val locale = LanguagePrefs.locale(context)
        for (index in 0..6) {
            val day = weekStart.plusDays(index.toLong())
            views.setTextViewText(dayIds[index], day.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, locale))
            views.setTextViewText(countIds[index], (counts.getOrNull(index) ?: 0).toString())
        }
        val openPending = PendingIntent.getActivity(
            context,
            1005,
            openAppIntent(context, "calendar"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_week_root, openPending)
        views.setOnClickPendingIntent(R.id.widget_week_title, openPending)
        views.applyLook(
            lookFor(context, widgetId),
            rootId = R.id.widget_week_root,
            accentIds = countIds,
            textIds = intArrayOf(R.id.widget_week_title),
            mutedIds = dayIds,
        )
        manager.updateAppWidget(widgetId, views)
    }

    fun updateTodayWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val ui = LanguagePrefs.wrap(context)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val cachedDate = prefs.getString(KEY_DATE, "")
        val body = if (cachedDate == LocalDate.now().toString()) {
            prefs.getString(KEY_BODY, null) ?: ui.getString(R.string.widget_empty)
        } else {
            ui.getString(R.string.widget_empty)
        }
        val views = RemoteViews(context.packageName, R.layout.widget_today)
        val dateText = LocalDate.now()
            .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(LanguagePrefs.locale(context)))
        views.setTextViewText(R.id.widget_title, "${ui.getString(R.string.widget_today_title)} - $dateText")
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
        views.applyLook(
            lookFor(context, widgetId),
            rootId = R.id.widget_root,
            accentIds = intArrayOf(R.id.widget_title),
            bodyIds = intArrayOf(R.id.widget_body),
        )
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
        views.applyLook(
            lookFor(context, widgetId),
            rootId = R.id.widget_quick_root,
            accentIds = intArrayOf(R.id.widget_quick_title),
            bodyIds = intArrayOf(R.id.widget_quick_subtitle),
        )
        manager.updateAppWidget(widgetId, views)
    }
}

/**
 * Shared provider base: removes the saved look when a widget is deleted,
 * so a later widget with a reused id starts from the default look.
 */
abstract class AppearanceAwareWidgetProvider : AppWidgetProvider() {
    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetAppearance.delete(context, it) }
    }
}

class TodayWidgetProvider : AppearanceAwareWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == AppWidgetManager.ACTION_APPWIDGET_UPDATE && !WidgetUpdater.isCacheCurrent(context)) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val repo = RepositoryProvider.get(context)
                    val tasks = repo.openTasksOnce()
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

class QuickCaptureWidgetProvider : AppearanceAwareWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetUpdater.updateQuickWidget(context, appWidgetManager, it) }
    }
}

class CountWidgetProvider : AppearanceAwareWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetUpdater.updateCountWidget(context, appWidgetManager, it) }
    }
}

class WeekWidgetProvider : AppearanceAwareWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetUpdater.updateWeekWidget(context, appWidgetManager, it) }
    }
}

class MonthWidgetProvider : AppearanceAwareWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetUpdater.updateMonthWidget(context, appWidgetManager, it) }
    }
}

class InspirationWidgetProvider : AppearanceAwareWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetUpdater.updateInspirationWidget(context, appWidgetManager, it) }
    }
}

class NextWidgetProvider : AppearanceAwareWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetUpdater.updateNextWidget(context, appWidgetManager, it) }
    }
}
