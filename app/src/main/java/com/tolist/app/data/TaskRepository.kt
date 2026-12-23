package com.tolist.app.data

import androidx.room.withTransaction
import com.tolist.app.domain.AttachmentCleanup
import com.tolist.app.domain.AttachmentFiles
import com.tolist.app.domain.ReminderSlots
import com.tolist.app.domain.RepeatLogic
import com.tolist.app.domain.TrashLogic
import com.tolist.app.reminder.NotifHelper
import com.tolist.app.reminder.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.time.LocalDate

/**
 * A task moved to the Trash, kept in memory so a snackbar can bring it back
 * with the same id, subtasks, attachment rows and completion history. The row
 * and its attachment files stay in place until the Trash is purged.
 */
data class DeletedTask(
    val task: TaskEntity,
    val subtasks: List<SubTaskEntity>,
    val attachments: List<TaskAttachmentEntity>,
    val completions: List<TaskCompletionEntity>,
)

/**
 * The task domain: tasks, subtasks, attachments, completion history,
 * categories and templates, with the widget, reminder and calendar updates
 * that follow a task write.
 */
class TaskRepository(private val core: RepositoryCore) {
    private val db = core.db

    val tasks: Flow<List<TaskEntity>> = db.taskDao().observeAll()
    /** Deleted tasks waiting in the Trash, newest first. */
    val trashedTasks: Flow<List<TaskEntity>> = db.taskDao().observeTrashed()
    val categories: Flow<List<CategoryEntity>> = db.categoryDao().observeAll()
    val templates: Flow<List<TemplateEntity>> = db.templateDao().observeAll()
    val galleryAttachments: Flow<List<TaskAttachmentEntity>> = db.attachmentDao().observeAllWithTask()
    val taskCompletions: Flow<List<TaskCompletionEntity>> = db.taskCompletionDao().observeAll()

    /** Completion history inside one window, for the statistics screen. */
    fun completionsBetween(fromMs: Long, toMs: Long): Flow<List<TaskCompletionEntity>> =
        db.taskCompletionDao().observeBetween(fromMs, toMs)

    fun attachmentsOf(taskId: Long): Flow<List<TaskAttachmentEntity>> = db.attachmentDao().observeByTask(taskId)

    /** Finished occurrences of [taskId], newest first. */
    fun completionsOf(taskId: Long): Flow<List<TaskCompletionEntity>> = db.taskCompletionDao().observeByTask(taskId)

    suspend fun attachments(taskId: Long): List<TaskAttachmentEntity> = db.attachmentDao().getByTask(taskId)

    fun tasksByDate(day: Long): Flow<List<TaskEntity>> = db.taskDao().observeByDate(day)
    fun upcoming(fromDay: Long): Flow<List<TaskEntity>> = db.taskDao().observeUpcoming(fromDay)
    fun completedTasks(): Flow<List<TaskEntity>> = db.taskDao().observeCompleted()
    fun starredTasks(): Flow<List<TaskEntity>> = db.taskDao().observeStarred()
    fun tasksByCategory(categoryId: Long): Flow<List<TaskEntity>> = db.taskDao().observeByCategory(categoryId)
    fun searchTasks(query: String): Flow<List<TaskEntity>> = db.taskDao().search(query)

    // The Today screen's slices, each filtered by the database.

    fun tasksOnDay(day: Long, includeCompleted: Boolean): Flow<List<TaskEntity>> =
        db.taskDao().observeDay(day, includeCompleted)

    fun overdueTasks(day: Long): Flow<List<TaskEntity>> = db.taskDao().observeOverdue(day)

    fun upcomingTasks(day: Long): Flow<List<TaskEntity>> = db.taskDao().observeOpenAfter(day)

    fun completedTasksPage(limit: Int): Flow<List<TaskEntity>> = db.taskDao().observeCompletedPage(limit)

