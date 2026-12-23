package com.tolist.app.data

import android.Manifest
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.tolist.app.domain.WidgetRefreshGate
import com.tolist.app.reminder.NotifHelper
import com.tolist.app.reminder.ReminderScheduler
import com.tolist.app.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** How long a widget update waits to merge a burst of data changes. */
private const val WIDGET_REFRESH_DEBOUNCE_MS = 500L

/**
 * Shared state and cross-cutting work for the domain repositories: the one
 * database, preferences store and application scope, plus the device side
 * effects (widgets, reminders, calendar, attachment files, seed data) that
 * more than one domain triggers.
 */
class RepositoryCore(context: Context) {
    val appContext: Context = context.applicationContext
    val db: ToListDatabase = ToListDatabase.get(appContext)
    val prefs = PreferencesRepository(appContext)

    /**
     * Application-level scope for work that must outlive the screen or sheet
     * that started it: a repository write launched from a dismissible sheet,
     * a widget refresh, an undo that waits for its snackbar. It lives as long
     * as the process, never tied to a composition.
     */
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val flags: SharedPreferences = appContext.getSharedPreferences("flags", Context.MODE_PRIVATE)
    private val widgetRefreshGate = WidgetRefreshGate()

    suspend fun tasksOnce(): List<TaskEntity> = db.taskDao().observeAllIncludingTrashed().first()

    /**
     * Open tasks only, which is all the home screen widgets ever show, so a
     * widget refresh does not read the completed rows too.
     */
    suspend fun openTasksOnce(): List<TaskEntity> = db.taskDao().getOpen()

    fun refreshWidgets() {
        appScope.launch { runWidgetRefresh() }
    }

    /**
     * Reloads the home screen widgets, at most once per burst of changes. It
     * runs on the app scope and is never awaited: a save returns as soon as
     * its row is written, and the short wait that merges a burst happens in
     * the background. A change that lands while the refresh runs gets one
     * more pass. A cancelled pass releases the gate through [WidgetRefreshGate.abort],
     * so a queued change still gets its pass.
     */
    private suspend fun runWidgetRefresh() {
        if (!widgetRefreshGate.begin()) return
        try {
            while (true) {
                delay(WIDGET_REFRESH_DEBOUNCE_MS)
                try {
                    val all = openTasksOnce()
                    WidgetUpdater.refreshFromTasks(appContext, all, prefs.current().pinHash.isNotBlank())
                    WidgetUpdater.updateAll(appContext)
                } catch (e: Exception) {
                    // A widget update failure must never break the save that
                    // triggered it; the next change tries again.
                }
                if (!widgetRefreshGate.end()) break
            }
        } finally {
            // Runs on cancellation too: free the slot and, when a caller
            // arrived meanwhile, run its pass on a fresh job.
            if (widgetRefreshGate.abort()) refreshWidgets()
        }
    }

    suspend fun deleteAttachmentFile(path: String) {
        if (path.isBlank()) return
        withContext(Dispatchers.IO) {
            try {
                // A file shared by another attachment row or task is still in
                // use, for example after a duplicate, so it is kept.
                if (db.attachmentDao().countByPath(path) > 0) return@withContext
                if (db.taskDao().countByAttachmentPath(path) > 0) return@withContext
                File(path).delete()
            } catch (e: Exception) {
                // Attachment file already gone.
            }
        }
    }

    suspend fun syncCalendarFor(taskId: Long) {
        val currentSettings = prefs.current()
        if (!currentSettings.calendarSync) return
        val granted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.WRITE_CALENDAR,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return
        val task = db.taskDao().getById(taskId) ?: return
        // A trashed row keeps no calendar entry, and a restore syncs it again.
        if (task.deletedAtEpochMs > 0) return
        withContext(Dispatchers.IO) {
            try {
                if (task.completed) {
                    if (task.calendarEventId > 0L) {
                        CalendarSync.delete(appContext, task.calendarEventId)
                        db.taskDao().setCalendarEventId(task.id, 0L)
                    }
                } else {
                    val eventId = CalendarSync.upsert(
                        appContext,
                        task,
                        currentSettings.calendarReminders,
                        currentSettings.calendarId,
                    )
                    if (eventId > 0L) db.taskDao().setCalendarEventId(task.id, eventId)
                }
            } catch (e: Exception) {
                // A calendar provider failure or a revoked permission between
                // check and use must never crash the app.
            }
        }
    }

    suspend fun rescheduleTask(taskId: Long) {
        val task = db.taskDao().getById(taskId) ?: return
        if (task.completed || task.deletedAtEpochMs > 0) {
            ReminderScheduler.cancelTask(appContext, task.id)
            NotifHelper.cancelTaskNotification(appContext, task.id)
        } else {
            ReminderScheduler.scheduleTask(appContext, task, remindersOf(task.id))
        }
    }

