package com.tolist.app.data

import android.content.Context
import com.tolist.app.domain.RepeatLogic
import com.tolist.app.reminder.NotifHelper
import com.tolist.app.reminder.ReminderScheduler
import com.tolist.app.widget.WidgetUpdater
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.Locale

class ToListRepository(context: Context) {
    private val appContext = context.applicationContext
    private val db = ToListDatabase.get(appContext)
    val prefs = PreferencesRepository(appContext)

    val settings: Flow<AppSettings> = prefs.settings
    val tasks: Flow<List<TaskEntity>> = db.taskDao().observeAll()
    val categories: Flow<List<CategoryEntity>> = db.categoryDao().observeAll()
    val habits: Flow<List<HabitEntity>> = db.habitDao().observeAll()
    val habitLogs: Flow<List<HabitLogEntity>> = db.habitLogDao().observeAll()
    val notes: Flow<List<NoteEntity>> = db.noteDao().observeAll()
    val focusSessions: Flow<List<FocusSessionEntity>> = db.focusSessionDao().observeRecent()
    val templates: Flow<List<TemplateEntity>> = db.templateDao().observeAll()

    fun tasksByDate(day: Long): Flow<List<TaskEntity>> = db.taskDao().observeByDate(day)
    fun upcoming(fromDay: Long): Flow<List<TaskEntity>> = db.taskDao().observeUpcoming(fromDay)
    fun completedTasks(): Flow<List<TaskEntity>> = db.taskDao().observeCompleted()
    fun starredTasks(): Flow<List<TaskEntity>> = db.taskDao().observeStarred()
    fun tasksByCategory(categoryId: Long): Flow<List<TaskEntity>> = db.taskDao().observeByCategory(categoryId)
    fun searchTasks(query: String): Flow<List<TaskEntity>> = db.taskDao().search(query)
    fun taskById(id: Long): Flow<TaskEntity?> = db.taskDao().observeById(id)
    fun subtasksOf(taskId: Long): Flow<List<SubTaskEntity>> = db.subTaskDao().observeByTask(taskId)
    fun noteById(id: Long): Flow<NoteEntity?> = db.noteDao().observeById(id)
    fun routineFor(day: Long): Flow<List<RoutineItemEntity>> = db.routineItemDao().observeByDate(day)

    suspend fun getTask(id: Long): TaskEntity? = db.taskDao().getById(id)

    private suspend fun tasksOnce(): List<TaskEntity> = db.taskDao().observeAll().first()

    private suspend fun refreshWidgets() {
        val all = tasksOnce()
        WidgetUpdater.refreshFromTasks(appContext, all)
        WidgetUpdater.updateAll(appContext)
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
        val indonesian = Locale.getDefault().language in listOf("id", "in")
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
    }

    suspend fun saveTask(task: TaskEntity, subtasks: List<SubTaskEntity>): Long {
        val now = System.currentTimeMillis()
        val stamped = task.copy(
            createdAtEpochMs = if (task.id == 0L) now else task.createdAtEpochMs.takeIf { it != 0L } ?: now,
            updatedAtEpochMs = now,
        )
        val id = if (stamped.id == 0L) db.taskDao().insert(stamped) else {
            db.taskDao().update(stamped)
            stamped.id
        }
        db.subTaskDao().deleteByTask(id)
        subtasks.forEachIndexed { index, sub ->
            db.subTaskDao().insert(sub.copy(id = 0, taskId = id, sortOrder = index))
        }
        rescheduleTask(id)
        refreshWidgets()
        return id
    }

    suspend fun saveTaskOnly(task: TaskEntity): Long {
        return saveTask(task, db.subTaskDao().getByTask(task.id))
    }

    suspend fun setTaskCompleted(task: TaskEntity, completed: Boolean) {
        val now = System.currentTimeMillis()
        if (completed && task.repeatType != "NONE") {
            val currentDate = LocalDate.ofEpochDay(task.dateEpochDay)
            val nextDate = if (task.repeatType == "CUSTOM") {
                var cursor = currentDate.plusDays(1)
                var guard = 0
                while ((task.repeatWeekdays and RepeatLogic.weekdayBit(cursor.dayOfWeek)) == 0 && guard < 14) {
                    cursor = cursor.plusDays(1)
                    guard++
                }
                cursor
            } else {
                RepeatLogic.nextOccurrence(currentDate, task.repeatType, task.repeatInterval)
            }
            if (nextDate != null) {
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
                rescheduleTask(task.id)
                refreshWidgets()
                return
            }
        }
        db.taskDao().setCompleted(task.id, completed, if (completed) now else 0)
        rescheduleTask(task.id)
        refreshWidgets()
    }

    suspend fun toggleStarred(id: Long) {
        db.taskDao().toggleStarred(id)
    }

    suspend fun deleteTask(task: TaskEntity) {
        ReminderScheduler.cancelTask(appContext, task.id)
        NotifHelper.cancelTaskNotification(appContext, task.id)
        db.taskDao().deleteById(task.id)
        refreshWidgets()
    }

    suspend fun bulkComplete(tasks: List<TaskEntity>) {
        tasks.forEach { setTaskCompleted(it, true) }
    }

    suspend fun bulkDelete(tasks: List<TaskEntity>) {
        tasks.forEach { task ->
            ReminderScheduler.cancelTask(appContext, task.id)
            NotifHelper.cancelTaskNotification(appContext, task.id)
        }
        if (tasks.isNotEmpty()) db.taskDao().deleteByIds(tasks.map { it.id })
        refreshWidgets()
    }

    suspend fun deleteCompletedTasks() {
        db.taskDao().deleteCompleted()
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
        val existing = db.habitLogDao().getOnDay(habitId, day)
        if (existing != null) {
            db.habitLogDao().deleteOnDay(habitId, day)
        } else {
            db.habitLogDao().insert(HabitLogEntity(habitId = habitId, dateEpochDay = day, done = true))
        }
    }

    suspend fun habitLogsFor(habitId: Long): List<HabitLogEntity> = db.habitLogDao().getByHabit(habitId)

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

    suspend fun insertFocusSession(session: FocusSessionEntity): Long = db.focusSessionDao().insert(session)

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
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
        val subs = template.subtaskTitles.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
            .map { SubTaskEntity(taskId = 0, title = it) }
        return saveTask(task, subs)
    }

    suspend fun ensureRoutineFor(day: LocalDate) {
        val epochDay = day.toEpochDay()
        val existing = db.routineItemDao().getByDate(epochDay)
        if (existing.isNotEmpty()) return
        val indonesian = Locale.getDefault().language in listOf("id", "in")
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

    suspend fun clearAllData() {
        tasksOnce().forEach { task ->
            ReminderScheduler.cancelTask(appContext, task.id)
            NotifHelper.cancelTaskNotification(appContext, task.id)
        }
        ReminderScheduler.cancelFocus(appContext)
        NotifHelper.cancelAll(appContext)
        db.taskDao().deleteAll()
        db.subTaskDao().deleteAll()
        db.habitDao().deleteAll()
        db.habitLogDao().deleteAll()
        db.noteDao().deleteAll()
        db.focusSessionDao().deleteAll()
        db.templateDao().deleteAll()
        db.routineItemDao().deleteAll()
        db.categoryDao().deleteAll()
        initSeed()
        refreshWidgets()
    }

    fun database(): ToListDatabase = db

    fun appContext(): Context = appContext
}