    fun matchingTasks(query: String): Flow<List<TaskEntity>> = db.taskDao().observeMatching(query)

    fun openCountUpTo(day: Long): Flow<Int> = db.taskDao().observeOpenCountUpTo(day)

    fun completedCountOn(day: Long): Flow<Int> = db.taskDao().observeCompletedCountOn(day)

    fun taskById(id: Long): Flow<TaskEntity?> = db.taskDao().observeById(id)
    fun subtasksOf(taskId: Long): Flow<List<SubTaskEntity>> = db.subTaskDao().observeByTask(taskId)

    suspend fun getTask(id: Long): TaskEntity? = db.taskDao().getById(id)

    suspend fun setTodaySort(value: String) {
        core.prefs.setTodaySort(value)
    }

    suspend fun backfillCalendarEvents() {
        db.taskDao().getOpen().forEach { core.syncCalendarFor(it.id) }
    }

    suspend fun removeAllCalendarEvents() {
        withContext(Dispatchers.IO) {
            db.taskDao().getWithCalendarEvent().forEach { task ->
                CalendarSync.delete(core.appContext, task.calendarEventId)
                db.taskDao().setCalendarEventId(task.id, 0L)
            }
        }
    }

    /**
     * Deletes attachment files that no task references and that are older than
     * [AttachmentCleanup.SAFETY_WINDOW_MS]. Runs at app start so files left
     * behind by a killed undo snackbar or a crashed editor do not pile up.
     */
    suspend fun cleanupOrphanedAttachments() = withContext(Dispatchers.IO) {
        val appContext = core.appContext
        val root = try {
            File(appContext.filesDir, "attachments").canonicalFile
        } catch (e: Exception) {
            return@withContext
        }
        if (!root.isDirectory) return@withContext

        val referenced = mutableSetOf<String>()
        fun addReferenced(path: String) {
            if (path.isBlank()) return
            referenced.add(path)
            try {
                referenced.add(File(path).canonicalPath)
            } catch (e: Exception) {
                // Keep the raw path only.
            }
        }
        db.attachmentDao().observeAll().first().forEach { addReferenced(it.path) }
        core.tasksOnce().forEach { addReferenced(it.attachmentPath) }

        val files = root.listFiles()?.mapNotNull { file ->
            try {
                // Symlinks are skipped, never followed, so nothing outside
                // the attachment folder can be touched.
                if (Files.isSymbolicLink(file.toPath())) return@mapNotNull null
                val canonical = file.canonicalFile
                if (canonical.parentFile != root || !canonical.isFile) return@mapNotNull null
                AttachmentCleanup.FileEntry(canonical.path, canonical.lastModified())
            } catch (e: Exception) {
                null
            }
        } ?: emptyList()

        AttachmentCleanup.orphansToDelete(referenced, files, System.currentTimeMillis())
            .forEach { path ->
                try {
                    File(path).delete()
                } catch (e: Exception) {
                    // Already gone or locked, the next start tries again.
                }
            }
    }

