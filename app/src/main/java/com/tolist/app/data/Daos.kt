package com.tolist.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    /**
     * Every row, trashed ones included. Only the backup, the wipe and the
     * attachment cleanup use it: a screen lists live tasks through the
     * queries below, which all skip the Trash.
     */
    @Query("SELECT * FROM tasks ORDER BY dateEpochDay ASC, timeMinutes ASC, sortOrder ASC, id ASC")
    fun observeAllIncludingTrashed(): Flow<List<TaskEntity>>

    @Query(
        "SELECT * FROM tasks WHERE deletedAtEpochMs = 0 " +
            "ORDER BY dateEpochDay ASC, timeMinutes ASC, sortOrder ASC, id ASC",
    )
    fun observeAll(): Flow<List<TaskEntity>>

    @Query(
        "SELECT * FROM tasks WHERE deletedAtEpochMs = 0 AND dateEpochDay = :day " +
            "ORDER BY timeMinutes ASC, sortOrder ASC, id ASC",
    )
    fun observeByDate(day: Long): Flow<List<TaskEntity>>

    /**
     * The Today list for [day]: completed rows only when [includeCompleted],
     * already in the base order the screen's comparators expect.
     */
    @Query(
        "SELECT * FROM tasks WHERE deletedAtEpochMs = 0 AND dateEpochDay = :day " +
            "AND (:includeCompleted = 1 OR completed = 0) " +
            "ORDER BY completed ASC, timeMinutes ASC, sortOrder ASC, id ASC",
    )
    fun observeDay(day: Long, includeCompleted: Boolean): Flow<List<TaskEntity>>

    /** Open tasks before [day], the overdue list. */
    @Query(
        "SELECT * FROM tasks WHERE deletedAtEpochMs = 0 AND completed = 0 AND dateEpochDay < :day " +
            "ORDER BY dateEpochDay ASC, timeMinutes ASC, sortOrder ASC, id ASC",
    )
    fun observeOverdue(day: Long): Flow<List<TaskEntity>>

    /** Open tasks after [day], the upcoming list. */
    @Query(
        "SELECT * FROM tasks WHERE deletedAtEpochMs = 0 AND completed = 0 AND dateEpochDay > :day " +
            "ORDER BY dateEpochDay ASC, timeMinutes ASC, sortOrder ASC, id ASC",
    )
    fun observeOpenAfter(day: Long): Flow<List<TaskEntity>>

    /**
     * The newest [limit] completed tasks. The limit grows by a page instead of
     * using an offset, so a task completed meanwhile never shifts a row out of
     * the list the user already sees.
     */
    @Query(
        "SELECT * FROM tasks WHERE deletedAtEpochMs = 0 AND completed = 1 " +
            "ORDER BY completedAtEpochMs DESC, dateEpochDay ASC, timeMinutes ASC, sortOrder ASC, id ASC LIMIT :limit",
    )
    fun observeCompletedPage(limit: Int): Flow<List<TaskEntity>>

    @Query(
        "SELECT * FROM tasks WHERE deletedAtEpochMs = 0 AND completed = 0 AND dateEpochDay >= :fromDay " +
            "ORDER BY dateEpochDay ASC, timeMinutes ASC, id ASC",
    )
    fun observeUpcoming(fromDay: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE deletedAtEpochMs = 0 AND completed = 1 ORDER BY completedAtEpochMs DESC")
    fun observeCompleted(): Flow<List<TaskEntity>>

    @Query(
        "SELECT * FROM tasks WHERE deletedAtEpochMs = 0 AND starred = 1 " +
            "ORDER BY dateEpochDay ASC, timeMinutes ASC, sortOrder ASC, id ASC",
    )
    fun observeStarred(): Flow<List<TaskEntity>>

    @Query(
        "SELECT * FROM tasks WHERE deletedAtEpochMs = 0 AND categoryId = :categoryId " +
            "ORDER BY dateEpochDay ASC, timeMinutes ASC, sortOrder ASC, id ASC",
    )
    fun observeByCategory(categoryId: Long): Flow<List<TaskEntity>>

    /** Tasks whose title or notes contain [query], for the Today search. */
    @Query(
        "SELECT * FROM tasks WHERE deletedAtEpochMs = 0 AND " +
            "(title LIKE '%' || :query || '%' OR notes LIKE '%' || :query || '%') " +
            "ORDER BY dateEpochDay ASC, timeMinutes ASC, sortOrder ASC, id ASC",
    )
    fun observeMatching(query: String): Flow<List<TaskEntity>>

    @Query(
        "SELECT * FROM tasks WHERE deletedAtEpochMs = 0 AND " +
            "(title LIKE '%' || :query || '%' OR notes LIKE '%' || :query || '%' " +
            "OR EXISTS (SELECT 1 FROM subtasks s WHERE s.taskId = tasks.id AND s.title LIKE '%' || :query || '%')) " +
            "ORDER BY dateEpochDay ASC, id ASC",
    )
    fun search(query: String): Flow<List<TaskEntity>>

    /** Trashed rows, newest deletion first, for the Trash screen. */
    @Query("SELECT * FROM tasks WHERE deletedAtEpochMs > 0 ORDER BY deletedAtEpochMs DESC, id DESC")
    fun observeTrashed(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE deletedAtEpochMs > 0 AND deletedAtEpochMs <= :cutoffEpochMs")
    suspend fun getTrashedBefore(cutoffEpochMs: Long): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id")
    fun observeById(id: Long): Flow<TaskEntity?>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun getById(id: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE deletedAtEpochMs = 0 AND completed = 0")
    suspend fun getOpen(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE deletedAtEpochMs = 0 AND completed = 1")
    suspend fun getCompleted(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE deletedAtEpochMs = 0 AND calendarEventId > 0")
    suspend fun getWithCalendarEvent(): List<TaskEntity>

    @Query("SELECT COUNT(*) FROM tasks WHERE deletedAtEpochMs = 0 AND completed = 0 AND dateEpochDay <= :day")
    fun observeOpenCountUpTo(day: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM tasks WHERE deletedAtEpochMs = 0 AND completed = 1 AND dateEpochDay = :day")
    fun observeCompletedCountOn(day: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: TaskEntity): Long

    @Update
    suspend fun update(task: TaskEntity)

    @Query("UPDATE tasks SET completed = :completed, completedAtEpochMs = :at WHERE id = :id")
    suspend fun setCompleted(id: Long, completed: Boolean, at: Long)

    @Query("UPDATE tasks SET starred = 1 - starred WHERE id = :id")
    suspend fun toggleStarred(id: Long)

    @Query("UPDATE tasks SET sortOrder = :order WHERE id = :id")
    suspend fun setSortOrder(id: Long, order: Int)

    @Query("UPDATE tasks SET categoryId = 0 WHERE categoryId = :categoryId")
    suspend fun clearCategory(categoryId: Long)

    @Query("UPDATE tasks SET calendarEventId = :eventId WHERE id = :id")
    suspend fun setCalendarEventId(id: Long, eventId: Long)

    /** Moves rows to the Trash and drops their calendar entry in one write. */
    @Query("UPDATE tasks SET deletedAtEpochMs = :at, calendarEventId = 0 WHERE id IN (:ids)")
    suspend fun trashByIds(ids: List<Long>, at: Long)

    @Query("UPDATE tasks SET deletedAtEpochMs = 0 WHERE id IN (:ids)")
    suspend fun restoreByIds(ids: List<Long>)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM tasks WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("UPDATE tasks SET completed = 1, completedAtEpochMs = :at WHERE id IN (:ids)")
    suspend fun completeByIds(ids: List<Long>, at: Long)

    @Query("DELETE FROM tasks WHERE deletedAtEpochMs = 0 AND completed = 1")
    suspend fun deleteCompleted()

    @Query("SELECT COUNT(*) FROM tasks WHERE attachmentPath = :path")
    suspend fun countByAttachmentPath(path: String): Int

    @Query("DELETE FROM tasks")
    suspend fun deleteAll()
}

@Dao
interface SubTaskDao {
    @Query("SELECT * FROM subtasks WHERE taskId = :taskId ORDER BY sortOrder ASC, id ASC")
    fun observeByTask(taskId: Long): Flow<List<SubTaskEntity>>

    @Query("SELECT * FROM subtasks WHERE taskId = :taskId ORDER BY sortOrder ASC, id ASC")
    suspend fun getByTask(taskId: Long): List<SubTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(subTask: SubTaskEntity): Long

    @Update
    suspend fun update(subTask: SubTaskEntity)

    @Query("DELETE FROM subtasks WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM subtasks WHERE taskId = :taskId")
    suspend fun deleteByTask(taskId: Long)

    @Query("DELETE FROM subtasks")
    suspend fun deleteAll()
}

@Dao
interface AttachmentDao {
    @Query("SELECT * FROM attachments WHERE taskId = :taskId ORDER BY sortOrder ASC, id ASC")
    fun observeByTask(taskId: Long): Flow<List<TaskAttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE taskId = :taskId ORDER BY sortOrder ASC, id ASC")
    suspend fun getByTask(taskId: Long): List<TaskAttachmentEntity>

    @Query(
        "SELECT attachments.* FROM attachments INNER JOIN tasks ON tasks.id = attachments.taskId " +
            "WHERE tasks.deletedAtEpochMs = 0 ORDER BY attachments.id DESC",
    )
    fun observeAllWithTask(): Flow<List<TaskAttachmentEntity>>

    @Query("SELECT * FROM attachments")
    fun observeAll(): Flow<List<TaskAttachmentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(attachment: TaskAttachmentEntity): Long

    @Query("DELETE FROM attachments WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM attachments WHERE taskId = :taskId")
    suspend fun deleteByTask(taskId: Long)

    @Query("SELECT COUNT(*) FROM attachments WHERE path = :path")
    suspend fun countByPath(path: String): Int

    @Query("DELETE FROM attachments")
    suspend fun deleteAll()
}

@Dao
interface TaskCompletionDao {
    @Query("SELECT * FROM task_completions ORDER BY dateEpochDay ASC, id ASC")
    fun observeAll(): Flow<List<TaskCompletionEntity>>

    @Query("SELECT * FROM task_completions WHERE taskId = :taskId ORDER BY dateEpochDay DESC, id DESC")
    fun observeByTask(taskId: Long): Flow<List<TaskCompletionEntity>>

    @Query("SELECT * FROM task_completions WHERE taskId = :taskId ORDER BY dateEpochDay ASC, id ASC")
    suspend fun getByTask(taskId: Long): List<TaskCompletionEntity>

    /** Completions checked off between the two moments, for the statistics window. */
    @Query(
        "SELECT * FROM task_completions WHERE completedAtEpochMs BETWEEN :fromMs AND :toMs " +
            "ORDER BY completedAtEpochMs ASC",
    )
    fun observeBetween(fromMs: Long, toMs: Long): Flow<List<TaskCompletionEntity>>

    @Query("SELECT COUNT(*) FROM task_completions WHERE taskId = :taskId AND dateEpochDay = :day")
    suspend fun countFor(taskId: Long, day: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(completion: TaskCompletionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(completions: List<TaskCompletionEntity>)

    @Query(
        "DELETE FROM task_completions WHERE id = " +
            "(SELECT id FROM task_completions WHERE taskId = :taskId ORDER BY completedAtEpochMs DESC, id DESC LIMIT 1)",
    )
    suspend fun deleteLatestForTask(taskId: Long)

    @Query("DELETE FROM task_completions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM task_completions WHERE taskId = :taskId")
    suspend fun deleteByTask(taskId: Long)

    @Query("DELETE FROM task_completions")
    suspend fun deleteAll()
}

@Dao
interface TaskReminderDao {
    @Query("SELECT * FROM task_reminders ORDER BY taskId ASC, minutesBefore ASC")
    fun observeAll(): Flow<List<TaskReminderEntity>>

    @Query("SELECT * FROM task_reminders ORDER BY taskId ASC, minutesBefore ASC")
    suspend fun getAll(): List<TaskReminderEntity>

    @Query("SELECT * FROM task_reminders WHERE taskId = :taskId ORDER BY minutesBefore ASC")
    suspend fun getByTask(taskId: Long): List<TaskReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reminder: TaskReminderEntity): Long

    @Query("DELETE FROM task_reminders WHERE taskId = :taskId")
    suspend fun deleteByTask(taskId: Long)

    @Query("DELETE FROM task_reminders")
    suspend fun deleteAll()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: Long): CategoryEntity?

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CategoryEntity): Long

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits ORDER BY createdAtEpochMs ASC, id ASC")
    fun observeAll(): Flow<List<HabitEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(habit: HabitEntity): Long

    @Update
    suspend fun update(habit: HabitEntity)

    @Query("DELETE FROM habits WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM habits")
    suspend fun deleteAll()
}

@Dao
interface HabitLogDao {
    @Query("SELECT * FROM habit_logs ORDER BY dateEpochDay ASC")
    fun observeAll(): Flow<List<HabitLogEntity>>

    @Query("SELECT * FROM habit_logs WHERE habitId = :habitId ORDER BY dateEpochDay ASC")
    suspend fun getByHabit(habitId: Long): List<HabitLogEntity>

    @Query("SELECT * FROM habit_logs WHERE habitId = :habitId AND dateEpochDay = :day")
    suspend fun getOnDay(habitId: Long, day: Long): HabitLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: HabitLogEntity): Long

    @Query("DELETE FROM habit_logs WHERE habitId = :habitId AND dateEpochDay = :day")
    suspend fun deleteOnDay(habitId: Long, day: Long)

    @Query("DELETE FROM habit_logs")
    suspend fun deleteAll()
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY pinned DESC, updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id")
    fun observeById(id: Long): Flow<NoteEntity?>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun getById(id: Long): NoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: NoteEntity): Long

    @Update
    suspend fun update(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM notes")
    suspend fun deleteAll()
}

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions ORDER BY finishedAtEpochMs DESC LIMIT 50")
    fun observeRecent(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions ORDER BY finishedAtEpochMs DESC")
    fun observeAllSessions(): Flow<List<FocusSessionEntity>>

    /** Sessions finished between the two moments, for the statistics window. */
    @Query(
        "SELECT * FROM focus_sessions WHERE finishedAtEpochMs BETWEEN :fromMs AND :toMs " +
            "ORDER BY finishedAtEpochMs ASC",
    )
    fun observeBetween(fromMs: Long, toMs: Long): Flow<List<FocusSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOnce(session: FocusSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: FocusSessionEntity): Long

    @Query("DELETE FROM focus_sessions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM focus_sessions")
    suspend fun deleteAll()
}

@Dao
interface TemplateDao {
    @Query("SELECT * FROM templates ORDER BY id ASC")
    fun observeAll(): Flow<List<TemplateEntity>>

    @Query("SELECT * FROM templates WHERE id = :id")
    suspend fun getById(id: Long): TemplateEntity?

    @Query("SELECT COUNT(*) FROM templates")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(template: TemplateEntity): Long

    @Update
    suspend fun update(template: TemplateEntity)

    @Query("UPDATE templates SET categoryId = 0 WHERE categoryId = :categoryId")
    suspend fun clearCategory(categoryId: Long)

    @Query("DELETE FROM templates WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM templates")
    suspend fun deleteAll()
}

@Dao
interface RoutineItemDao {
    @Query("SELECT * FROM routine_items ORDER BY dateEpochDay ASC, phase ASC, sortOrder ASC")
    fun observeAll(): Flow<List<RoutineItemEntity>>

    @Query("SELECT * FROM routine_items WHERE dateEpochDay = :day ORDER BY phase ASC, sortOrder ASC, id ASC")
    fun observeByDate(day: Long): Flow<List<RoutineItemEntity>>

    @Query("SELECT * FROM routine_items WHERE dateEpochDay = :day ORDER BY phase ASC, sortOrder ASC, id ASC")
    suspend fun getByDate(day: Long): List<RoutineItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: RoutineItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<RoutineItemEntity>)

    @Update
    suspend fun update(item: RoutineItemEntity)

    @Query("DELETE FROM routine_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM routine_items")
    suspend fun deleteAll()
}
