package com.tolist.app.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.tolist.app.MainActivity
import com.tolist.app.R
import com.tolist.app.data.LanguagePrefs
import com.tolist.app.data.RepositoryProvider
import com.tolist.app.data.TaskEntity
import com.tolist.app.domain.ReminderAction
import com.tolist.app.domain.ReminderDedupe
import com.tolist.app.domain.ReminderText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

object ReminderIntents {
    const val ACTION_ALARM = "com.tolist.app.ALARM"
    const val ACTION_COMPLETE = "com.tolist.app.COMPLETE"
    const val ACTION_SNOOZE = "com.tolist.app.SNOOZE"
    const val EXTRA_TASK_ID = "task_id"
    const val EXTRA_KIND = "kind"
    const val EXTRA_LABEL = "label"

    /** The occurrence date a notification action belongs to. */
    const val EXTRA_OCCURRENCE_DATE = "occurrence_date"
    const val KIND_TASK = "task"
    const val KIND_FOCUS = "focus"
}

object ReminderScheduler {
    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return alarmManager.canScheduleExactAlarms()
    }

    private fun alarmPendingIntent(
        context: Context,
        requestCode: Int,
        taskId: Long,
        kind: String,
        label: String = "",
        plannedMinutes: Int = 0,
        startedAtMs: Long = 0,
    ): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ReminderIntents.ACTION_ALARM
            putExtra(ReminderIntents.EXTRA_TASK_ID, taskId)
            putExtra(ReminderIntents.EXTRA_KIND, kind)
            putExtra(ReminderIntents.EXTRA_LABEL, label)
            putExtra("planned_minutes", plannedMinutes)
            putExtra("started_at", startedAtMs)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun taskRequestCode(taskId: Long): Int = (taskId * 31 + 7).toInt()

    fun focusRequestCode(): Int = 900001

    fun triggerMs(task: TaskEntity): Long {
        val minDay = LocalDate.of(1900, 1, 1).toEpochDay()
        val maxDay = LocalDate.of(2200, 12, 31).toEpochDay()
        if (task.dateEpochDay !in minDay..maxDay) return Long.MAX_VALUE
        val date = LocalDate.ofEpochDay(task.dateEpochDay)
        val time = if (task.timeMinutes in 0..1439) {
            LocalDateTime.of(date, java.time.LocalTime.of(task.timeMinutes / 60, task.timeMinutes % 60))
        } else {
            LocalDateTime.of(date, java.time.LocalTime.of(9, 0))
        }
        return time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() -
            task.reminderMinutesBefore.toLong() * 60_000L
    }

    private fun snoozePrefs(context: Context) =
        context.getSharedPreferences("snoozes", Context.MODE_PRIVATE)

    fun saveSnooze(context: Context, taskId: Long, triggerMs: Long) {
        snoozePrefs(context).edit().putLong(taskId.toString(), triggerMs).apply()
    }

    fun snoozeTrigger(context: Context, taskId: Long): Long =
        snoozePrefs(context).getLong(taskId.toString(), 0L)

    fun clearSnooze(context: Context, taskId: Long) {
        snoozePrefs(context).edit().remove(taskId.toString()).apply()
    }

    fun scheduleTask(context: Context, task: TaskEntity) {
        if (task.completed || task.reminderMinutesBefore < 0) {
            cancelTask(context, task.id)
            return
        }
        val triggerMs = triggerMs(task)
        if (triggerMs <= System.currentTimeMillis()) {
            cancelTask(context, task.id)
            return
        }
        scheduleAt(
            context = context,
            requestCode = taskRequestCode(task.id),
            triggerMs = triggerMs,
            taskId = task.id,
            kind = ReminderIntents.KIND_TASK,
        )
    }

    fun scheduleAt(
        context: Context,
        requestCode: Int,
        triggerMs: Long,
        taskId: Long,
        kind: String,
        label: String = "",
        plannedMinutes: Int = 0,
        startedAtMs: Long = 0,
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = alarmPendingIntent(context, requestCode, taskId, kind, label, plannedMinutes, startedAtMs)
        try {
            if (canScheduleExact(context)) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pendingIntent)
            }
        } catch (e: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pendingIntent)
        }
    }

    fun scheduleFocusEnd(
        context: Context,
        triggerMs: Long,
        label: String,
        plannedMinutes: Int,
        startedAtMs: Long,
    ) {
        scheduleAt(
            context = context,
            requestCode = focusRequestCode(),
            triggerMs = triggerMs,
            taskId = 0,
            kind = ReminderIntents.KIND_FOCUS,
            label = label,
            plannedMinutes = plannedMinutes,
            startedAtMs = startedAtMs,
        )
    }

    fun cancelTask(context: Context, taskId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(alarmPendingIntent(context, taskRequestCode(taskId), taskId, ReminderIntents.KIND_TASK))
        clearSnooze(context, taskId)
    }

    fun cancelFocus(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(alarmPendingIntent(context, focusRequestCode(), 0, ReminderIntents.KIND_FOCUS))
    }
}

