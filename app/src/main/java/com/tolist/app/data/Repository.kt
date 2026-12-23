package com.tolist.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.room.withTransaction
import com.tolist.app.domain.AttachmentCleanup
import com.tolist.app.domain.AttachmentFiles
import com.tolist.app.domain.BackupCrypto
import com.tolist.app.domain.BackupLimits
import com.tolist.app.domain.BackupPassphraseLogic
import com.tolist.app.domain.BackupTooLargeException
import com.tolist.app.domain.BackupValidation
import com.tolist.app.domain.RepeatLogic
import com.tolist.app.domain.RestoreFiles
import com.tolist.app.domain.WidgetRefreshGate
import com.tolist.app.reminder.NotifHelper
import com.tolist.app.reminder.ReminderScheduler
import com.tolist.app.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import java.util.Locale

/** How long a widget update waits to merge a burst of data changes. */
private const val WIDGET_REFRESH_DEBOUNCE_MS = 500L

/** Outcome of a backup import, so the UI can tell a wrong passphrase apart. */
enum class ImportResult { SUCCESS, INVALID, PASSPHRASE_REQUIRED, WRONG_PASSPHRASE }

/**
 * A task removed from the list but kept in memory so a snackbar can bring it
 * back with the same id, subtasks, attachment rows and completion history.
 * Attachment files stay on disk until the deletion is discarded.
 */
data class DeletedTask(
    val task: TaskEntity,
    val subtasks: List<SubTaskEntity>,
    val attachments: List<TaskAttachmentEntity>,
    val completions: List<TaskCompletionEntity>,
)

class ToListRepository(context: Context) : TodayDataSource {
    private val appContext = context.applicationContext
    private val db = ToListDatabase.get(appContext)
    val prefs = PreferencesRepository(appContext)
    /** The persisted focus timer, shared by the screen and the end alarm. */
    val focus = FocusSessionController(appContext)
    private val flags = appContext.getSharedPreferences("flags", Context.MODE_PRIVATE)

    /**
     * Application-level scope for work that must outlive the screen or sheet
     * that started it: a repository write launched from a dismissible sheet,
     * a widget refresh, an undo that waits for its snackbar. It lives as long
     * as the process, never tied to a composition.
     */
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val settings: Flow<AppSettings> = prefs.settings
    override val tasks: Flow<List<TaskEntity>> = db.taskDao().observeAll()
    override val categories: Flow<List<CategoryEntity>> = db.categoryDao().observeAll()
    val habits: Flow<List<HabitEntity>> = db.habitDao().observeAll()
    val habitLogs: Flow<List<HabitLogEntity>> = db.habitLogDao().observeAll()
    val notes: Flow<List<NoteEntity>> = db.noteDao().observeAll()
    val focusSessions: Flow<List<FocusSessionEntity>> = db.focusSessionDao().observeRecent()
    val templates: Flow<List<TemplateEntity>> = db.templateDao().observeAll()
    val galleryAttachments: Flow<List<TaskAttachmentEntity>> = db.attachmentDao().observeAllWithTask()
    val taskCompletions: Flow<List<TaskCompletionEntity>> = db.taskCompletionDao().observeAll()

    fun attachmentsOf(taskId: Long): Flow<List<TaskAttachmentEntity>> = db.attachmentDao().observeByTask(taskId)

    /** Finished occurrences of [taskId], newest first. */
    fun completionsOf(taskId: Long): Flow<List<TaskCompletionEntity>> = db.taskCompletionDao().observeByTask(taskId)

    override suspend fun attachments(taskId: Long): List<TaskAttachmentEntity> = db.attachmentDao().getByTask(taskId)

    fun tasksByDate(day: Long): Flow<List<TaskEntity>> = db.taskDao().observeByDate(day)
    fun upcoming(fromDay: Long): Flow<List<TaskEntity>> = db.taskDao().observeUpcoming(fromDay)
    fun completedTasks(): Flow<List<TaskEntity>> = db.taskDao().observeCompleted()
    fun starredTasks(): Flow<List<TaskEntity>> = db.taskDao().observeStarred()
    fun tasksByCategory(categoryId: Long): Flow<List<TaskEntity>> = db.taskDao().observeByCategory(categoryId)
    fun searchTasks(query: String): Flow<List<TaskEntity>> = db.taskDao().search(query)
    fun taskById(id: Long): Flow<TaskEntity?> = db.taskDao().observeById(id)
    override fun subtasksOf(taskId: Long): Flow<List<SubTaskEntity>> = db.subTaskDao().observeByTask(taskId)
    fun noteById(id: Long): Flow<NoteEntity?> = db.noteDao().observeById(id)
    fun routineFor(day: Long): Flow<List<RoutineItemEntity>> = db.routineItemDao().observeByDate(day)

    suspend fun getTask(id: Long): TaskEntity? = db.taskDao().getById(id)

    override suspend fun setTodaySort(value: String) {
        prefs.setTodaySort(value)
    }

    private suspend fun tasksOnce(): List<TaskEntity> = db.taskDao().observeAll().first()

    /**
     * Open tasks only, which is all the home screen widgets ever show, so a
     * widget refresh does not read the completed rows too.
     */
    suspend fun openTasksOnce(): List<TaskEntity> = db.taskDao().getOpen()

    private val widgetRefreshGate = WidgetRefreshGate()

    /**
     * Reloads the home screen widgets, at most once per burst of changes. It
     * runs on the app scope and is never awaited: a save returns as soon as
     * its row is written, and the short wait that merges a burst happens in
     * the background. A change that lands while the refresh runs gets one
     * more pass. A cancelled pass releases the gate through [WidgetRefreshGate.abort],
     * so a queued change still gets its pass.
     */
    private fun refreshWidgets() {
        appScope.launch { runWidgetRefresh() }
    }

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

