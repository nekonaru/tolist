package com.tolist.app.data

import androidx.room.withTransaction
import com.tolist.app.reminder.NotifHelper
import com.tolist.app.reminder.ReminderScheduler
import kotlinx.coroutines.flow.first

/** App-wide data upkeep: the first-run seed and the full data wipe. */
class MaintenanceRepository(private val core: RepositoryCore) {
    private val db = core.db

    suspend fun initSeed() {
        core.initSeed()
    }

    suspend fun clearAllData() {
        val appContext = core.appContext
        val allTasks = core.tasksOnce()
        val attachmentPaths = db.attachmentDao().observeAll().first().map { it.path } +
            allTasks.map { it.attachmentPath }
        allTasks.forEach { task ->
            ReminderScheduler.cancelTask(appContext, task.id)
            NotifHelper.cancelTaskNotification(appContext, task.id)
            if (task.calendarEventId > 0L) CalendarSync.delete(appContext, task.calendarEventId)
        }
        ReminderScheduler.cancelFocus(appContext)
        NotifHelper.cancelAll(appContext)
        core.clearTransientState()
        db.withTransaction {
            db.attachmentDao().deleteAll()
            db.subTaskDao().deleteAll()
            db.taskCompletionDao().deleteAll()
            db.taskReminderDao().deleteAll()
            db.habitLogDao().deleteAll()
            db.taskDao().deleteAll()
            db.habitDao().deleteAll()
            db.noteDao().deleteAll()
            db.focusSessionDao().deleteAll()
            db.templateDao().deleteAll()
            db.routineItemDao().deleteAll()
            db.categoryDao().deleteAll()
            core.clearSeedFlag()
            core.initSeed()
        }
        // The rows are gone, so every file is now unreferenced and removed.
        attachmentPaths.forEach { core.deleteAttachmentFile(it) }
        core.refreshWidgets()
    }
}
