package com.tolist.app.data

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * The slice of [ToListRepository] the Today screen needs. It is an interface
 * so the Today ViewModel can run in plain JVM unit tests with fake flows,
 * while the app passes the real repository.
 */
interface TodayDataSource {
    val tasks: Flow<List<TaskEntity>>
    val categories: Flow<List<CategoryEntity>>
    val settings: Flow<AppSettings>

    suspend fun setTodaySort(value: String)
    suspend fun saveTask(
        task: TaskEntity,
        subtasks: List<SubTaskEntity>,
        attachments: List<Pair<String, String>>,
    ): Long
    fun subtasksOf(taskId: Long): Flow<List<SubTaskEntity>>
    suspend fun attachments(taskId: Long): List<TaskAttachmentEntity>
    suspend fun duplicateTask(
        task: TaskEntity,
        subtasks: List<SubTaskEntity>,
        attachments: List<Pair<String, String>>,
    ): Long
    suspend fun toggleStarred(id: Long)
    suspend fun moveTaskToDate(task: TaskEntity, date: LocalDate, moveSeries: Boolean)
    suspend fun renumberSortOrder(orderedIds: List<Long>)
    suspend fun deleteTasksForUndo(tasks: List<TaskEntity>): List<DeletedTask>
    suspend fun restoreDeletedTasks(deleted: List<DeletedTask>)
    suspend fun discardDeletedTasks(deleted: List<DeletedTask>)
    suspend fun deleteCompletedTasks()
}
