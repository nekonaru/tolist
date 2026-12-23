package com.tolist.app.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.time.LocalDate

/**
 * The app's single repository entry point, kept as a thin facade over the
 * domain repositories so every call site keeps one stable type. It owns no
 * logic of its own: each member delegates to the repository that owns the
 * domain, and [RepositoryProvider] is still the one place it is constructed.
 */
class ToListRepository(context: Context) : TodayDataSource, EditorDataSource {
    private val core = RepositoryCore(context)
    private val taskRepo = TaskRepository(core)
    private val habitRepo = HabitRepository(core.db)
    private val noteRepo = NoteRepository(core.db)
    private val focusRepo = FocusRepository(core.db)
    private val backupRepo = BackupRepository(core)
    private val routineRepo = RoutineRepository(core)
    private val maintenance = MaintenanceRepository(core)

    val prefs get() = core.prefs
    /** The persisted focus timer, shared by the screen and the end alarm. */
    val focus = FocusSessionController(core.appContext)
    val appScope: CoroutineScope get() = core.appScope

    override val settings: Flow<AppSettings> get() = core.prefs.settings
    val tasks: Flow<List<TaskEntity>> get() = taskRepo.tasks
    /** Deleted tasks waiting in the Trash, newest first. */
    val trashedTasks: Flow<List<TaskEntity>> get() = taskRepo.trashedTasks
    override val categories: Flow<List<CategoryEntity>> get() = taskRepo.categories
    val habits: Flow<List<HabitEntity>> get() = habitRepo.habits
    val habitLogs: Flow<List<HabitLogEntity>> get() = habitRepo.habitLogs
    val notes: Flow<List<NoteEntity>> get() = noteRepo.notes
    val focusSessions: Flow<List<FocusSessionEntity>> get() = focusRepo.focusSessions
    val templates: Flow<List<TemplateEntity>> get() = taskRepo.templates
    val galleryAttachments: Flow<List<TaskAttachmentEntity>> get() = taskRepo.galleryAttachments
    val taskCompletions: Flow<List<TaskCompletionEntity>> get() = taskRepo.taskCompletions

    /** Completion history inside one window, for the statistics screen. */
    fun taskCompletionsBetween(fromMs: Long, toMs: Long): Flow<List<TaskCompletionEntity>> =
        taskRepo.completionsBetween(fromMs, toMs)

    /** Focus sessions finished inside one window, for the statistics screen. */
    fun focusSessionsBetween(fromMs: Long, toMs: Long): Flow<List<FocusSessionEntity>> =
        focusRepo.sessionsBetween(fromMs, toMs)

    fun attachmentsOf(taskId: Long): Flow<List<TaskAttachmentEntity>> = taskRepo.attachmentsOf(taskId)

    /** Finished occurrences of [taskId], newest first. */
    override fun completionsOf(taskId: Long): Flow<List<TaskCompletionEntity>> = taskRepo.completionsOf(taskId)

    override suspend fun attachments(taskId: Long): List<TaskAttachmentEntity> = taskRepo.attachments(taskId)

    fun tasksByDate(day: Long): Flow<List<TaskEntity>> = taskRepo.tasksByDate(day)
    fun upcoming(fromDay: Long): Flow<List<TaskEntity>> = taskRepo.upcoming(fromDay)
    fun completedTasks(): Flow<List<TaskEntity>> = taskRepo.completedTasks()
    override fun starredTasks(): Flow<List<TaskEntity>> = taskRepo.starredTasks()
    override fun tasksByCategory(categoryId: Long): Flow<List<TaskEntity>> = taskRepo.tasksByCategory(categoryId)
    fun searchTasks(query: String): Flow<List<TaskEntity>> = taskRepo.searchTasks(query)

    // The Today screen's slices, each filtered by the database.

    override fun tasksOnDay(day: Long, includeCompleted: Boolean): Flow<List<TaskEntity>> =
        taskRepo.tasksOnDay(day, includeCompleted)

    override fun overdueTasks(day: Long): Flow<List<TaskEntity>> = taskRepo.overdueTasks(day)

    override fun upcomingTasks(day: Long): Flow<List<TaskEntity>> = taskRepo.upcomingTasks(day)