    suspend fun saveTask(
        task: TaskEntity,
        subtasks: List<SubTaskEntity>,
        attachments: List<Pair<String, String>>,
        reminders: List<Int>,
    ): Long {
        val now = System.currentTimeMillis()
        // The reminder table is the source of truth. The task column keeps the
        // earliest offset for older readers: the calendar alert and the meta
        // chip on a task row.
        val cleanReminders = ReminderSlots.normalized(reminders)
        val stamped = task.copy(
            reminderMinutesBefore = cleanReminders.maxOrNull() ?: -1,
            createdAtEpochMs = if (task.id == 0L) now else task.createdAtEpochMs.takeIf { it != 0L } ?: now,
            updatedAtEpochMs = now,
        )
        val previousAttachments = if (stamped.id > 0L) db.attachmentDao().getByTask(stamped.id) else emptyList()
        val id = db.withTransaction {
            val newId = if (stamped.id == 0L) {
                db.taskDao().insert(stamped)
            } else {
                db.taskDao().update(stamped)
                stamped.id
            }
            db.subTaskDao().deleteByTask(newId)
            subtasks.forEachIndexed { index, sub ->
                db.subTaskDao().insert(sub.copy(id = 0, taskId = newId, sortOrder = index))
            }
            db.attachmentDao().deleteByTask(newId)
            attachments.forEachIndexed { index, (path, kind) ->
                db.attachmentDao().insert(
                    TaskAttachmentEntity(taskId = newId, path = path, kind = kind, sortOrder = index),
                )
            }
            db.taskReminderDao().deleteByTask(newId)
            cleanReminders.forEach { minutes ->
                db.taskReminderDao().insert(TaskReminderEntity(taskId = newId, minutesBefore = minutes))
            }
            newId
        }
        val keptPaths = attachments.map { it.first }.toSet()
        previousAttachments.filter { it.path !in keptPaths }.forEach { core.deleteAttachmentFile(it.path) }
        // The row is saved already, so a cancelled caller (a closed sheet)
        // must not skip the alarm and the calendar entry that belong to it.
        withContext(NonCancellable) {
            core.rescheduleTask(id)
            core.syncCalendarFor(id)
        }
        core.refreshWidgets()
        return id
    }

    suspend fun saveTaskOnly(task: TaskEntity): Long {
        return saveTask(
            task,
            db.subTaskDao().getByTask(task.id),
            db.attachmentDao().getByTask(task.id).map { it.path to it.kind },
            reminders(task.id),
        )
    }

    /** The reminder offsets of one task, in slot order. */
    suspend fun reminders(taskId: Long): List<Int> =
        db.taskReminderDao().getByTask(taskId).map { it.minutesBefore }

    /**
     * Saves [task] as a new task and copies its attachment files to fresh
     * names first, so the duplicate and the original never share one file.
     * Deleting either task then leaves the other's attachment intact.
     */
    suspend fun duplicateTask(
        task: TaskEntity,
        subtasks: List<SubTaskEntity>,
        attachments: List<Pair<String, String>>,
        reminders: List<Int>,
    ): Long = withContext(Dispatchers.IO) {
        val attachmentDir = File(core.appContext.filesDir, "attachments").apply { mkdirs() }
        val taken = attachmentDir.listFiles()?.map { it.name }?.toSet() ?: emptySet()
        val names = AttachmentFiles.copyNames(attachments.map { File(it.first).name }, taken)
        val copied = attachments.mapIndexed { index, (path, kind) ->
            val source = File(path)
            if (!source.isFile) {
                path to kind
            } else {
                val target = File(attachmentDir, names[index])
                try {
                    if (!target.exists()) source.copyTo(target, overwrite = false)
                    target.absolutePath to kind
                } catch (e: Exception) {
                    // A name taken in the meantime: keep the original rather
                    // than lose the attachment.
                    path to kind
                }
            }
        }
        saveTask(task.copy(id = 0), subtasks, copied, reminders)
    }

    /**
     * Moves a task to [date]. [moveSeries] moves a repeating task's whole
     * schedule, so its month anchor follows the new day; without it only this
     * occurrence moves and the series keeps its own grid.
     */
    suspend fun moveTaskToDate(task: TaskEntity, date: LocalDate, moveSeries: Boolean) {
        val anchorDay = if (moveSeries && task.repeatType != "NONE" && task.repeatType != "CUSTOM") {
            RepeatLogic.startAnchor(task.repeatType, date)
        } else {
            task.repeatAnchorDay
        }
        db.taskDao().update(
            task.copy(
                dateEpochDay = date.toEpochDay(),
                repeatAnchorDay = anchorDay,
                updatedAtEpochMs = System.currentTimeMillis(),
            ),
        )
        // The device calendar entry keeps the old day unless it is updated
        // here too, so a moved task would sit on two dates.
        withContext(NonCancellable) {
            core.rescheduleTask(task.id)
            core.syncCalendarFor(task.id)
        }
        core.refreshWidgets()
    }

