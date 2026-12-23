package com.tolist.app.data

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * The slice of [ToListRepository] the Today screen needs. It is an interface
 * so the Today ViewModel can run in plain JVM unit tests with fake flows,
 * while the app passes the real repository. Every list is a database query
 * already filtered to what the screen shows, so the ViewModel never filters
 * the whole task table.
 */
interface TodayDataSource {
    val categories: Flow<List<CategoryEntity>>
    val settings: Flow<AppSettings>

    /** Rows dated [day], completed ones only when [includeCompleted]. */
    fun tasksOnDay(day: Long, includeCompleted: Boolean): Flow<List<TaskEntity>>

    /** Open rows dated before [day], the overdue list. */
    fun overdueTasks(day: Long): Flow<List<TaskEntity>>

    /** Open rows dated after [day], the upcoming list. */
    fun upcomingTasks(day: Long): Flow<List<TaskEntity>>

    /** The newest [limit] completed rows. */
    fun completedTasksPage(limit: Int): Flow<List<TaskEntity>>

    fun starredTasks(): Flow<List<TaskEntity>>

    fun tasksByCategory(categoryId: Long): Flow<List<TaskEntity>>

    /** Rows whose title or notes contain [query]. */
    fun matchingTasks(query: String): Flow<List<TaskEntity>>

    /** Open rows dated up to and including [day]. */
    fun openCountUpTo(day: Long): Flow<Int>

    /** Completed rows dated [day]. */
    fun completedCountOn(day: Long): Flow<Int>

    suspend fun setTodaySort(value: String)
    suspend fun saveTask(
        task: TaskEntity,
        subtasks: List<SubTaskEntity>,
        attachments: List<Pair<String, String>>,
        reminders: List<Int>,
    ): Long
    fun subtasksOf(taskId: Long): Flow<List<SubTaskEntity>>
    suspend fun attachments(taskId: Long): List<TaskAttachmentEntity>

    /** The reminder offsets of a task, in slot order. */
    suspend fun reminders(taskId: Long): List<Int>

    suspend fun duplicateTask(
        task: TaskEntity,
        subtasks: List<SubTaskEntity>,
        attachments: List<Pair<String, String>>,
        reminders: List<Int>,
    ): Long
    suspend fun toggleStarred(id: Long)
    suspend fun moveTaskToDate(task: TaskEntity, date: LocalDate, moveSeries: Boolean)
    suspend fun renumberSortOrder(orderedIds: List<Long>)
    suspend fun deleteTasksForUndo(tasks: List<TaskEntity>): List<DeletedTask>
    suspend fun restoreDeletedTasks(deleted: List<DeletedTask>)
    suspend fun discardDeletedTasks(deleted: List<DeletedTask>)
    suspend fun deleteCompletedTasks()
}
