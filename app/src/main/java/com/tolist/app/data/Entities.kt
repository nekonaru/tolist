package com.tolist.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tasks",
    indices = [Index("dateEpochDay"), Index("completed"), Index("categoryId"), Index("completed", "dateEpochDay")],
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    val categoryId: Long = 0,
    val priority: Int = 1,
    val starred: Boolean = false,
    val dateEpochDay: Long,
    val timeMinutes: Int = -1,
    val deadlineEpochDay: Long = -1,
    val reminderMinutesBefore: Int = -1,
    val repeatType: String = "NONE",
    val repeatInterval: Int = 1,
    val repeatWeekdays: Int = 0,
    // Day of month the repeat series started on, so a monthly task on the
    // 31st stays on the 31st instead of drifting to 28 after February.
    // The default lets the 2 to 3 migration add the column in place.
    @ColumnInfo(defaultValue = "0")
    val repeatAnchorDay: Int = 0,
    val attachmentPath: String = "",
    val attachmentKind: String = "",
    val calendarEventId: Long = 0,
    val completed: Boolean = false,
    val completedAtEpochMs: Long = 0,
    val createdAtEpochMs: Long = 0,
    val updatedAtEpochMs: Long = 0,
    val sortOrder: Int = 0,
    // 0 while the task is live. Deleting a task only stamps this, so the row
    // and its attachment files stay until the Trash purge removes them.
    @ColumnInfo(defaultValue = "0")
    val deletedAtEpochMs: Long = 0,
)

@Entity(
    tableName = "subtasks",
    foreignKeys = [ForeignKey(entity = TaskEntity::class, parentColumns = arrayOf("id"), childColumns = arrayOf("taskId"), onDelete = ForeignKey.CASCADE)],
    indices = [Index("taskId")],
)
data class SubTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val title: String,
    val done: Boolean = false,
    val sortOrder: Int = 0,
)

@Entity(
    tableName = "attachments",
    foreignKeys = [ForeignKey(entity = TaskEntity::class, parentColumns = arrayOf("id"), childColumns = arrayOf("taskId"), onDelete = ForeignKey.CASCADE)],
    indices = [Index("taskId")],
)
data class TaskAttachmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val path: String,
    val kind: String,
    val sortOrder: Int = 0,
)

/**
 * One finished occurrence of a task. A repeating task advances instead of
 * staying completed, so this table is the only record that the occurrence
 * happened. [dateEpochDay] is the occurrence date, [completedAtEpochMs] the
 * moment it was checked off.
 */
@Entity(
    tableName = "task_completions",
    foreignKeys = [ForeignKey(entity = TaskEntity::class, parentColumns = arrayOf("id"), childColumns = arrayOf("taskId"), onDelete = ForeignKey.CASCADE)],
    indices = [Index("taskId"), Index("dateEpochDay")],
)
data class TaskCompletionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val dateEpochDay: Long,
    val completedAtEpochMs: Long = 0,
)

/**
 * One reminder of a task, [minutesBefore] the offset from its date and time.
 * A task can hold several, each with its own alarm, so the table is the
 * source of truth for scheduling while [TaskEntity.reminderMinutesBefore]
 * keeps the earliest one for older readers (the calendar alert and backups
 * in the old shape).
 */
@Entity(
    tableName = "task_reminders",
    foreignKeys = [ForeignKey(entity = TaskEntity::class, parentColumns = arrayOf("id"), childColumns = arrayOf("taskId"), onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = arrayOf("taskId", "minutesBefore"), unique = true)],
)
data class TaskReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val minutesBefore: Int,
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: Long,
    val sortOrder: Int = 0,
)

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: Long,
    val targetPerWeek: Int = 7,
    val createdAtEpochMs: Long = 0,
)

@Entity(
    tableName = "habit_logs",
    foreignKeys = [ForeignKey(entity = HabitEntity::class, parentColumns = arrayOf("id"), childColumns = arrayOf("habitId"), onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = arrayOf("habitId", "dateEpochDay"), unique = true)],
)
data class HabitLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val dateEpochDay: Long,
    val done: Boolean = true,
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String = "",
    val pinned: Boolean = false,
    val colorHex: Long = 0xFFFFF3C4,
    val createdAtEpochMs: Long = 0,
    val updatedAtEpochMs: Long = 0,
)

@Entity(tableName = "focus_sessions", indices = [Index(value = ["startedAtEpochMs"], unique = true)])
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val plannedMinutes: Int,
    val elapsedSeconds: Int,
    val startedAtEpochMs: Long,
    val finishedAtEpochMs: Long,
    val completed: Boolean,
)

@Entity(tableName = "templates")
data class TemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    val categoryId: Long = 0,
    val priority: Int = 1,
    val reminderMinutesBefore: Int = -1,
    val repeatType: String = "NONE",
    val repeatInterval: Int = 1,
    val repeatWeekdays: Int = 0,
    val subtaskTitles: String = "",
)

@Entity(
    tableName = "routine_items",
    indices = [Index(value = arrayOf("dateEpochDay", "phase", "title"), unique = true)],
)
data class RoutineItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateEpochDay: Long,
    val phase: String,
    val title: String,
    val done: Boolean = false,
    val sortOrder: Int = 0,
)