    /**
     * Writes the completion history row for one finished occurrence and
     * returns its id, or null when nothing new was recorded. The same
     * occurrence is recorded once, so a double tap never inflates the
     * history, and an already completed task has nothing new to record.
     */
    private suspend fun recordCompletion(task: TaskEntity, now: Long): Long? {
        if (task.completed) return null
        if (db.taskCompletionDao().countFor(task.id, task.dateEpochDay) > 0) return null
        return db.taskCompletionDao().insert(
            TaskCompletionEntity(
                taskId = task.id,
                dateEpochDay = task.dateEpochDay,
                completedAtEpochMs = now,
            ),
        )
    }

    /** Returns the history row id written by this completion, if any. */
    private suspend fun completeTaskInDb(task: TaskEntity, now: Long): Long? {
        // The notification of the finished occurrence must not survive: for a
        // repeating task the row stays open on its next date, and the old
        // Done action would otherwise complete that one.
        NotifHelper.cancelTaskNotification(core.appContext, task.id)
        if (task.repeatType != "NONE") {
            val nextDate = RepeatLogic.nextAfterCompletion(
                current = LocalDate.ofEpochDay(task.dateEpochDay),
                today = LocalDate.now(),
                repeatType = task.repeatType,
                interval = task.repeatInterval,
                weekdaysBitmask = task.repeatWeekdays,
                anchorDay = task.repeatAnchorDay,
            )
            if (nextDate != null) {
                var completionId: Long? = null
                db.withTransaction {
                    completionId = recordCompletion(task, now)
                    db.taskDao().update(
                        task.copy(
                            dateEpochDay = nextDate.toEpochDay(),
                            completed = false,
                            completedAtEpochMs = 0,
                            updatedAtEpochMs = now,
                        ),
                    )
                    db.subTaskDao().getByTask(task.id).forEach { sub ->
                        db.subTaskDao().update(sub.copy(done = false))
                    }
                }
                return completionId
            }
        }
        var completionId: Long? = null
        db.withTransaction {
            db.taskDao().setCompleted(task.id, true, now)
            completionId = recordCompletion(task, now)
        }
        return completionId
    }

    /**
     * What one completion changed, kept in memory so a snackbar can put it
     * back: the row before it, its subtasks, and the history row it wrote.
     */
    data class CompletedTask(
        val task: TaskEntity,
        val subtasks: List<SubTaskEntity>,
        val completionId: Long?,
    )

    suspend fun setTaskCompleted(task: TaskEntity, completed: Boolean): CompletedTask? {
        val now = System.currentTimeMillis()
        var snapshot: CompletedTask? = null
        if (completed) {
            val subtasks = db.subTaskDao().getByTask(task.id)
            val completionId = completeTaskInDb(task, now)
            snapshot = CompletedTask(task, subtasks, completionId)
        } else {
            db.withTransaction {
                db.taskDao().setCompleted(task.id, false, 0)
                // Reopening undoes the latest completion, so its history row
                // goes away with it.
                db.taskCompletionDao().deleteLatestForTask(task.id)
            }
        }
        withContext(NonCancellable) {
            core.rescheduleTask(task.id)
            core.syncCalendarFor(task.id)
        }
        core.refreshWidgets()
        return snapshot
    }

