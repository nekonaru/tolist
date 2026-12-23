package com.tolist.app.data

import kotlinx.coroutines.flow.Flow

/**
 * The slice of [ToListRepository] the task editor needs. It is an interface
 * so the editor ViewModel can run in plain JVM unit tests with fake flows,
 * while the app passes the real repository.
 */
interface EditorDataSource {
    val categories: Flow<List<CategoryEntity>>

    fun subtasksOf(taskId: Long): Flow<List<SubTaskEntity>>
    fun completionsOf(taskId: Long): Flow<List<TaskCompletionEntity>>

    suspend fun getTask(id: Long): TaskEntity?
    suspend fun attachments(taskId: Long): List<TaskAttachmentEntity>
    suspend fun saveTask(
        task: TaskEntity,
        subtasks: List<SubTaskEntity>,
        attachments: List<Pair<String, String>>,
    ): Long
    suspend fun duplicateTask(
        task: TaskEntity,
        subtasks: List<SubTaskEntity>,
        attachments: List<Pair<String, String>>,
    ): Long
    suspend fun deleteTask(task: TaskEntity)
}