    override fun completedTasksPage(limit: Int): Flow<List<TaskEntity>> = taskRepo.completedTasksPage(limit)

    override fun matchingTasks(query: String): Flow<List<TaskEntity>> = taskRepo.matchingTasks(query)

    override fun openCountUpTo(day: Long): Flow<Int> = taskRepo.openCountUpTo(day)

    override fun completedCountOn(day: Long): Flow<Int> = taskRepo.completedCountOn(day)
    fun taskById(id: Long): Flow<TaskEntity?> = taskRepo.taskById(id)
    override fun subtasksOf(taskId: Long): Flow<List<SubTaskEntity>> = taskRepo.subtasksOf(taskId)
    fun noteById(id: Long): Flow<NoteEntity?> = noteRepo.noteById(id)
    fun routineFor(day: Long): Flow<List<RoutineItemEntity>> = routineRepo.routineFor(day)

    override suspend fun getTask(id: Long): TaskEntity? = taskRepo.getTask(id)

    override suspend fun setTodaySort(value: String) {
        taskRepo.setTodaySort(value)
    }

    suspend fun openTasksOnce(): List<TaskEntity> = core.openTasksOnce()

    suspend fun backfillCalendarEvents() {
        taskRepo.backfillCalendarEvents()
    }

    suspend fun removeAllCalendarEvents() {
        taskRepo.removeAllCalendarEvents()
    }

    suspend fun initSeed() {
        maintenance.initSeed()
    }

    suspend fun cleanupOrphanedAttachments() {
        taskRepo.cleanupOrphanedAttachments()
    }

    override suspend fun saveTask(
        task: TaskEntity,
        subtasks: List<SubTaskEntity>,
        attachments: List<Pair<String, String>>,
        reminders: List<Int>,
    ): Long = taskRepo.saveTask(task, subtasks, attachments, reminders)

    suspend fun saveTaskOnly(task: TaskEntity): Long = taskRepo.saveTaskOnly(task)

    override suspend fun reminders(taskId: Long): List<Int> = taskRepo.reminders(taskId)

    /** Every task's reminder offsets, keyed by task, for the boot reschedule. */
    suspend fun remindersByTask(): Map<Long, List<Int>> = core.remindersByTask()

    override suspend fun duplicateTask(
        task: TaskEntity,
        subtasks: List<SubTaskEntity>,
        attachments: List<Pair<String, String>>,
        reminders: List<Int>,
    ): Long = taskRepo.duplicateTask(task, subtasks, attachments, reminders)

    override suspend fun moveTaskToDate(task: TaskEntity, date: LocalDate, moveSeries: Boolean) {
        taskRepo.moveTaskToDate(task, date, moveSeries)
    }

    suspend fun setTaskCompleted(task: TaskEntity, completed: Boolean): TaskRepository.CompletedTask? =
        taskRepo.setTaskCompleted(task, completed)

    suspend fun undoCompletion(snapshots: List<TaskRepository.CompletedTask>) {
        taskRepo.undoCompletion(snapshots)
    }

    override suspend fun toggleStarred(id: Long) {
        taskRepo.toggleStarred(id)
    }

    override suspend fun deleteTask(task: TaskEntity) {
        taskRepo.deleteTask(task)
    }

    suspend fun bulkComplete(tasks: List<TaskEntity>): List<TaskRepository.CompletedTask> =
        taskRepo.bulkComplete(tasks)

    override suspend fun deleteTasksForUndo(tasks: List<TaskEntity>): List<DeletedTask> =
        taskRepo.deleteTasksForUndo(tasks)

    override suspend fun restoreDeletedTasks(deleted: List<DeletedTask>) {
        taskRepo.restoreDeletedTasks(deleted)
    }

    override suspend fun discardDeletedTasks(deleted: List<DeletedTask>) {
        taskRepo.discardDeletedTasks(deleted)
    }

    /** Puts a trashed task back and schedules its reminder again. */
    suspend fun restoreTask(task: TaskEntity) {
        taskRepo.restoreTask(task)
    }

    /** Removes one trashed task for good, with its attachment files. */
    suspend fun deleteTaskForever(task: TaskEntity) {
        taskRepo.deleteTaskForever(task)
    }