    /**
     * Puts back what [CompletedTask] captured: the old date and completed
     * state, the subtasks as they were, and removes the history row of the
     * completion that is being undone.
     */
    suspend fun undoCompletion(snapshots: List<CompletedTask>) {
        if (snapshots.isEmpty()) return
        db.withTransaction {
            snapshots.forEach { snapshot ->
                snapshot.completionId?.let { db.taskCompletionDao().deleteById(it) }
                // A task deleted in the meantime comes back, so the undo never
                // loses the row it promised to restore.
                if (db.taskDao().getById(snapshot.task.id) == null) {
                    db.taskDao().insert(snapshot.task)
                } else {
                    db.taskDao().update(snapshot.task)
                }
                db.subTaskDao().deleteByTask(snapshot.task.id)
                snapshot.subtasks.forEach { db.subTaskDao().insert(it.copy(id = 0)) }
            }
        }
        withContext(NonCancellable) {
            snapshots.forEach {
                core.rescheduleTask(it.task.id)
                core.syncCalendarFor(it.task.id)
            }
        }
        core.refreshWidgets()
    }

    suspend fun toggleStarred(id: Long) {
        db.taskDao().toggleStarred(id)
        core.refreshWidgets()
    }

    /**
     * Moves a task to the Trash. Its reminder, notification and calendar entry
     * go right away, while the row and its attachment files stay until the row
     * is purged, so a restore brings everything back.
     */
    suspend fun deleteTask(task: TaskEntity) {
        moveToTrash(listOf(task))
    }

    private suspend fun moveToTrash(tasks: List<TaskEntity>, at: Long = System.currentTimeMillis()) {
        if (tasks.isEmpty()) return
        val appContext = core.appContext
        withContext(NonCancellable) {
            tasks.forEach { task ->
                ReminderScheduler.cancelTask(appContext, task.id)
                NotifHelper.cancelTaskNotification(appContext, task.id)
                if (task.calendarEventId > 0L) CalendarSync.delete(appContext, task.calendarEventId)
            }
            tasks.map { it.id }.chunked(500).forEach { db.taskDao().trashByIds(it, at) }
        }
        core.refreshWidgets()
    }

    /** Puts a trashed task back and schedules its reminder again. */
    suspend fun restoreTask(task: TaskEntity) {
        db.taskDao().restoreByIds(listOf(task.id))
        withContext(NonCancellable) {
            core.rescheduleTask(task.id)
            core.syncCalendarFor(task.id)
        }
        core.refreshWidgets()
    }

    /** Removes one trashed task for good, with its attachment files. */
    suspend fun deleteTaskForever(task: TaskEntity) {
        val attachmentPaths = db.attachmentDao().getByTask(task.id).map { it.path } + task.attachmentPath
        withContext(NonCancellable) {
            db.taskDao().deleteById(task.id)
            attachmentPaths.forEach { core.deleteAttachmentFile(it) }
        }
        core.refreshWidgets()
    }

    /**
     * Drops trashed rows whose deletion is older than the retention window,
     * with their attachment files. Runs at app start.
     */
    suspend fun purgeExpiredTrash(now: Long = System.currentTimeMillis()) {
        val expired = db.taskDao().getTrashedBefore(TrashLogic.expiryCutoff(now))
        if (expired.isEmpty()) return
        val expiredIds = TrashLogic.expiredIds(expired.map { it.id to it.deletedAtEpochMs }, now)
        if (expiredIds.isEmpty()) return
        val attachmentPaths = expired.flatMap { task ->
            db.attachmentDao().getByTask(task.id).map { it.path } + task.attachmentPath
        }
        withContext(NonCancellable) {
            expiredIds.chunked(500).forEach { db.taskDao().deleteByIds(it) }
            attachmentPaths.forEach { core.deleteAttachmentFile(it) }
        }
        core.refreshWidgets()
    }

    suspend fun bulkComplete(tasks: List<TaskEntity>): List<CompletedTask> {
        val now = System.currentTimeMillis()
        // Already completed rows have nothing to complete or undo.
        val open = tasks.filter { !it.completed }
        val done = open.map { task ->
            val subtasks = db.subTaskDao().getByTask(task.id)
            CompletedTask(task, subtasks, completeTaskInDb(task, now))
        }
        withContext(NonCancellable) {
            open.forEach {
                core.rescheduleTask(it.id)
                core.syncCalendarFor(it.id)
            }
        }
        core.refreshWidgets()
        return done
    }

