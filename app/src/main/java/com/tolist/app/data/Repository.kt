package com.tolist.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat
import com.tolist.app.domain.RepeatLogic
import com.tolist.app.reminder.NotifHelper
import com.tolist.app.reminder.ReminderScheduler
import com.tolist.app.widget.WidgetUpdater
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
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

    private suspend fun syncCalendarFor(taskId: Long) {
        val currentSettings = prefs.current()
        if (!currentSettings.calendarSync) return
        val granted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.WRITE_CALENDAR,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return
        val task = db.taskDao().getById(taskId) ?: return
        try {
            if (task.completed) {
                if (task.calendarEventId > 0L) {
                    CalendarSync.delete(appContext, task.calendarEventId)
                    db.taskDao().setCalendarEventId(task.id, 0L)
                }
            } else {
                val eventId = CalendarSync.upsert(appContext, task)
                if (eventId > 0L) db.taskDao().setCalendarEventId(task.id, eventId)
            }
        } catch (e: SecurityException) {
            // Calendar permission was revoked between check and use.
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
        syncCalendarFor(id)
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
                syncCalendarFor(task.id)
                return
            }
        }
        db.taskDao().setCompleted(task.id, completed, if (completed) now else 0)
        rescheduleTask(task.id)
        refreshWidgets()
        syncCalendarFor(task.id)
    }

    suspend fun toggleStarred(id: Long) {
        db.taskDao().toggleStarred(id)
    }

    suspend fun deleteTask(task: TaskEntity) {
        ReminderScheduler.cancelTask(appContext, task.id)
        NotifHelper.cancelTaskNotification(appContext, task.id)
        if (task.calendarEventId > 0L) CalendarSync.delete(appContext, task.calendarEventId)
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
            if (task.calendarEventId > 0L) CalendarSync.delete(appContext, task.calendarEventId)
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
            if (task.calendarEventId > 0L) CalendarSync.delete(appContext, task.calendarEventId)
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

    suspend fun exportBackupFile(): File {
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
        db.focusSessionDao().observeRecent().first().forEach { session ->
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
        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(java.util.Date())
        val file = File(dir, "tolist-backup-$stamp.json")
        file.writeText(root.toString(2), Charsets.UTF_8)
        return file
    }

    suspend fun importBackup(uri: Uri): Boolean {
        return try {
            val text = appContext.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            } ?: return false
            val root = JSONObject(text)
            if (root.optString("app") != "tolist") return false
            clearAllData()

            val categories = root.optJSONArray("categories") ?: JSONArray()
            for (i in 0 until categories.length()) {
                val item = categories.getJSONObject(i)
                db.categoryDao().insert(
                    CategoryEntity(
                        id = item.optLong("id"),
                        name = item.optString("name"),
                        colorHex = item.optLong("colorHex"),
                        sortOrder = item.optInt("sortOrder"),
                    ),
                )
            }
            val habits = root.optJSONArray("habits") ?: JSONArray()
            for (i in 0 until habits.length()) {
                val item = habits.getJSONObject(i)
                db.habitDao().insert(
                    HabitEntity(
                        id = item.optLong("id"),
                        name = item.optString("name"),
                        colorHex = item.optLong("colorHex"),
                        targetPerWeek = item.optInt("targetPerWeek", 7),
                        createdAtEpochMs = item.optLong("createdAtEpochMs"),
                    ),
                )
            }
            val tasks = root.optJSONArray("tasks") ?: JSONArray()
            for (i in 0 until tasks.length()) {
                val item = tasks.getJSONObject(i)
                db.taskDao().insert(
                    TaskEntity(
                        id = item.optLong("id"),
                        title = item.optString("title"),
                        notes = item.optString("notes"),
                        categoryId = item.optLong("categoryId"),
                        priority = item.optInt("priority", 1),
                        starred = item.optBoolean("starred"),
                        dateEpochDay = item.optLong("dateEpochDay"),
                        timeMinutes = item.optInt("timeMinutes", -1),
                        deadlineEpochDay = item.optLong("deadlineEpochDay", -1),
                        reminderMinutesBefore = item.optInt("reminderMinutesBefore", -1),
                        repeatType = item.optString("repeatType", "NONE"),
                        repeatInterval = item.optInt("repeatInterval", 1),
                        repeatWeekdays = item.optInt("repeatWeekdays"),
                        completed = item.optBoolean("completed"),
                        completedAtEpochMs = item.optLong("completedAtEpochMs"),
                        createdAtEpochMs = item.optLong("createdAtEpochMs"),
                        updatedAtEpochMs = item.optLong("updatedAtEpochMs"),
                        sortOrder = item.optInt("sortOrder"),
                    ),
                )
            }
            val subtasks = root.optJSONArray("subtasks") ?: JSONArray()
            for (i in 0 until subtasks.length()) {
                val item = subtasks.getJSONObject(i)
                db.subTaskDao().insert(
                    SubTaskEntity(
                        taskId = item.optLong("taskId"),
                        title = item.optString("title"),
                        done = item.optBoolean("done"),
                        sortOrder = item.optInt("sortOrder"),
                    ),
                )
            }
            val habitLogs = root.optJSONArray("habitLogs") ?: JSONArray()
            for (i in 0 until habitLogs.length()) {
                val item = habitLogs.getJSONObject(i)
                db.habitLogDao().insert(
                    HabitLogEntity(
                        habitId = item.optLong("habitId"),
                        dateEpochDay = item.optLong("dateEpochDay"),
                        done = item.optBoolean("done", true),
                    ),
                )
            }
            val notes = root.optJSONArray("notes") ?: JSONArray()
            for (i in 0 until notes.length()) {
                val item = notes.getJSONObject(i)
                db.noteDao().insert(
                    NoteEntity(
                        id = item.optLong("id"),
                        title = item.optString("title"),
                        body = item.optString("body"),
                        pinned = item.optBoolean("pinned"),
                        colorHex = item.optLong("colorHex", 0xFFFFF3C4),
                        createdAtEpochMs = item.optLong("createdAtEpochMs"),
                        updatedAtEpochMs = item.optLong("updatedAtEpochMs"),
                    ),
                )
            }
            val focusSessions = root.optJSONArray("focusSessions") ?: JSONArray()
            for (i in 0 until focusSessions.length()) {
                val item = focusSessions.getJSONObject(i)
                db.focusSessionDao().insert(
                    FocusSessionEntity(
                        label = item.optString("label"),
                        plannedMinutes = item.optInt("plannedMinutes"),
                        elapsedSeconds = item.optInt("elapsedSeconds"),
                        startedAtEpochMs = item.optLong("startedAtEpochMs"),
                        finishedAtEpochMs = item.optLong("finishedAtEpochMs"),
                        completed = item.optBoolean("completed"),
                    ),
                )
            }
            val templates = root.optJSONArray("templates") ?: JSONArray()
            for (i in 0 until templates.length()) {
                val item = templates.getJSONObject(i)
                db.templateDao().insert(
                    TemplateEntity(
                        id = item.optLong("id"),
                        title = item.optString("title"),
                        notes = item.optString("notes"),
                        categoryId = item.optLong("categoryId"),
                        priority = item.optInt("priority", 1),
                        reminderMinutesBefore = item.optInt("reminderMinutesBefore", -1),
                        repeatType = item.optString("repeatType", "NONE"),
                        repeatInterval = item.optInt("repeatInterval", 1),
                        repeatWeekdays = item.optInt("repeatWeekdays"),
                        subtaskTitles = item.optString("subtaskTitles"),
                    ),
                )
            }
            val routineItems = root.optJSONArray("routineItems") ?: JSONArray()
            for (i in 0 until routineItems.length()) {
                val item = routineItems.getJSONObject(i)
                db.routineItemDao().insert(
                    RoutineItemEntity(
                        dateEpochDay = item.optLong("dateEpochDay"),
                        phase = item.optString("phase"),
                        title = item.optString("title"),
                        done = item.optBoolean("done"),
                        sortOrder = item.optInt("sortOrder"),
                    ),
                )
            }

            tasksOnce().filter { !it.completed && it.reminderMinutesBefore >= 0 }.forEach { task ->
                ReminderScheduler.scheduleTask(appContext, task)
            }
            refreshWidgets()
            tasksOnce().forEach { syncCalendarFor(it.id) }
            true
        } catch (e: Exception) {
            false
        }
    }

    fun database(): ToListDatabase = db

    fun appContext(): Context = appContext
}