/**
 * Remembers the last time a notification was posted for a task, so the boot
 * receiver cannot post the same missed reminder again after a reboot or a
 * second date change.
 */
object NotifiedStore {
    private fun prefs(context: Context) =
        context.getSharedPreferences("reminder_notified", Context.MODE_PRIVATE)

    fun last(context: Context, taskId: Long): Long = prefs(context).getLong(taskId.toString(), 0L)

    fun record(context: Context, taskId: Long, atMs: Long) {
        val store = prefs(context)
        if (atMs > store.getLong(taskId.toString(), 0L)) {
            store.edit().putLong(taskId.toString(), atMs).apply()
        }
    }

    /** Drops markers of tasks that no longer exist. */
    fun prune(context: Context, liveTaskIds: Set<Long>) {
        val store = prefs(context)
        val stale = store.all.keys.filter { key ->
            key.toLongOrNull()?.let { it !in liveTaskIds } ?: true
        }
        if (stale.isEmpty()) return
        val editor = store.edit()
        stale.forEach { editor.remove(it) }
        editor.apply()
    }
}

object NotifHelper {
    const val CHANNEL_REMINDERS = "reminders"
    const val CHANNEL_FOCUS = "focus"

    fun reminderChannelId(soundUri: String): String =
        "reminders_" + soundUri.hashCode().toString().replace("-", "m")

    fun focusChannelId(soundUri: String): String =
        "focus_" + soundUri.hashCode().toString().replace("-", "m")

    private fun pruneChannels(manager: NotificationManager, prefix: String, keepId: String) {
        manager.notificationChannels
            .filter { it.id.startsWith(prefix) && it.id != keepId }
            .forEach { manager.deleteNotificationChannel(it.id) }
    }