    private suspend fun deleteAttachmentFile(path: String) {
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

    suspend fun backfillCalendarEvents() {
        db.taskDao().getOpen().forEach { syncCalendarFor(it.id) }
    }

    suspend fun removeAllCalendarEvents() {
        withContext(Dispatchers.IO) {
            db.taskDao().getWithCalendarEvent().forEach { task ->
                CalendarSync.delete(appContext, task.calendarEventId)
                db.taskDao().setCalendarEventId(task.id, 0L)
            }
        }
    }

    private suspend fun syncCalendarFor(taskId: Long) {
        val currentSettings = prefs.current()
        if (!currentSettings.calendarSync) return
        val granted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.WRITE_CALENDAR,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return
        val task = db.taskDao().getById(taskId) ?: return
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

    private suspend fun rescheduleTask(taskId: Long) {
        val task = db.taskDao().getById(taskId) ?: return
        if (task.completed) {
            ReminderScheduler.cancelTask(appContext, task.id)
            NotifHelper.cancelTaskNotification(appContext, task.id)
        } else {
            ReminderScheduler.scheduleTask(appContext, task)
        }
    }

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

    /**
     * Deletes attachment files that no task references and that are older than
     * [AttachmentCleanup.SAFETY_WINDOW_MS]. Runs at app start so files left
     * behind by a killed undo snackbar or a crashed editor do not pile up.
     */
    suspend fun cleanupOrphanedAttachments() = withContext(Dispatchers.IO) {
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
        tasksOnce().forEach { addReferenced(it.attachmentPath) }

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

    override suspend fun saveTask(
        task: TaskEntity,
        subtasks: List<SubTaskEntity>,
        attachments: List<Pair<String, String>>,
    ): Long {
        val now = System.currentTimeMillis()
        val stamped = task.copy(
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
            newId
        }
        val keptPaths = attachments.map { it.first }.toSet()
        previousAttachments.filter { it.path !in keptPaths }.forEach { deleteAttachmentFile(it.path) }
        // The row is saved already, so a cancelled caller (a closed sheet)
        // must not skip the alarm and the calendar entry that belong to it.
        withContext(NonCancellable) {
            rescheduleTask(id)
            syncCalendarFor(id)
        }
        refreshWidgets()
        return id
    }

    suspend fun saveTaskOnly(task: TaskEntity): Long {
        return saveTask(
            task,
            db.subTaskDao().getByTask(task.id),
            db.attachmentDao().getByTask(task.id).map { it.path to it.kind },
        )
    }

    /**
     * Saves [task] as a new task and copies its attachment files to fresh
     * names first, so the duplicate and the original never share one file.
     * Deleting either task then leaves the other's attachment intact.
     */
    override suspend fun duplicateTask(
        task: TaskEntity,
        subtasks: List<SubTaskEntity>,
        attachments: List<Pair<String, String>>,
    ): Long = withContext(Dispatchers.IO) {
        val attachmentDir = File(appContext.filesDir, "attachments").apply { mkdirs() }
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
        saveTask(task.copy(id = 0), subtasks, copied)
    }

    /**
     * Moves a task to [date]. [moveSeries] moves a repeating task's whole
     * schedule, so its month anchor follows the new day; without it only this
     * occurrence moves and the series keeps its own grid.
     */
    override suspend fun moveTaskToDate(task: TaskEntity, date: LocalDate, moveSeries: Boolean) {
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
            rescheduleTask(task.id)
            syncCalendarFor(task.id)
        }
        refreshWidgets()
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
        NotifHelper.cancelTaskNotification(appContext, task.id)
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
            rescheduleTask(task.id)
            syncCalendarFor(task.id)
        }
        refreshWidgets()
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
                rescheduleTask(it.task.id)
                syncCalendarFor(it.task.id)
            }
        }
        refreshWidgets()
    }

    override suspend fun toggleStarred(id: Long) {
        db.taskDao().toggleStarred(id)
        refreshWidgets()
    }

    suspend fun deleteTask(task: TaskEntity) {
        val attachmentPaths = db.attachmentDao().getByTask(task.id).map { it.path } + task.attachmentPath
        withContext(NonCancellable) {
            ReminderScheduler.cancelTask(appContext, task.id)
            NotifHelper.cancelTaskNotification(appContext, task.id)
            if (task.calendarEventId > 0L) CalendarSync.delete(appContext, task.calendarEventId)
            // Remove the rows first: a file still referenced by another task is
            // then kept by deleteAttachmentFile instead of being deleted twice.
            db.taskDao().deleteById(task.id)
            attachmentPaths.forEach { deleteAttachmentFile(it) }
        }
        refreshWidgets()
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
                rescheduleTask(it.id)
                syncCalendarFor(it.id)
            }
        }
        refreshWidgets()
        return done
    }

    /**
     * A task removed from the list but kept in memory so a snackbar can bring
     * it back with the same id, subtasks and attachment rows. Attachment files
     * stay on disk until [discardDeletedTasks] runs.
     */
    override suspend fun deleteTasksForUndo(tasks: List<TaskEntity>): List<DeletedTask> {
        val deleted = tasks.map { task ->
            DeletedTask(
                task,
                db.subTaskDao().getByTask(task.id),
                db.attachmentDao().getByTask(task.id),
                db.taskCompletionDao().getByTask(task.id),
            )
        }
        withContext(NonCancellable) {
            tasks.forEach { task ->
                ReminderScheduler.cancelTask(appContext, task.id)
                NotifHelper.cancelTaskNotification(appContext, task.id)
                if (task.calendarEventId > 0L) CalendarSync.delete(appContext, task.calendarEventId)
            }
            tasks.map { it.id }.chunked(500).forEach { db.taskDao().deleteByIds(it) }
        }
        refreshWidgets()
        return deleted
    }

    override suspend fun restoreDeletedTasks(deleted: List<DeletedTask>) {
        if (deleted.isEmpty()) return
        val restoredIds = mutableListOf<Long>()
        db.withTransaction {
            deleted.forEach { item ->
                // Keep the original id when it is still free. If a new task
                // took it in the meantime, restore as a fresh row instead of
                // overwriting that task.
                val targetId = if (db.taskDao().getById(item.task.id) == null) {
                    db.taskDao().insert(item.task)
                } else {
                    db.taskDao().insert(item.task.copy(id = 0))
                }
                item.subtasks.forEach { db.subTaskDao().insert(it.copy(id = 0, taskId = targetId)) }
                item.attachments.forEach { db.attachmentDao().insert(it.copy(id = 0, taskId = targetId)) }
                item.completions.forEach { db.taskCompletionDao().insert(it.copy(id = 0, taskId = targetId)) }
                restoredIds.add(targetId)
            }
        }
        restoredIds.forEach { id ->
            rescheduleTask(id)
            syncCalendarFor(id)
        }
        refreshWidgets()
    }

    override suspend fun discardDeletedTasks(deleted: List<DeletedTask>) {
        deleted.forEach { item ->
            item.attachments.forEach { deleteAttachmentFile(it.path) }
            deleteAttachmentFile(item.task.attachmentPath)
        }
    }

    /** Writes a manual order to sortOrder, used after a drag or a move action. */
    override suspend fun renumberSortOrder(orderedIds: List<Long>) {
        if (orderedIds.isEmpty()) return
        db.withTransaction {
            orderedIds.forEachIndexed { index, id ->
                db.taskDao().setSortOrder(id, index + 1)
            }
        }
    }

    override suspend fun deleteCompletedTasks() {
        val completed = db.taskDao().getCompleted()
        val attachmentPaths = completed.flatMap { task ->
            db.attachmentDao().getByTask(task.id).map { it.path } + task.attachmentPath
        }
        // Remove the rows first so a shared file is only deleted when the
        // last task that references it is gone.
        db.taskDao().deleteCompleted()
        attachmentPaths.forEach { deleteAttachmentFile(it) }
        refreshWidgets()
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

    suspend fun saveHabit(habit: HabitEntity): Long {
        return if (habit.id == 0L) {
            db.habitDao().insert(habit.copy(createdAtEpochMs = System.currentTimeMillis()))
        } else {
            db.habitDao().update(habit)
            habit.id
        }
    }

    suspend fun deleteHabit(habit: HabitEntity) {
        db.habitDao().deleteById(habit.id)
    }

    suspend fun toggleHabitDay(habitId: Long, day: Long) {
        db.withTransaction {
            val existing = db.habitLogDao().getOnDay(habitId, day)
            if (existing != null) {
                db.habitLogDao().deleteOnDay(habitId, day)
            } else {
                db.habitLogDao().insert(HabitLogEntity(habitId = habitId, dateEpochDay = day, done = true))
            }
        }
    }

    suspend fun habitLogsFor(habitId: Long): List<HabitLogEntity> = db.habitLogDao().getByHabit(habitId)

    suspend fun toggleSubtask(sub: SubTaskEntity) {
        db.subTaskDao().update(sub.copy(done = !sub.done))
    }

    suspend fun saveNote(note: NoteEntity): Long {
        val now = System.currentTimeMillis()
        val stamped = note.copy(
            createdAtEpochMs = if (note.id == 0L) now else note.createdAtEpochMs.takeIf { it != 0L } ?: now,
            updatedAtEpochMs = now,
        )
        return if (stamped.id == 0L) db.noteDao().insert(stamped) else {
            db.noteDao().update(stamped)
            stamped.id
        }
    }

    suspend fun deleteNote(id: Long) {
        db.noteDao().deleteById(id)
    }

    /**
     * Records a focus session once per start time. The unique index on
     * startedAtEpochMs makes a duplicate from the timer screen and the alarm
     * receiver impossible, so one finished session is never counted twice.
     * Returns true when the row was written.
     */
    suspend fun insertFocusSessionOnce(
        startedAtEpochMs: Long,
        label: String,
        plannedMinutes: Int,
        elapsedSeconds: Int,
        finishedAtEpochMs: Long,
        completed: Boolean,
    ): Boolean {
        if (startedAtEpochMs <= 0L) return false
        return db.focusSessionDao().insertOnce(
            FocusSessionEntity(
                label = label,
                plannedMinutes = plannedMinutes,
                elapsedSeconds = elapsedSeconds,
                startedAtEpochMs = startedAtEpochMs,
                finishedAtEpochMs = finishedAtEpochMs,
                completed = completed,
            ),
        ) != -1L
    }

    /**
     * Drops old backup files from the cache. The latest export is shared from
     * the same folder, so this only runs at app start and before a new export
     * writes its file.
     */
    suspend fun cleanupBackupCache() = withContext(Dispatchers.IO) {
        File(appContext.cacheDir, "backup").listFiles()?.forEach { file ->
            try {
                file.delete()
            } catch (e: Exception) {
                // Locked or already gone, the next start tries again.
            }
        }
    }

    suspend fun deleteFocusSession(id: Long) {
        db.focusSessionDao().deleteById(id)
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
        return saveTask(task, subs, emptyList())
    }

    suspend fun ensureRoutineFor(day: LocalDate) {
        val epochDay = day.toEpochDay()
        val flagKey = "routine_seeded_$epochDay"
        if (flags.getBoolean(flagKey, false)) return
        val existing = db.routineItemDao().getByDate(epochDay)
        if (existing.isNotEmpty()) {
            flags.edit().putBoolean(flagKey, true).apply()
            return
        }
        val indonesian = LanguagePrefs.isIndonesian(appContext)
        val morning = if (indonesian) {
            listOf("Bangun dan minum air", "Olahraga ringan", "Mandi dan sarapan", "Tulis tiga prioritas hari ini")
        } else {
            listOf("Wake up and drink water", "Light exercise", "Shower and breakfast", "Write today's top three")
        }
        val evening = if (indonesian) {
            listOf("Review tugas yang selesai", "Tulis jurnal singkat", "Siapkan pakaian besok", "Matikan layar 30 menit sebelum tidur")
        } else {
            listOf("Review finished tasks", "Write a short journal", "Prepare tomorrow's clothes", "Screens off 30 minutes before bed")
        }
        val items = mutableListOf<RoutineItemEntity>()
        morning.forEachIndexed { index, title ->
            items.add(RoutineItemEntity(dateEpochDay = epochDay, phase = "MORNING", title = title, sortOrder = index))
        }
        evening.forEachIndexed { index, title ->
            items.add(RoutineItemEntity(dateEpochDay = epochDay, phase = "EVENING", title = title, sortOrder = index))
        }
        db.routineItemDao().insertAll(items)
        flags.edit().putBoolean(flagKey, true).apply()
    }

    suspend fun addRoutineItem(day: LocalDate, phase: String, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        ensureRoutineFor(day)
        val existing = db.routineItemDao().getByDate(day.toEpochDay())
        val nextOrder = (existing.filter { it.phase == phase }.maxOfOrNull { it.sortOrder } ?: -1) + 1
        db.routineItemDao().insert(
            RoutineItemEntity(dateEpochDay = day.toEpochDay(), phase = phase, title = clean, sortOrder = nextOrder),
        )
    }

    suspend fun setRoutineDone(item: RoutineItemEntity, done: Boolean) {
        db.routineItemDao().update(item.copy(done = done))
    }

    suspend fun deleteRoutineItem(item: RoutineItemEntity) {
        db.routineItemDao().deleteById(item.id)
    }

    /** Removes the routine seeding flags so a routine is rebuilt from scratch. */
    private fun clearRoutineSeedFlags() {
        val editor = flags.edit()
        flags.all.keys.filter { it.startsWith("routine_seeded_") }.forEach { editor.remove(it) }
        editor.apply()
    }

    /**
     * Drops transient state that would otherwise survive a wipe and point at
     * data that no longer exists: routine flags, snoozed reminders, posted
     * reminder markers and the widget cache.
     */
    private fun clearTransientState() {
        clearRoutineSeedFlags()
        listOf("snoozes", "reminder_notified", "widget_cache").forEach { name ->
            appContext.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().apply()
        }
    }

    suspend fun clearAllData() {
        val allTasks = tasksOnce()
        val attachmentPaths = db.attachmentDao().observeAll().first().map { it.path } +
            allTasks.map { it.attachmentPath }
        allTasks.forEach { task ->
            ReminderScheduler.cancelTask(appContext, task.id)
            NotifHelper.cancelTaskNotification(appContext, task.id)
            if (task.calendarEventId > 0L) CalendarSync.delete(appContext, task.calendarEventId)
        }
        ReminderScheduler.cancelFocus(appContext)
        NotifHelper.cancelAll(appContext)
        clearTransientState()
        db.withTransaction {
            db.attachmentDao().deleteAll()
            db.subTaskDao().deleteAll()
            db.taskCompletionDao().deleteAll()
            db.habitLogDao().deleteAll()
            db.taskDao().deleteAll()
            db.habitDao().deleteAll()
            db.noteDao().deleteAll()
            db.focusSessionDao().deleteAll()
            db.templateDao().deleteAll()
            db.routineItemDao().deleteAll()
            db.categoryDao().deleteAll()
            flags.edit().remove("seeded_v1").apply()
            initSeed()
        }
        // The rows are gone, so every file is now unreferenced and removed.
        attachmentPaths.forEach { deleteAttachmentFile(it) }
        refreshWidgets()
    }

    suspend fun exportBackupFile(): File =
        withContext(Dispatchers.IO) { exportBackupFileBlocking(null) }

    /**
     * Exports the backup and, when [passphrase] is not empty, encrypts it into
     * a .tlst file. The passphrase array is wiped before this returns.
     */
    suspend fun exportBackupFile(passphrase: CharArray?): File =
        withContext(Dispatchers.IO) {
            try {
                if (passphrase != null && passphrase.size < BackupPassphraseLogic.MIN_LENGTH) {
                    throw IllegalArgumentException("The backup passphrase is too short.")
                }
                exportBackupFileBlocking(passphrase)
            } finally {
                passphrase?.fill('\u0000')
            }
        }

    private suspend fun exportBackupFileBlocking(passphrase: CharArray?): File {
        val root = JSONObject()
        root.put("app", "tolist")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())

        val taskList = tasksOnce()
        val tasksJson = JSONArray()
        taskList.forEach { task ->
            tasksJson.put(JSONObject().apply {
                put("id", task.id)
                put("title", task.title)
                put("notes", task.notes)
                put("categoryId", task.categoryId)
                put("priority", task.priority)
                put("starred", task.starred)
                put("dateEpochDay", task.dateEpochDay)
                put("timeMinutes", task.timeMinutes)
                put("deadlineEpochDay", task.deadlineEpochDay)
                put("reminderMinutesBefore", task.reminderMinutesBefore)
                put("repeatType", task.repeatType)
                put("repeatInterval", task.repeatInterval)
                put("repeatWeekdays", task.repeatWeekdays)
                put("repeatAnchorDay", task.repeatAnchorDay)
                put("completed", task.completed)
                put("completedAtEpochMs", task.completedAtEpochMs)
                put("createdAtEpochMs", task.createdAtEpochMs)
                put("updatedAtEpochMs", task.updatedAtEpochMs)
                put("sortOrder", task.sortOrder)
            })
        }
        root.put("tasks", tasksJson)

        val subtasksJson = JSONArray()
        taskList.forEach { task ->
            db.subTaskDao().getByTask(task.id).forEach { sub ->
                subtasksJson.put(JSONObject().apply {
                    put("taskId", sub.taskId)
                    put("title", sub.title)
                    put("done", sub.done)
                    put("sortOrder", sub.sortOrder)
                })
            }
        }
        root.put("subtasks", subtasksJson)

        val completionsJson = JSONArray()
        db.taskCompletionDao().observeAll().first().forEach { completion ->
            completionsJson.put(JSONObject().apply {
                put("taskId", completion.taskId)
                put("dateEpochDay", completion.dateEpochDay)
                put("completedAtEpochMs", completion.completedAtEpochMs)
            })
        }
        root.put("taskCompletions", completionsJson)

        val attachmentsJson = JSONArray()
        db.attachmentDao().observeAll().first().forEach { attachment ->
            attachmentsJson.put(JSONObject().apply {
                put("taskId", attachment.taskId)
                put("path", File(attachment.path).name)
                put("kind", attachment.kind)
                put("sortOrder", attachment.sortOrder)
            })
        }
        root.put("attachments", attachmentsJson)

        val categoriesJson = JSONArray()
        db.categoryDao().observeAll().first().forEach { category ->
            categoriesJson.put(JSONObject().apply {
                put("id", category.id)
                put("name", category.name)
                put("colorHex", category.colorHex)
                put("sortOrder", category.sortOrder)
            })
        }
        root.put("categories", categoriesJson)

        val habitsJson = JSONArray()
        db.habitDao().observeAll().first().forEach { habit ->
            habitsJson.put(JSONObject().apply {
                put("id", habit.id)
                put("name", habit.name)
                put("colorHex", habit.colorHex)
                put("targetPerWeek", habit.targetPerWeek)
                put("createdAtEpochMs", habit.createdAtEpochMs)
            })
        }
        root.put("habits", habitsJson)

        val habitLogsJson = JSONArray()
        db.habitLogDao().observeAll().first().forEach { log ->
            habitLogsJson.put(JSONObject().apply {
                put("habitId", log.habitId)
                put("dateEpochDay", log.dateEpochDay)
                put("done", log.done)
            })
        }
        root.put("habitLogs", habitLogsJson)

        val notesJson = JSONArray()
        db.noteDao().observeAll().first().forEach { note ->
            notesJson.put(JSONObject().apply {
                put("id", note.id)
                put("title", note.title)
                put("body", note.body)
                put("pinned", note.pinned)
                put("colorHex", note.colorHex)
                put("createdAtEpochMs", note.createdAtEpochMs)
                put("updatedAtEpochMs", note.updatedAtEpochMs)
            })
        }
        root.put("notes", notesJson)

        val focusJson = JSONArray()
        db.focusSessionDao().observeAllSessions().first().forEach { session ->
            focusJson.put(JSONObject().apply {
                put("label", session.label)
                put("plannedMinutes", session.plannedMinutes)
                put("elapsedSeconds", session.elapsedSeconds)
                put("startedAtEpochMs", session.startedAtEpochMs)
                put("finishedAtEpochMs", session.finishedAtEpochMs)
                put("completed", session.completed)
            })
        }
        root.put("focusSessions", focusJson)

        val templatesJson = JSONArray()
        db.templateDao().observeAll().first().forEach { template ->
            templatesJson.put(JSONObject().apply {
                put("id", template.id)
                put("title", template.title)
                put("notes", template.notes)
                put("categoryId", template.categoryId)
                put("priority", template.priority)
                put("reminderMinutesBefore", template.reminderMinutesBefore)
                put("repeatType", template.repeatType)
                put("repeatInterval", template.repeatInterval)
                put("repeatWeekdays", template.repeatWeekdays)
                put("subtaskTitles", template.subtaskTitles)
            })
        }
        root.put("templates", templatesJson)

        val routineJson = JSONArray()
        db.routineItemDao().observeAll().first().forEach { item ->
            routineJson.put(JSONObject().apply {
                put("dateEpochDay", item.dateEpochDay)
                put("phase", item.phase)
                put("title", item.title)
                put("done", item.done)
                put("sortOrder", item.sortOrder)
            })
        }
        root.put("routineItems", routineJson)

        val dir = File(appContext.cacheDir, "backup").apply { mkdirs() }
        // Only the newest export is kept: older ZIPs are already shared or
        // stale, and they pile up in the cache otherwise.
        dir.listFiles()?.forEach { it.delete() }
        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(java.util.Date())
        val zipFile = File(dir, "tolist-backup-$stamp.zip")

        // One entry per distinct file name: two rows that share a file would
        // otherwise fail the archive with a duplicate entry.
        val attachmentEntries = AttachmentFiles.zipEntries(
            db.attachmentDao().observeAll().first().map { it.path },
        ) { File(it).exists() }
        // The JSON is written without indentation: one copy instead of a
        // second pretty-printed one, and it stays under the import limit.
        val json = root.toString().toByteArray(Charsets.UTF_8)
        BackupLimits.exportLimit(attachmentEntries.map { File(it.first).length() }, json.size.toLong())
            ?.let { throw BackupTooLargeException(it) }

        java.util.zip.ZipOutputStream(zipFile.outputStream().buffered()).use { zip ->
            zip.putNextEntry(java.util.zip.ZipEntry("backup.json"))
            zip.write(json)
            zip.closeEntry()
            // Attachments are copied with a fixed buffer, never loaded whole.
            attachmentEntries.forEach { (path, name) ->
                zip.putNextEntry(java.util.zip.ZipEntry("attachments/$name"))
                File(path).inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        // Read the archive back: a backup that cannot be restored is worse
        // than an export that fails here.
        verifyBackupArchive(zipFile, attachmentEntries.associate { "attachments/${it.second}" to File(it.first).length() })
        if (passphrase == null || passphrase.isEmpty()) return zipFile
        // The plain ZIP only exists for the moment it takes to encrypt it.
        val encryptedFile = File(dir, "tolist-backup-$stamp.tlst")
        val encrypted = encryptedFile.outputStream().buffered().use { out ->
            zipFile.inputStream().buffered().use { input ->
                BackupCrypto.encrypt(input, out, passphrase)
            }
        }
        zipFile.delete()
        if (!encrypted) {
            encryptedFile.delete()
            throw java.io.IOException("Could not encrypt the backup")
        }
        return encryptedFile
    }

    /**
     * Reads a written archive back: every entry must be present once and
     * complete, and the JSON must parse as a tolist backup. Throws when the
     * backup could not be restored, so a broken file is never shared.
     */
    private fun verifyBackupArchive(zipFile: File, attachmentSizes: Map<String, Long>) {
        val jsonOut = java.io.ByteArrayOutputStream()
        val seen = mutableSetOf<String>()
        java.util.zip.ZipInputStream(zipFile.inputStream().buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                if (!seen.add(name)) throw java.io.IOException("Duplicate backup entry: $name")
                val buffer = ByteArray(64 * 1024)
                var size = 0L
                while (true) {
                    val read = zip.read(buffer)
                    if (read < 0) break
                    size += read
                    if (name == "backup.json") {
                        if (size > BackupLimits.MAX_JSON_BYTES) throw java.io.IOException("Backup JSON is too large")
                        jsonOut.write(buffer, 0, read)
                    }
                }
                when {
                    name == "backup.json" -> Unit
                    attachmentSizes.containsKey(name) -> {
                        if (size != attachmentSizes.getValue(name)) {
                            throw java.io.IOException("Backup entry is incomplete: $name")
                        }
                    }
                    else -> throw java.io.IOException("Unexpected backup entry: $name")
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        if (seen != attachmentSizes.keys + "backup.json") throw java.io.IOException("Backup is missing entries")
        val root = JSONObject(String(jsonOut.toByteArray(), Charsets.UTF_8))
        if (root.optString("app") != "tolist" || root.optInt("version", 0) != 1) {
            throw java.io.IOException("Backup JSON is not a tolist backup")
        }
    }

    suspend fun importBackup(uri: Uri): Boolean =
        withContext(Dispatchers.IO) { importBackupBlocking(uri, null) == ImportResult.SUCCESS }

    /**
     * Imports a backup, decrypting it first when [passphrase] is not empty.
     * The passphrase array is wiped before this returns.
     */
    suspend fun importBackup(uri: Uri, passphrase: CharArray?): ImportResult =
        withContext(Dispatchers.IO) {
            try {
                importBackupBlocking(uri, passphrase)
            } finally {
                passphrase?.fill('\u0000')
            }
        }

    /** True when [uri] starts with the encrypted backup header. Reads only a few bytes. */
    suspend fun isEncryptedBackup(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        appContext.contentResolver.openInputStream(uri)?.use { input ->
            val header = ByteArray(BackupCrypto.MAGIC.size)
            var offset = 0
            while (offset < header.size) {
                val read = input.read(header, offset, header.size - offset)
                if (read < 0) break
                offset += read
            }
            BackupCrypto.hasMagicHeader(header.copyOf(offset))
        } ?: false
    }

    private data class PreparedBackup(
        val categories: List<CategoryEntity>,
        val habits: List<HabitEntity>,
        val tasks: List<TaskEntity>,
        val subtasks: List<SubTaskEntity>,
        val taskCompletions: List<TaskCompletionEntity>,
        val habitLogs: List<HabitLogEntity>,
        val notes: List<NoteEntity>,
        val focusSessions: List<FocusSessionEntity>,
        val templates: List<TemplateEntity>,
        val routineItems: List<RoutineItemEntity>,
        val attachments: List<TaskAttachmentEntity>,
    )

    private fun stagingAttachmentDir(stagingDir: File): File = File(stagingDir, "attachments")

    private fun stagedAttachmentFiles(stagingDir: File): Map<String, File> {
        val dir = stagingAttachmentDir(stagingDir)
        if (!dir.isDirectory) return emptyMap()
        return dir.listFiles()?.filter { it.isFile }?.associateBy { it.name } ?: emptyMap()
    }

    /**
     * Reads backup.json and stages every attachment entry inside [stagingDir]
     * instead of the real attachment folder, so nothing on disk changes until
     * the JSON has been validated and the database has been replaced.
     */
    private fun extractBackupZip(zipFile: File, stagingDir: File): String? {
        var json: String? = null
        val attachmentDir = stagingAttachmentDir(stagingDir).apply { mkdirs() }
        var total = 0L
        java.util.zip.ZipInputStream(zipFile.inputStream().buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                when {
                    name == "backup.json" -> {
                        val out = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        var read = zip.read(buffer)
                        var size = 0L
                        while (read >= 0) {
                            size += read
                            if (size > BackupLimits.MAX_JSON_BYTES) return null
                            out.write(buffer, 0, read)
                            read = zip.read(buffer)
                        }
                        json = String(out.toByteArray(), Charsets.UTF_8)
                    }
                    name.startsWith("attachments/") -> {
                        val fileName = name.removePrefix("attachments/")
                        if (!BackupValidation.isSafeAttachmentName(fileName)) {
                            return null
                        }
                        val target = File(attachmentDir, fileName)
                        if (!target.exists()) {
                            target.outputStream().use { out ->
                                val buffer = ByteArray(8192)
                                var read = zip.read(buffer)
                                var size = 0L
                                while (read >= 0) {
                                    size += read
                                    total += read
                                    if (size > BackupLimits.MAX_ATTACHMENT_BYTES ||
                                        total > BackupLimits.MAX_TOTAL_ATTACHMENT_BYTES
                                    ) {
                                        target.delete()
                                        return null
                                    }
                                    out.write(buffer, 0, read)
                                    read = zip.read(buffer)
                                }
                            }
                        }
                    }
                    else -> return null
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return json
    }

    /**
     * Moves every staged file into the attachment folder under a name no
     * existing file uses, so a file the old data still references is never
     * overwritten. Returns the old name to new name map and the files created
     * (deleted again if the restore fails).
     */
    private fun moveStagedAttachments(
        stagingDir: File,
        attachmentDir: File,
    ): Pair<Map<String, String>, List<File>> {
        val staged = stagedAttachmentFiles(stagingDir)
        val mapping = mutableMapOf<String, String>()
        val moved = mutableListOf<File>()
        val taken = attachmentDir.listFiles()?.map { it.name }?.toMutableSet() ?: mutableSetOf()
        try {
            staged.keys.sorted().forEach { name ->
                val targetName = RestoreFiles.uniqueTargetName(name, taken)
                val source = staged.getValue(name)
                val target = File(attachmentDir, targetName)
                if (!source.renameTo(target)) {
                    source.copyTo(target, overwrite = false)
                    source.delete()
                }
                taken.add(targetName)
                mapping[name] = targetName
                moved.add(target)
            }
        } catch (e: Exception) {
            moved.forEach { it.delete() }
            throw e
        }
        return mapping to moved
    }

    private fun remapAttachmentPath(path: String, mapping: Map<String, String>): String {
        val file = File(path)
        val newName = mapping[file.name] ?: return path
        return File(file.parentFile, newName).absolutePath
    }

    private suspend fun importBackupBlocking(uri: Uri, passphrase: CharArray?): ImportResult {
        val stagingDir = File(appContext.cacheDir, "restore-${System.currentTimeMillis()}")
        val attachmentDir = File(appContext.filesDir, "attachments").apply { mkdirs() }
        val tempDir = File(appContext.cacheDir, "backup").apply { mkdirs() }
        val temp = File(tempDir, "import-${System.currentTimeMillis()}.tmp")
        var decryptedTemp: File? = null
        var oldTasks: List<TaskEntity> = emptyList()
        var movedFiles: List<File> = emptyList()
        var committed = false
        return try {
            appContext.contentResolver.openInputStream(uri)?.use { source ->
                temp.outputStream().use { sink ->
                    val buffer = ByteArray(16384)
                    var total = 0L
                    var read = source.read(buffer)
                    while (read >= 0) {
                        total += read
                        if (total > BackupLimits.MAX_BACKUP_BYTES) return ImportResult.INVALID
                        sink.write(buffer, 0, read)
                        read = source.read(buffer)
                    }
                }
            } ?: return ImportResult.INVALID
            // An encrypted backup is decrypted into a second temp file first;
            // everything after this point reads the plain ZIP or JSON.
            var payload = temp
            if (BackupCrypto.isEncrypted(temp)) {
                if (passphrase == null || passphrase.isEmpty()) return ImportResult.PASSPHRASE_REQUIRED
                val plain = File(tempDir, "import-${System.currentTimeMillis()}-plain.tmp")
                decryptedTemp = plain
                val decrypted = plain.outputStream().buffered().use { out ->
                    temp.inputStream().buffered().use { input ->
                        BackupCrypto.decrypt(input, out, passphrase)
                    }
                }
                if (!decrypted) return ImportResult.WRONG_PASSPHRASE
                payload = plain
            }
            val isZip = java.io.RandomAccessFile(payload, "r").use { raf ->
                raf.read() == 'P'.code && raf.read() == 'K'.code
            }
            val jsonText = if (isZip) {
                extractBackupZip(payload, stagingDir)
            } else {
                if (payload.length() > BackupLimits.MAX_JSON_BYTES) null else payload.readText(Charsets.UTF_8)
            }
            if (jsonText == null) return ImportResult.INVALID
            val root = JSONObject(jsonText)
            if (root.optString("app") != "tolist") return ImportResult.INVALID
            if (root.optInt("version", 0) != 1) return ImportResult.INVALID

            // Validate everything first. The staged files plus the files
            // already on disk are what the restored data may reference.
            val existingNames = attachmentDir.listFiles()
                ?.filter { it.isFile }
                ?.map { it.name }
                ?.toSet()
                ?: emptySet()
            val availableNames = stagedAttachmentFiles(stagingDir).keys + existingNames
            val validated = validateBackup(root, availableNames) ?: return ImportResult.INVALID

            oldTasks = tasksOnce()
            val oldAttachmentPaths = db.attachmentDao().observeAll().first().map { it.path } +
                oldTasks.map { it.attachmentPath }

            // Copy the staged files in under free names before touching the
            // database. Nothing old is overwritten or deleted yet.
            val (mapping, moved) = moveStagedAttachments(stagingDir, attachmentDir)
            movedFiles = moved
            val prepared = validated.copy(
                attachments = validated.attachments.map { it.copy(path = remapAttachmentPath(it.path, mapping)) },
            )

            db.withTransaction {
                db.subTaskDao().deleteAll()
                db.taskCompletionDao().deleteAll()
                db.habitLogDao().deleteAll()
                db.taskDao().deleteAll()
                db.habitDao().deleteAll()
                db.noteDao().deleteAll()
                db.focusSessionDao().deleteAll()
                db.templateDao().deleteAll()
                db.routineItemDao().deleteAll()
                db.categoryDao().deleteAll()
                prepared.categories.forEach { db.categoryDao().insert(it) }
                prepared.habits.forEach { db.habitDao().insert(it) }
                prepared.tasks.forEach { db.taskDao().insert(it) }
                prepared.subtasks.forEach { db.subTaskDao().insert(it) }
                prepared.taskCompletions.forEach { db.taskCompletionDao().insert(it) }
                prepared.attachments.forEach { db.attachmentDao().insert(it) }
                prepared.habitLogs.forEach { db.habitLogDao().insert(it) }
                prepared.notes.forEach { db.noteDao().insert(it) }
                prepared.focusSessions.forEach { db.focusSessionDao().insert(it) }
                prepared.templates.forEach { db.templateDao().insert(it) }
                prepared.routineItems.forEach { db.routineItemDao().insert(it) }
            }
            committed = true

            // Routine items were just replaced, so their seeding flags no
            // longer describe what is stored.
            clearRoutineSeedFlags()

            // The database now holds the restored data. Remove what only the
            // old data used, then rebuild reminders and calendar entries.
            try {
                val keptNames = RestoreFiles.referencedNames(prepared.attachments.map { it.path })
                val keptPaths = prepared.attachments.mapNotNull { attachment ->
                    try {
                        File(attachment.path).canonicalPath
                    } catch (e: Exception) {
                        null
                    }
                }.toSet()
                oldAttachmentPaths.distinct().forEach { path ->
                    val canonical = try {
                        File(path).canonicalPath
                    } catch (e: Exception) {
                        null
                    }
                    if (canonical == null || canonical !in keptPaths) deleteAttachmentFile(path)
                }
                attachmentDir.listFiles()
                    ?.filter { it.isFile && it.name !in keptNames }
                    ?.forEach { deleteAttachmentFile(it.path) }
                oldTasks.forEach { task ->
                    ReminderScheduler.cancelTask(appContext, task.id)
                    NotifHelper.cancelTaskNotification(appContext, task.id)
                    if (task.calendarEventId > 0L) CalendarSync.delete(appContext, task.calendarEventId)
                }
                ReminderScheduler.cancelFocus(appContext)
                NotifHelper.cancelAll(appContext)
                db.taskDao().getOpenWithReminder().forEach { task ->
                    ReminderScheduler.scheduleTask(appContext, task)
                }
                refreshWidgets()
                tasksOnce().forEach { syncCalendarFor(it.id) }
            } catch (e: Exception) {
                // The restore itself succeeded. A cleanup miss only leaves an
                // orphan file or a stale system entry behind.
            }
            ImportResult.SUCCESS
        } catch (e: Exception) {
            if (!committed) {
                movedFiles.forEach { it.delete() }
                // Keep the reminders of the old data working.
                oldTasks.filter { !it.completed }.forEach { task ->
                    ReminderScheduler.scheduleTask(appContext, task)
                }
            }
            ImportResult.INVALID
        } finally {
            temp.delete()
            decryptedTemp?.delete()
            stagingDir.deleteRecursively()
        }
    }

    private fun validateBackup(root: JSONObject, availableAttachmentNames: Set<String>): PreparedBackup? {
        return try {
            fun requireDay(value: Long) {
                if (!BackupValidation.isValidDay(value)) throw IllegalArgumentException("date out of range")
            }
            // A category that is missing from the backup is not a reason to
            // reject the whole file: the task lands in the default category.
            fun mapCategoryRef(categoryId: Long, categoryIds: Set<Long>): Long =
                if (categoryId in categoryIds) categoryId else 0L

            val categoryIds = mutableSetOf<Long>()
            val categories = mutableListOf<CategoryEntity>()
            val categoriesJson = root.optJSONArray("categories") ?: JSONArray()
            for (i in 0 until categoriesJson.length()) {
                val item = categoriesJson.getJSONObject(i)
                val id = item.getLong("id")
                val name = item.getString("name")
                if (id <= 0L || name.isBlank() || !categoryIds.add(id)) throw IllegalArgumentException("category")
                categories.add(
                    CategoryEntity(
                        id = id,
                        name = name,
                        colorHex = item.getLong("colorHex"),
                        sortOrder = item.optInt("sortOrder"),
                    ),
                )
            }

            val habitIds = mutableSetOf<Long>()
            val habits = mutableListOf<HabitEntity>()
            val habitsJson = root.optJSONArray("habits") ?: JSONArray()
            for (i in 0 until habitsJson.length()) {
                val item = habitsJson.getJSONObject(i)
                val id = item.getLong("id")
                val target = item.getInt("targetPerWeek")
                if (id <= 0L || !habitIds.add(id) || target !in 1..7) throw IllegalArgumentException("habit")
                habits.add(
                    HabitEntity(
                        id = id,
                        name = item.getString("name"),
                        colorHex = item.getLong("colorHex"),
                        targetPerWeek = target,
                        createdAtEpochMs = item.optLong("createdAtEpochMs"),
                    ),
                )
            }

            val taskIds = mutableSetOf<Long>()
            val tasks = mutableListOf<TaskEntity>()
            val tasksJson = root.optJSONArray("tasks") ?: JSONArray()
            for (i in 0 until tasksJson.length()) {
                val item = tasksJson.getJSONObject(i)
                val id = item.getLong("id")
                val title = item.getString("title")
                val categoryId = item.getLong("categoryId")
                val priority = item.getInt("priority")
                val dateDay = item.getLong("dateEpochDay")
                val timeMinutes = item.getInt("timeMinutes")
                val deadlineDay = item.getLong("deadlineEpochDay")
                val reminder = item.getInt("reminderMinutesBefore")
                val repeatType = item.getString("repeatType")
                val interval = item.getInt("repeatInterval")
                val weekdays = item.getInt("repeatWeekdays")
                if (id <= 0L || !taskIds.add(id) || title.isBlank()) throw IllegalArgumentException("task id/title")
                if (!BackupValidation.isValidPriority(priority)) throw IllegalArgumentException("priority")
                requireDay(dateDay)
                if (!BackupValidation.isValidTime(timeMinutes)) throw IllegalArgumentException("time")
                if (deadlineDay != -1L) requireDay(deadlineDay)
                if (!BackupValidation.isValidReminder(reminder)) throw IllegalArgumentException("reminder")
                if (!BackupValidation.isValidRepeatType(repeatType)) throw IllegalArgumentException("repeat type")
                if (!BackupValidation.isValidRepeatInterval(interval)) throw IllegalArgumentException("interval")
                if (!BackupValidation.isValidWeekdays(weekdays)) throw IllegalArgumentException("weekdays")
                val anchor = item.optInt("repeatAnchorDay")
                tasks.add(
                    TaskEntity(
                        id = id,
                        title = title,
                        notes = item.optString("notes"),
                        categoryId = mapCategoryRef(categoryId, categoryIds),
                        priority = priority,
                        starred = item.optBoolean("starred"),
                        dateEpochDay = dateDay,
                        timeMinutes = timeMinutes,
                        deadlineEpochDay = deadlineDay,
                        reminderMinutesBefore = reminder,
                        repeatType = repeatType,
                        repeatInterval = interval,
                        repeatWeekdays = weekdays,
                        repeatAnchorDay = if (anchor in 1..31) anchor else 0,
                        completed = item.optBoolean("completed"),
                        completedAtEpochMs = item.optLong("completedAtEpochMs"),
                        createdAtEpochMs = item.optLong("createdAtEpochMs"),
                        updatedAtEpochMs = item.optLong("updatedAtEpochMs"),
                        sortOrder = item.optInt("sortOrder"),
                    ),
                )
            }

            val subtasks = mutableListOf<SubTaskEntity>()
            val subtasksJson = root.optJSONArray("subtasks") ?: JSONArray()
            for (i in 0 until subtasksJson.length()) {
                val item = subtasksJson.getJSONObject(i)
                val taskId = item.getLong("taskId")
                if (taskId !in taskIds) throw IllegalArgumentException("subtask parent")
                subtasks.add(
                    SubTaskEntity(
                        taskId = taskId,
                        title = item.getString("title"),
                        done = item.optBoolean("done"),
                        sortOrder = item.optInt("sortOrder"),
                    ),
                )
            }

            val taskCompletions = mutableListOf<TaskCompletionEntity>()
            val completionsJson = root.optJSONArray("taskCompletions") ?: JSONArray()
            for (i in 0 until completionsJson.length()) {
                val item = completionsJson.getJSONObject(i)
                val taskId = item.getLong("taskId")
                val day = item.getLong("dateEpochDay")
                if (taskId !in taskIds) throw IllegalArgumentException("completion parent")
                requireDay(day)
                taskCompletions.add(
                    TaskCompletionEntity(
                        taskId = taskId,
                        dateEpochDay = day,
                        completedAtEpochMs = item.optLong("completedAtEpochMs"),
                    ),
                )
            }

            val habitLogs = mutableListOf<HabitLogEntity>()
            val seenLogs = mutableSetOf<Pair<Long, Long>>()
            val habitLogsJson = root.optJSONArray("habitLogs") ?: JSONArray()
            for (i in 0 until habitLogsJson.length()) {
                val item = habitLogsJson.getJSONObject(i)
                val habitId = item.getLong("habitId")
                val day = item.getLong("dateEpochDay")
                if (habitId !in habitIds) throw IllegalArgumentException("log habit")
                requireDay(day)
                if (!seenLogs.add(habitId to day)) throw IllegalArgumentException("duplicate log")
                habitLogs.add(
                    HabitLogEntity(
                        habitId = habitId,
                        dateEpochDay = day,
                        done = item.optBoolean("done", true),
                    ),
                )
            }

            val noteIds = mutableSetOf<Long>()
            val notes = mutableListOf<NoteEntity>()
            val notesJson = root.optJSONArray("notes") ?: JSONArray()
            for (i in 0 until notesJson.length()) {
                val item = notesJson.getJSONObject(i)
                val id = item.getLong("id")
                if (id <= 0L || !noteIds.add(id)) throw IllegalArgumentException("note id")
                notes.add(
                    NoteEntity(
                        id = id,
                        title = item.getString("title"),
                        body = item.optString("body"),
                        pinned = item.optBoolean("pinned"),
                        colorHex = item.optLong("colorHex", 0xFFFFF3C4),
                        createdAtEpochMs = item.optLong("createdAtEpochMs"),
                        updatedAtEpochMs = item.optLong("updatedAtEpochMs"),
                    ),
                )
            }

            val focusSessions = mutableListOf<FocusSessionEntity>()
            val focusJson = root.optJSONArray("focusSessions") ?: JSONArray()
            for (i in 0 until focusJson.length()) {
                val item = focusJson.getJSONObject(i)
                val planned = item.getInt("plannedMinutes")
                val elapsed = item.getInt("elapsedSeconds")
                if (planned < 1 || elapsed < 0) throw IllegalArgumentException("focus session")
                focusSessions.add(
                    FocusSessionEntity(
                        label = item.optString("label"),
                        plannedMinutes = planned,
                        elapsedSeconds = elapsed,
                        startedAtEpochMs = item.optLong("startedAtEpochMs"),
                        finishedAtEpochMs = item.optLong("finishedAtEpochMs"),
                        completed = item.optBoolean("completed"),
                    ),
                )
            }

            val templateIds = mutableSetOf<Long>()
            val templates = mutableListOf<TemplateEntity>()
            val templatesJson = root.optJSONArray("templates") ?: JSONArray()
            for (i in 0 until templatesJson.length()) {
                val item = templatesJson.getJSONObject(i)
                val id = item.getLong("id")
                val priority = item.getInt("priority")
                val repeatType = item.getString("repeatType")
                val reminder = item.getInt("reminderMinutesBefore")
                val categoryId = item.getLong("categoryId")
                if (id <= 0L || !templateIds.add(id)) throw IllegalArgumentException("template id")
                if (!BackupValidation.isValidPriority(priority)) throw IllegalArgumentException("template priority")
                if (!BackupValidation.isValidRepeatType(repeatType)) throw IllegalArgumentException("template repeat")
                if (!BackupValidation.isValidReminder(reminder)) throw IllegalArgumentException("template reminder")
                templates.add(
                    TemplateEntity(
                        id = id,
                        title = item.getString("title"),
                        notes = item.optString("notes"),
                        categoryId = mapCategoryRef(categoryId, categoryIds),
                        priority = priority,
                        reminderMinutesBefore = reminder,
                        repeatType = repeatType,
                        repeatInterval = item.optInt("repeatInterval", 1),
                        repeatWeekdays = item.optInt("repeatWeekdays"),
                        subtaskTitles = item.optString("subtaskTitles"),
                    ),
                )
            }

            val routineItems = mutableListOf<RoutineItemEntity>()
            val seenRoutine = mutableSetOf<Triple<Long, String, String>>()
            val routineJson = root.optJSONArray("routineItems") ?: JSONArray()
            for (i in 0 until routineJson.length()) {
                val item = routineJson.getJSONObject(i)
                val day = item.getLong("dateEpochDay")
                val phase = item.getString("phase")
                val title = item.getString("title")
                if (phase !in BackupValidation.ROUTINE_PHASES) throw IllegalArgumentException("phase")
                requireDay(day)
                if (!seenRoutine.add(Triple(day, phase, title))) throw IllegalArgumentException("duplicate routine")
                routineItems.add(
                    RoutineItemEntity(
                        dateEpochDay = day,
                        phase = phase,
                        title = title,
                        done = item.optBoolean("done"),
                        sortOrder = item.optInt("sortOrder"),
                    ),
                )
            }

            val attachmentDir = File(appContext.filesDir, "attachments")
            val attachments = mutableListOf<TaskAttachmentEntity>()
            val attachmentsJson = root.optJSONArray("attachments") ?: JSONArray()
            for (i in 0 until attachmentsJson.length()) {
                val item = attachmentsJson.getJSONObject(i)
                val taskId = item.getLong("taskId")
                val path = item.getString("path")
                val kind = item.getString("kind")
                if (taskId !in taskIds) throw IllegalArgumentException("attachment parent")
                if (kind !in BackupValidation.ATTACHMENT_KINDS) throw IllegalArgumentException("attachment kind")
                if (!BackupValidation.isSafeAttachmentName(path)) throw IllegalArgumentException("attachment path")
                // A file is kept only when it exists on disk or was staged
                // from this backup. Everything else is dropped as before.
                if (path !in availableAttachmentNames) continue
                attachments.add(
                    TaskAttachmentEntity(
                        taskId = taskId,
                        path = File(attachmentDir, path).absolutePath,
                        kind = kind,
                        sortOrder = item.optInt("sortOrder"),
                    ),
                )
            }

            PreparedBackup(
                categories = categories,
                habits = habits,
                tasks = tasks,
                subtasks = subtasks,
                taskCompletions = taskCompletions,
                habitLogs = habitLogs,
                notes = notes,
                focusSessions = focusSessions,
                templates = templates,
                routineItems = routineItems,
                attachments = attachments,
            )
        } catch (e: Exception) {
            null
        }
    }


    fun database(): ToListDatabase = db

    fun appContext(): Context = appContext
}