    /** Drops trashed rows older than the retention window. Runs at app start. */
    suspend fun purgeExpiredTrash() {
        taskRepo.purgeExpiredTrash()
    }

    /** Writes a manual order to sortOrder, used after a drag or a move action. */
    override suspend fun renumberSortOrder(orderedIds: List<Long>) {
        taskRepo.renumberSortOrder(orderedIds)
    }

    override suspend fun deleteCompletedTasks() {
        taskRepo.deleteCompletedTasks()
    }

    suspend fun saveCategory(category: CategoryEntity): Long = taskRepo.saveCategory(category)

    suspend fun deleteCategory(category: CategoryEntity) {
        taskRepo.deleteCategory(category)
    }

    suspend fun saveHabit(habit: HabitEntity): Long = habitRepo.saveHabit(habit)

    suspend fun deleteHabit(habit: HabitEntity) {
        habitRepo.deleteHabit(habit)
    }

    suspend fun toggleHabitDay(habitId: Long, day: Long) {
        habitRepo.toggleHabitDay(habitId, day)
    }

    suspend fun habitLogsFor(habitId: Long): List<HabitLogEntity> = habitRepo.habitLogsFor(habitId)

    suspend fun toggleSubtask(sub: SubTaskEntity) {
        taskRepo.toggleSubtask(sub)
    }

    suspend fun saveNote(note: NoteEntity): Long = noteRepo.saveNote(note)

    suspend fun deleteNote(id: Long) {
        noteRepo.deleteNote(id)
    }

    suspend fun insertFocusSessionOnce(
        startedAtEpochMs: Long,
        label: String,
        plannedMinutes: Int,
        elapsedSeconds: Int,
        finishedAtEpochMs: Long,
        completed: Boolean,
    ): Boolean = focusRepo.insertFocusSessionOnce(
        startedAtEpochMs,
        label,
        plannedMinutes,
        elapsedSeconds,
        finishedAtEpochMs,
        completed,
    )

    suspend fun cleanupBackupCache() {
        backupRepo.cleanupBackupCache()
    }

    suspend fun deleteFocusSession(id: Long) {
        focusRepo.deleteFocusSession(id)
    }

    suspend fun saveTemplate(template: TemplateEntity): Long = taskRepo.saveTemplate(template)

    suspend fun deleteTemplate(id: Long) {
        taskRepo.deleteTemplate(id)
    }

    suspend fun taskFromTemplate(template: TemplateEntity, date: LocalDate): Long =
        taskRepo.taskFromTemplate(template, date)

    suspend fun ensureRoutineFor(day: LocalDate) {
        routineRepo.ensureRoutineFor(day)
    }

    suspend fun addRoutineItem(day: LocalDate, phase: String, title: String) {
        routineRepo.addRoutineItem(day, phase, title)
    }

    suspend fun setRoutineDone(item: RoutineItemEntity, done: Boolean) {
        routineRepo.setRoutineDone(item, done)
    }

    suspend fun deleteRoutineItem(item: RoutineItemEntity) {
        routineRepo.deleteRoutineItem(item)
    }

    suspend fun clearAllData() {
        maintenance.clearAllData()
    }

    suspend fun exportBackupFile(): File = backupRepo.exportBackupFile()

    /**
     * Exports the backup and, when [passphrase] is not empty, encrypts it into
     * a .tlst file. The passphrase array is wiped before this returns.
     */
    suspend fun exportBackupFile(passphrase: CharArray?): File = backupRepo.exportBackupFile(passphrase)

    suspend fun importBackup(uri: Uri): Boolean = backupRepo.importBackup(uri)

    /**
     * Imports a backup, decrypting it first when [passphrase] is not empty.
     * The passphrase array is wiped before this returns.
     */
    suspend fun importBackup(uri: Uri, passphrase: CharArray?): ImportResult =
        backupRepo.importBackup(uri, passphrase)

    /** True when [uri] starts with the encrypted backup header. Reads only a few bytes. */
    suspend fun isEncryptedBackup(uri: Uri): Boolean = backupRepo.isEncryptedBackup(uri)

    fun database(): ToListDatabase = core.db

    fun appContext(): Context = core.appContext
}