    fun ensureChannels(context: Context, alarmSoundUri: String, notificationSoundUri: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val reminderId = reminderChannelId(alarmSoundUri)
        pruneChannels(manager, "reminders_", reminderId)
        val reminderSound = soundUri(context, alarmSoundUri, RingtoneManager.TYPE_ALARM)
        val reminderChannel = NotificationChannel(
            reminderId,
            context.getString(R.string.notif_channel_reminders),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notif_channel_reminders)
            setSound(reminderSound, alarmAudioAttributes())
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 250, 120, 250)
        }
        val focusId = focusChannelId(notificationSoundUri)
        pruneChannels(manager, "focus_", focusId)
        val focusSound = soundUri(context, notificationSoundUri, RingtoneManager.TYPE_NOTIFICATION)
        val focusChannel = NotificationChannel(
            focusId,
            context.getString(R.string.notif_channel_focus),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notif_channel_focus)
            setSound(focusSound, notificationAudioAttributes())
            enableVibration(true)
        }
        manager.createNotificationChannel(reminderChannel)
        manager.createNotificationChannel(focusChannel)
    }

    private fun alarmAudioAttributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private fun notificationAudioAttributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    fun soundUri(context: Context, stored: String, type: Int): Uri? {
        if (stored == "silent") return null
        if (stored.isNotBlank()) {
            return try {
                Uri.parse(stored)
            } catch (e: Exception) {
                RingtoneManager.getDefaultUri(type)
            }
        }
        return RingtoneManager.getDefaultUri(type)
    }

    fun taskNotificationId(taskId: Long): Int = (taskId * 10 + 3).toInt()

    fun showTaskNotification(
        context: Context,
        task: TaskEntity,
        snoozeMinutes: Int,
        soundUris: Pair<String, String>,
        pinSet: Boolean = false,
    ) {
        ensureChannels(context, soundUris.first, soundUris.second)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ReminderIntents.EXTRA_TASK_ID, task.id)
        }
        val openPending = PendingIntent.getActivity(
            context,
            taskNotificationId(task.id),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val completeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ReminderIntents.ACTION_COMPLETE
            putExtra(ReminderIntents.EXTRA_TASK_ID, task.id)
            // A repeating task moves on after this completion, so the action
            // records which occurrence it was posted for.
            putExtra(ReminderIntents.EXTRA_OCCURRENCE_DATE, task.dateEpochDay)
        }
        val completePending = PendingIntent.getBroadcast(
            context,
            taskNotificationId(task.id) + 1,
            completeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val snoozeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ReminderIntents.ACTION_SNOOZE
            putExtra(ReminderIntents.EXTRA_TASK_ID, task.id)
            putExtra(ReminderIntents.EXTRA_OCCURRENCE_DATE, task.dateEpochDay)
            putExtra("snooze_minutes", snoozeMinutes)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            taskNotificationId(task.id) + 2,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // A real date in the app language, not the ISO form.
        val dateText = ReminderText.dateText(task.dateEpochDay, LanguagePrefs.locale(context))
        val body = listOfNotNull(
            task.notes.ifBlank { null },
            dateText,
        ).joinToString(" - ")
        // With a PIN set, Done is a real change to the data, so on Android 12+
        // the system requires the device to be unlocked before it runs.
        val completeAction = NotificationCompat.Action.Builder(
            0,
            context.getString(R.string.notif_complete),
            completePending,
        )
            .setAuthenticationRequired(pinSet && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            .build()
        val notification = NotificationCompat.Builder(context, reminderChannelId(soundUris.first))
            .setSmallIcon(R.drawable.ic_stat_tolist)
            .setContentTitle(task.title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(
                if (pinSet) NotificationCompat.VISIBILITY_SECRET else NotificationCompat.VISIBILITY_PRIVATE,
            )
            .setContentIntent(openPending)
            .addAction(completeAction)
            .addAction(0, context.getString(R.string.notif_snooze), snoozePending)
            .setAutoCancel(true)
            .build()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try {
            manager.notify(taskNotificationId(task.id), notification)
        } catch (e: SecurityException) {
            // Posting without permission fails silently in the notification manager on newer Android.
        }
    }

    fun showFocusFinished(context: Context, label: String, soundUris: Pair<String, String>, pinSet: Boolean = false) {
        ensureChannels(context, soundUris.first, soundUris.second)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_focus", true)
        }
        val openPending = PendingIntent.getActivity(
            context,
            910001,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = context.getString(R.string.notif_focus_title)
        // While a PIN is set the session label may be a task title, so the
        // notification shows generic text and hides its content.
        val body = if (pinSet) context.getString(R.string.notif_focus_hidden) else label.ifBlank { title }
        val notification = NotificationCompat.Builder(context, focusChannelId(soundUris.second))
            .setSmallIcon(R.drawable.ic_stat_tolist)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(if (pinSet) NotificationCompat.VISIBILITY_SECRET else NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .build()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try {
            manager.notify(910002, notification)
        } catch (e: SecurityException) {
            // See showTaskNotification.
        }
    }

    fun cancelTaskNotification(context: Context, taskId: Long) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(taskNotificationId(taskId))
    }

    fun cancelAll(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancelAll()
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // This is not an activity, so the in-app language is applied here
        // for every string the notification builds.
        val ui = LanguagePrefs.wrap(context)
        val kind = intent.getStringExtra(ReminderIntents.EXTRA_KIND) ?: ReminderIntents.KIND_TASK
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = RepositoryProvider.get(context)
                val settings = repo.prefs.current()
                val sounds = settings.alarmSoundUri to settings.notificationSoundUri
                if (kind == ReminderIntents.KIND_FOCUS) {
                    val label = intent.getStringExtra(ReminderIntents.EXTRA_LABEL) ?: ""
                    val plannedMinutes = intent.getIntExtra("planned_minutes", 0)
                    val startedAtMs = intent.getLongExtra("started_at", 0L)
                    if (plannedMinutes > 0 && startedAtMs > 0L) {
                        repo.insertFocusSessionOnce(
                            startedAtEpochMs = startedAtMs,
                            label = label,
                            plannedMinutes = plannedMinutes,
                            elapsedSeconds = plannedMinutes * 60,
                            finishedAtEpochMs = System.currentTimeMillis(),
                            completed = true,
                        )
                    }
                    // The saved timer is delivered now, so the screen must not
                    // keep showing it as running.
                    repo.focus.clearFromAlarm()
                    NotifHelper.showFocusFinished(ui, label, sounds, settings.pinHash.isNotBlank())
                } else {
                    val taskId = intent.getLongExtra(ReminderIntents.EXTRA_TASK_ID, 0)
                    val task = repo.getTask(taskId)
                    if (task != null && !task.completed) {
                        NotifHelper.showTaskNotification(
                            ui,
                            task,
                            settings.snoozeMinutes,
                            sounds,
                            settings.pinHash.isNotBlank(),
                        )
                        NotifiedStore.record(context, task.id, System.currentTimeMillis())
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("tolist", "background receiver failed", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(ReminderIntents.EXTRA_TASK_ID, 0)
        if (taskId == 0L) return
        val ui = LanguagePrefs.wrap(context)
        // The occurrence the notification was posted for. Null for a
        // notification posted by an older version, which keeps working.
        val occurrence: Long? = if (intent.hasExtra(ReminderIntents.EXTRA_OCCURRENCE_DATE)) {
            intent.getLongExtra(ReminderIntents.EXTRA_OCCURRENCE_DATE, 0L)
        } else {
            null
        }
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = RepositoryProvider.get(context)
                val task = repo.getTask(taskId)
                // A stale notification belongs to an occurrence that is
                // already gone: drop the action and remove the notification
                // instead of completing the next occurrence.
                if (task == null || !ReminderAction.matchesOccurrence(task.dateEpochDay, occurrence)) {
                    NotifHelper.cancelTaskNotification(ui, taskId)
                    return@launch
                }
                when (intent.action) {
                    ReminderIntents.ACTION_COMPLETE -> {
                        repo.setTaskCompleted(task, true)
                        NotifHelper.cancelTaskNotification(ui, taskId)
                    }
                    ReminderIntents.ACTION_SNOOZE -> {
                        if (!task.completed) {
                            val currentSettings = repo.prefs.current()
                            val minutes = currentSettings.snoozeMinutes.coerceAtLeast(1)
                            NotifHelper.cancelTaskNotification(ui, taskId)
                            val triggerMs = System.currentTimeMillis() + minutes.toLong() * 60_000L
                            ReminderScheduler.saveSnooze(context, taskId, triggerMs)
                            ReminderScheduler.scheduleAt(
                                context = context,
                                requestCode = ReminderScheduler.taskRequestCode(taskId),
                                triggerMs = triggerMs,
                                taskId = taskId,
                                kind = ReminderIntents.KIND_TASK,
                            )
                        } else {
                            NotifHelper.cancelTaskNotification(ui, taskId)
                        }
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("tolist", "background receiver failed", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val allowedActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            // Sent when exact alarm permission is granted. The literal keeps
            // this working on API levels that predate the constant.
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
        if (intent.action !in allowedActions) return
        // A missed reminder is only delivered late after a real restart. A
        // date or time change just reschedules, so midnight cannot post the
        // same reminder again.
        val repostMissed = intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        val ui = LanguagePrefs.wrap(context)
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = RepositoryProvider.get(context)
                val settings = repo.prefs.current()
                val sounds = settings.alarmSoundUri to settings.notificationSoundUri
                val tasks = repo.tasks.first()
                val now = System.currentTimeMillis()
                tasks.filter { !it.completed && it.reminderMinutesBefore >= 0 }.forEach { task ->
                    val snoozedAt = ReminderScheduler.snoozeTrigger(context, task.id)
                    val trigger = ReminderScheduler.triggerMs(task)
                    val lastNotified = NotifiedStore.last(context, task.id)
                    when {
                        snoozedAt > now -> ReminderScheduler.scheduleAt(
                            context = context,
                            requestCode = ReminderScheduler.taskRequestCode(task.id),
                            triggerMs = snoozedAt,
                            taskId = task.id,
                            kind = ReminderIntents.KIND_TASK,
                        )
                        repostMissed && ReminderDedupe.isMissed(trigger, now) -> {
                            if (ReminderDedupe.shouldPost(trigger, lastNotified)) {
                                NotifHelper.showTaskNotification(
                                    ui,
                                    task,
                                    settings.snoozeMinutes,
                                    sounds,
                                    settings.pinHash.isNotBlank(),
                                )
                                NotifiedStore.record(context, task.id, now)
                            }
                        }
                        else -> ReminderScheduler.scheduleTask(context, task)
                    }
                }
                NotifiedStore.prune(context, tasks.map { it.id }.toSet())
                com.tolist.app.widget.WidgetUpdater.refreshFromTasks(context, tasks, settings.pinHash.isNotBlank())
                com.tolist.app.widget.WidgetUpdater.updateAll(context)
            } catch (e: Exception) {
                android.util.Log.e("tolist", "background receiver failed", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
