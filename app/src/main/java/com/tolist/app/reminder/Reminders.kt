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
import com.tolist.app.data.TaskEntity
import com.tolist.app.data.ToListRepository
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
    ): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ReminderIntents.ACTION_ALARM
            putExtra(ReminderIntents.EXTRA_TASK_ID, taskId)
            putExtra(ReminderIntents.EXTRA_KIND, kind)
            putExtra(ReminderIntents.EXTRA_LABEL, label)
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

    fun scheduleTask(context: Context, task: TaskEntity) {
        if (task.completed || task.reminderMinutesBefore < 0) {
            cancelTask(context, task.id)
            return
        }
        val date = LocalDate.ofEpochDay(task.dateEpochDay)
        val time = if (task.timeMinutes >= 0) {
            LocalDateTime.of(date, java.time.LocalTime.of(task.timeMinutes / 60, task.timeMinutes % 60))
        } else {
            LocalDateTime.of(date, java.time.LocalTime.of(9, 0))
        }
        val triggerMs = time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() -
            task.reminderMinutesBefore.toLong() * 60_000L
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
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = alarmPendingIntent(context, requestCode, taskId, kind, label)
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

    fun scheduleFocusEnd(context: Context, triggerMs: Long, label: String) {
        scheduleAt(
            context = context,
            requestCode = focusRequestCode(),
            triggerMs = triggerMs,
            taskId = 0,
            kind = ReminderIntents.KIND_FOCUS,
            label = label,
        )
    }

    fun cancelTask(context: Context, taskId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(alarmPendingIntent(context, taskRequestCode(taskId), taskId, ReminderIntents.KIND_TASK))
    }

    fun cancelFocus(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(alarmPendingIntent(context, focusRequestCode(), 0, ReminderIntents.KIND_FOCUS))
    }
}

object NotifHelper {
    const val CHANNEL_REMINDERS = "reminders"
    const val CHANNEL_FOCUS = "focus"

    fun ensureChannels(context: Context, alarmSoundUri: String, notificationSoundUri: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val reminderSound = soundUri(context, alarmSoundUri, RingtoneManager.TYPE_ALARM)
        val reminderChannel = NotificationChannel(
            CHANNEL_REMINDERS,
            context.getString(R.string.notif_channel_reminders),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notif_channel_reminders)
            setSound(reminderSound, alarmAudioAttributes())
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 250, 120, 250)
        }
        val focusSound = soundUri(context, notificationSoundUri, RingtoneManager.TYPE_NOTIFICATION)
        val focusChannel = NotificationChannel(
            CHANNEL_FOCUS,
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

    fun showTaskNotification(context: Context, task: TaskEntity, snoozeMinutes: Int, soundUris: Pair<String, String>) {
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
            putExtra("snooze_minutes", snoozeMinutes)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            taskNotificationId(task.id) + 2,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val dateText = LocalDate.ofEpochDay(task.dateEpochDay).toString()
        val body = listOfNotNull(
            task.notes.ifBlank { null },
            dateText,
        ).joinToString(" - ")
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_tolist)
            .setContentTitle(task.title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openPending)
            .addAction(0, context.getString(R.string.notif_complete), completePending)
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

    fun showFocusFinished(context: Context, label: String, soundUris: Pair<String, String>) {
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
        val notification = NotificationCompat.Builder(context, CHANNEL_FOCUS)
            .setSmallIcon(R.drawable.ic_stat_tolist)
            .setContentTitle(title)
            .setContentText(label.ifBlank { title })
            .setStyle(NotificationCompat.BigTextStyle().bigText(label.ifBlank { title }))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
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
        val kind = intent.getStringExtra(ReminderIntents.EXTRA_KIND) ?: ReminderIntents.KIND_TASK
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = ToListRepository(context)
                val settings = repo.prefs.current()
                val sounds = settings.alarmSoundUri to settings.notificationSoundUri
                if (kind == ReminderIntents.KIND_FOCUS) {
                    val label = intent.getStringExtra(ReminderIntents.EXTRA_LABEL) ?: ""
                    NotifHelper.showFocusFinished(context, label, sounds)
                } else {
                    val taskId = intent.getLongExtra(ReminderIntents.EXTRA_TASK_ID, 0)
                    val task = repo.getTask(taskId)
                    if (task != null && !task.completed) {
                        NotifHelper.showTaskNotification(context, task, settings.snoozeMinutes, sounds)
                    }
                }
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
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = ToListRepository(context)
                val task = repo.getTask(taskId)
                when (intent.action) {
                    ReminderIntents.ACTION_COMPLETE -> {
                        if (task != null) repo.setTaskCompleted(task, true)
                        NotifHelper.cancelTaskNotification(context, taskId)
                    }
                    ReminderIntents.ACTION_SNOOZE -> {
                        val minutes = intent.getIntExtra("snooze_minutes", 10).coerceAtLeast(1)
                        NotifHelper.cancelTaskNotification(context, taskId)
                        ReminderScheduler.scheduleAt(
                            context = context,
                            requestCode = ReminderScheduler.taskRequestCode(taskId),
                            triggerMs = System.currentTimeMillis() + minutes.toLong() * 60_000L,
                            taskId = taskId,
                            kind = ReminderIntents.KIND_TASK,
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = ToListRepository(context)
                val tasks = repo.tasks.first()
                tasks.filter { !it.completed && it.reminderMinutesBefore >= 0 }.forEach { task ->
                    ReminderScheduler.scheduleTask(context, task)
                }
                com.tolist.app.widget.WidgetUpdater.refreshFromTasks(context, tasks)
                com.tolist.app.widget.WidgetUpdater.updateAll(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