    /** The reminder offsets of one task, in slot order. */
    suspend fun remindersOf(taskId: Long): List<Int> =
        db.taskReminderDao().getByTask(taskId).map { it.minutesBefore }

    /** Every task's reminder offsets, keyed by task, for the boot reschedule. */
    suspend fun remindersByTask(): Map<Long, List<Int>> =
        db.taskReminderDao().getAll().groupBy({ it.taskId }, { it.minutesBefore })

    suspend fun initSeed() {
        if (flags.getBoolean("seeded_v1", false)) return
        // Seeded text follows the in-app language, not only the device one.
        val indonesian = LanguagePrefs.isIndonesian(appContext)
        if (db.categoryDao().count() == 0) {
            val defaults = if (indonesian) {
                listOf(
                    "Pribadi" to 0xFF2563EB,
                    "Kerja" to 0xFF7C3AED,
                    "Belajar" to 0xFF059669,
                    "Kesehatan" to 0xFFDC2626,
                    "Belanja" to 0xFFD97706,
                    "Lainnya" to 0xFF64748B,
                )
            } else {
                listOf(
                    "Personal" to 0xFF2563EB,
                    "Work" to 0xFF7C3AED,
                    "Study" to 0xFF059669,
                    "Health" to 0xFFDC2626,
                    "Shopping" to 0xFFD97706,
                    "Other" to 0xFF64748B,
                )
            }
            defaults.forEachIndexed { index, (name, color) ->
                db.categoryDao().insert(CategoryEntity(name = name, colorHex = color, sortOrder = index))
            }
        }
        if (db.templateDao().count() == 0) {
            if (indonesian) {
                db.templateDao().insert(
                    TemplateEntity(
                        title = "Latihan olahraga",
                        notes = "Pemanasan dulu, lalu sesi utama.",
                        priority = 2,
                        reminderMinutesBefore = 15,
                        subtaskTitles = "Ganti pakaian olahraga\nPemanasan 5 menit\nLatihan utama\nPendinginan",
                    ),
                )
                db.templateDao().insert(
                    TemplateEntity(
                        title = "Belanja mingguan",
                        notes = "Cek stok di rumah dulu.",
                        subtaskTitles = "Sayuran dan buah\nProtein\nSusu dan telur\nKebutuhan rumah",
                    ),
                )
                db.templateDao().insert(
                    TemplateEntity(
                        title = "Review mingguan",
                        notes = "Tulis hal yang selesai dan yang tertunda.",
                        repeatType = "WEEKLY",
                        subtaskTitles = "Lihat daftar selesai\nTulis tiga kemenangan\nBuat daftar minggu depan",
                    ),
                )
            } else {
                db.templateDao().insert(
                    TemplateEntity(
                        title = "Workout session",
                        notes = "Warm up first, then the main session.",
                        priority = 2,
                        reminderMinutesBefore = 15,
                        subtaskTitles = "Change clothes\nWarm up 5 minutes\nMain workout\nCool down",
                    ),
                )
                db.templateDao().insert(
                    TemplateEntity(
                        title = "Weekly groceries",
                        notes = "Check home stock first.",
                        subtaskTitles = "Vegetables and fruit\nProtein\nMilk and eggs\nHousehold supplies",
                    ),
                )
                db.templateDao().insert(
                    TemplateEntity(
                        title = "Weekly review",
                        notes = "Write down what finished and what slipped.",
                        repeatType = "WEEKLY",
                        subtaskTitles = "Review finished tasks\nWrite three wins\nPlan next week",
                    ),
                )
            }
        }
        flags.edit().putBoolean("seeded_v1", true).apply()
    }

    fun isRoutineSeeded(epochDay: Long): Boolean =
        flags.getBoolean("routine_seeded_$epochDay", false)

    fun markRoutineSeeded(epochDay: Long) {
        flags.edit().putBoolean("routine_seeded_$epochDay", true).apply()
    }

    /** Removes the routine seeding flags so a routine is rebuilt from scratch. */
    fun clearRoutineSeedFlags() {
        val editor = flags.edit()
        flags.all.keys.filter { it.startsWith("routine_seeded_") }.forEach { editor.remove(it) }
        editor.apply()
    }

    fun clearSeedFlag() {
        flags.edit().remove("seeded_v1").apply()
    }

    /**
     * Drops transient state that would otherwise survive a wipe and point at
     * data that no longer exists: routine flags, snoozed reminders, posted
     * reminder markers and the widget cache.
     */
    fun clearTransientState() {
        clearRoutineSeedFlags()
        listOf("snoozes", "reminder_notified", "widget_cache").forEach { name ->
            appContext.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().apply()
        }
    }
}