    /**
     * Moves tasks to the Trash and keeps a snapshot for the undo snackbar.
     * The rows and files are not removed, so [restoreDeletedTasks] only has to
     * clear the stamp and [discardDeletedTasks] has nothing left to do.
     */
    suspend fun deleteTasksForUndo(tasks: List<TaskEntity>): List<DeletedTask> {
        val deleted = tasks.map { task ->
            DeletedTask(
                task,
                db.subTaskDao().getByTask(task.id),
                db.attachmentDao().getByTask(task.id),
                db.taskCompletionDao().getByTask(task.id),
            )
        }
        moveToTrash(tasks)
        return deleted
    }

    suspend fun restoreDeletedTasks(deleted: List<DeletedTask>) {
        if (deleted.isEmpty()) return
        val ids = deleted.map { it.task.id }
        db.taskDao().restoreByIds(ids)
        ids.forEach { id ->
            core.rescheduleTask(id)
            core.syncCalendarFor(id)
        }
        core.refreshWidgets()
    }

    /**
     * The snackbar expired without Undo. The tasks simply stay in the Trash
     * with their files, to be restored there or purged after 30 days.
     */
    suspend fun discardDeletedTasks(deleted: List<DeletedTask>) = Unit

    /** Writes a manual order to sortOrder, used after a drag or a move action. */
    suspend fun renumberSortOrder(orderedIds: List<Long>) {
        if (orderedIds.isEmpty()) return
        db.withTransaction {
            orderedIds.forEachIndexed { index, id ->
                db.taskDao().setSortOrder(id, index + 1)
            }
        }
    }

    suspend fun deleteCompletedTasks() {
        val completed = db.taskDao().getCompleted()
        val attachmentPaths = completed.flatMap { task ->
            db.attachmentDao().getByTask(task.id).map { it.path } + task.attachmentPath
        }
        // Remove the rows first so a shared file is only deleted when the
        // last task that references it is gone.
        db.taskDao().deleteCompleted()
        attachmentPaths.forEach { core.deleteAttachmentFile(it) }
        core.refreshWidgets()
    }

    suspend fun saveCategory(category: CategoryEntity): Long {
        return if (category.id == 0L) db.categoryDao().insert(category) else {
            db.categoryDao().update(category)
            category.id
        }
    }

    suspend fun deleteCategory(category: CategoryEntity) {
        db.taskDao().clearCategory(category.id)
        db.templateDao().clearCategory(category.id)
        db.categoryDao().deleteById(category.id)
    }

    suspend fun toggleSubtask(sub: SubTaskEntity) {
        db.subTaskDao().update(sub.copy(done = !sub.done))
    }

    suspend fun saveTemplate(template: TemplateEntity): Long {
        return if (template.id == 0L) db.templateDao().insert(template) else {
            db.templateDao().update(template)
            template.id
        }
    }

    suspend fun deleteTemplate(id: Long) {
        db.templateDao().deleteById(id)
    }

    suspend fun taskFromTemplate(template: TemplateEntity, date: LocalDate): Long {
        val now = System.currentTimeMillis()
        val task = TaskEntity(
            title = template.title,
            notes = template.notes,
            categoryId = template.categoryId,
            priority = template.priority,
            dateEpochDay = date.toEpochDay(),
            reminderMinutesBefore = template.reminderMinutesBefore,
            repeatType = template.repeatType,
            repeatInterval = template.repeatInterval,
            repeatWeekdays = template.repeatWeekdays,
            repeatAnchorDay = RepeatLogic.startAnchor(template.repeatType, date),
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
        val subs = template.subtaskTitles.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
            .map { SubTaskEntity(taskId = 0, title = it) }
        return saveTask(task, subs, emptyList(), listOf(template.reminderMinutesBefore))
    }
}
