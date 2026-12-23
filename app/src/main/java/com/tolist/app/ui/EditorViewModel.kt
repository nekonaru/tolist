package com.tolist.app.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tolist.app.data.CategoryEntity
import com.tolist.app.data.EditorDataSource
import com.tolist.app.data.SubTaskEntity
import com.tolist.app.data.TaskCompletionEntity
import com.tolist.app.data.TaskEntity
import com.tolist.app.domain.ParsedTask
import com.tolist.app.domain.ReminderTime
import com.tolist.app.domain.RepeatLogic
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

/** A subtask line in the editor. [key] keeps its row identity across edits. */
data class SubDraft(val key: Long, val title: String, val done: Boolean)

/** An attachment line in the editor. */
data class AttachmentDraft(val key: Long, val path: String, val kind: String)

/**
 * What the editor reports, as a value. The screen turns each one into a
 * localized text, so the ViewModel never needs an Android context.
 */
enum class EditorError {
    TITLE_REQUIRED,
    CUSTOM_DAYS_REQUIRED,
    REMINDER_PAST,
    TASK_MISSING,
    TASK_LOADING,
    SAVE_FAILED,
}

/** Why an attachment copy failed. */
enum class AttachmentError {
    TOO_LARGE,
    READ_FAILED,
}

/** One-shot results the screen acts on, such as leaving the editor. */
enum class EditorEffect { CLOSE }

/**
 * Everything the task editor draws, as one immutable value: the loaded row,
 * every field, the subtask and attachment drafts, the categories and the
 * completion history, plus the dialog, error and progress flags.
 */
data class EditorUiState(
    val taskId: Long = 0L,
    val existing: TaskEntity? = null,
    val loaded: Boolean = false,
    val title: String = "",
    val notes: String = "",
    val categoryId: Long = 0L,
    val priority: Int = 1,
    val starred: Boolean = false,
    val date: LocalDate = LocalDate.now(),
    val hasTime: Boolean = false,
    val timeMinutes: Int = 9 * 60,
    val hasDeadline: Boolean = false,
    val deadline: LocalDate = LocalDate.now(),
    val reminders: List<Int> = emptyList(),
    val repeatType: String = "NONE",
    val repeatInterval: Int = 1,
    val repeatWeekdays: Int = 0,
    val subtasks: List<SubDraft> = emptyList(),
    val newSubText: String = "",
    val attachments: List<AttachmentDraft> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val completions: List<TaskCompletionEntity> = emptyList(),
    val cropSource: String? = null,
    val error: EditorError? = null,
    val attachError: AttachmentError? = null,
    val copying: Int = 0,
    val saving: Boolean = false,
    val dirty: Boolean = false,
    val reminderInPast: Boolean = false,
    val confirmDelete: Boolean = false,
    val confirmDiscard: Boolean = false,
    val conflict: Boolean = false,
) {
    /** A task id was requested but the row is gone. */
    val missing: Boolean get() = taskId > 0 && loaded && existing == null

    /** Save stays disabled until an existing row has loaded. */
    val canSave: Boolean get() = !saving && !missing && !(taskId > 0 && existing == null)
}

/** Every editor field, compared against the loaded state to detect edits. */
private data class EditorSnapshot(
    val title: String,
    val notes: String,
    val categoryId: Long,
    val priority: Int,
    val starred: Boolean,
    val dateEpochDay: Long,
    val hasTime: Boolean,
    val timeMinutes: Int,
    val hasDeadline: Boolean,
    val deadlineEpochDay: Long,
    val reminders: List<Int>,
    val repeatType: String,
    val repeatInterval: Int,
    val repeatWeekdays: Int,
    val newSubText: String,
    val subtasks: List<Pair<String, Boolean>>,
    val attachments: List<String>,
)

private fun snapshotOf(state: EditorUiState) = EditorSnapshot(
    title = state.title,
    notes = state.notes,
    categoryId = state.categoryId,
    priority = state.priority,
    starred = state.starred,
    dateEpochDay = state.date.toEpochDay(),
    hasTime = state.hasTime,
    timeMinutes = state.timeMinutes,
    hasDeadline = state.hasDeadline,
    deadlineEpochDay = state.deadline.toEpochDay(),
    reminders = state.reminders,
    repeatType = state.repeatType,
    repeatInterval = state.repeatInterval,
    repeatWeekdays = state.repeatWeekdays,
    newSubText = state.newSubText,
    subtasks = state.subtasks.map { it.title to it.done },
    attachments = state.attachments.map { it.path },
)

/**
 * Owns the task editor's state and logic: loading a row, the draft fields,
 * subtasks and attachments, validation, save, delete, duplicate and share.
 * The composables only draw [uiState] and send events back here; file copying,
 * cropping and media decoding stay in the UI layer.
 */
class EditorViewModel(
    private val repo: EditorDataSource,
    private val savedStateHandle: SavedStateHandle,
    private val now: () -> LocalDateTime = LocalDateTime::now,
    private val today: () -> LocalDate = LocalDate::now,
) : ViewModel() {
    private val _uiState = MutableStateFlow(EditorUiState(date = today(), deadline = today()))
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    // One-shot results, so a reopened editor never sees a stale flag.
    private val _effects = Channel<EditorEffect>(Channel.BUFFERED)
    val effects: Flow<EditorEffect> = _effects.receiveAsFlow()

    /** True once the session finished, until the next [open]. */
    private var closed = false

    /** The snapshot the dirty flag compares against, null before the first load. */
    private var baseline: EditorSnapshot? = null

    /** Row key for new subtasks and attachments, unique inside this ViewModel. */
    private var keySeq = 0L

    private var openedTaskId: Long = savedStateHandle[TASK_ID] ?: NO_TASK
    private var openedPresetDate: LocalDate? = readPresetDate()
    private var openedPrefill: ParsedTask? = savedStateHandle[PREFILL]

    private var loadJob: Job? = null
    private var completionsJob: Job? = null
    private var draftJob: Job? = null

    /**
     * The draft read from the saved state when this ViewModel was created,
     * kept until its task has loaded so a restore never races the row read.
     */
    private var draftToRestore: EditorDraft? = EditorDraft.readFrom(savedStateHandle)

    init {
        viewModelScope.launch {
            repo.categories.collect { categories ->
                update { it.copy(categories = categories) }
                applyPrefillCategory(categories)
            }
        }
    }

    private fun nextKey(): Long = ++keySeq

    private fun publish(next: EditorUiState) {
        val shown = next.copy(
            reminderInPast = next.reminders.any { minutes ->
                minutes >= 0 && next.existing?.completed != true &&
                    ReminderTime.isPast(
                        next.date.toEpochDay(),
                        if (next.hasTime) next.timeMinutes else -1,
                        minutes,
                        now(),
                    )
            },
            dirty = baseline != null && snapshotOf(next) != baseline,
        )
        _uiState.value = shown
        scheduleDraftSave(shown)
    }

    private fun update(transform: (EditorUiState) -> EditorUiState) {
        publish(transform(_uiState.value))
    }

    /** Makes [next] the new clean state, so no edit is reported yet. */
    private fun rebase(next: EditorUiState) {
        baseline = snapshotOf(next)
        publish(next)
    }

    // Draft persistence. The saved state survives a process death, so the
    // field values are written there as they change (debounced) and read back
    // once when the editor opens again.

    private fun scheduleDraftSave(state: EditorUiState) {
        // Nothing is stored before the editor opened or while a row loads:
        // placeholder fields would overwrite the draft about to be restored.
        if (closed || !state.loaded) return
        if (state.taskId > 0 && state.existing == null) return
        draftJob?.cancel()
        draftJob = viewModelScope.launch {
            delay(DRAFT_DEBOUNCE_MS)
            draftOf(state).writeTo(savedStateHandle)
        }
    }

    private fun clearDraft() {
        draftJob?.cancel()
        draftJob = null
        EditorDraft.clearFrom(savedStateHandle)
    }

    private fun draftOf(state: EditorUiState) = EditorDraft(
        taskId = state.taskId,
        title = state.title,
        notes = state.notes,
        categoryId = state.categoryId,
        priority = state.priority,
        starred = state.starred,
        dateEpochDay = state.date.toEpochDay(),
        hasTime = state.hasTime,
        timeMinutes = state.timeMinutes,
        hasDeadline = state.hasDeadline,
        deadlineEpochDay = state.deadline.toEpochDay(),
        reminders = state.reminders,
        repeatType = state.repeatType,
        repeatInterval = state.repeatInterval,
        repeatWeekdays = state.repeatWeekdays,
        subtasks = state.subtasks.map { it.title to it.done },
        attachments = state.attachments.map { it.path to it.kind },
    )

    /** Puts a restored draft over [base], with fresh keys for its rows. */
    private fun withDraft(base: EditorUiState, draft: EditorDraft): EditorUiState = base.copy(
        title = draft.title,
        notes = draft.notes,
        categoryId = draft.categoryId,
        priority = draft.priority,
        starred = draft.starred,
        date = LocalDate.ofEpochDay(draft.dateEpochDay),
        hasTime = draft.hasTime,
        timeMinutes = draft.timeMinutes,
        hasDeadline = draft.hasDeadline,
        deadline = LocalDate.ofEpochDay(draft.deadlineEpochDay),
        reminders = draft.reminders,
        repeatType = draft.repeatType,
        repeatInterval = draft.repeatInterval,
        repeatWeekdays = draft.repeatWeekdays,
        subtasks = draft.subtasks.map { SubDraft(nextKey(), it.first, it.second) },
        attachments = draft.attachments.map { AttachmentDraft(nextKey(), it.first, it.second) },
    )

    private fun readPresetDate(): LocalDate? {
        val epochDay = savedStateHandle.get<Long>(PRESET_DATE) ?: NO_DATE
        return if (epochDay == NO_DATE) null else LocalDate.ofEpochDay(epochDay)
    }

    // Opening and loading.

    /**
     * Opens the editor for [taskId], or keeps the session already open. The
     * one-shot [presetDate] and [prefill] are kept in the [SavedStateHandle],
     * so a restored process can still read them when the screen passes null.
     */
    fun open(taskId: Long, presetDate: LocalDate? = null, prefill: ParsedTask? = null) {
        val current = _uiState.value
        val sameSession = !closed && taskId == openedTaskId &&
            (presetDate == null || presetDate == openedPresetDate) &&
            (prefill == null || prefill == openedPrefill)
        if (sameSession && current.loaded) return

        val restoredPreset = if (taskId == openedTaskId) openedPresetDate else null
        val restoredPrefill = if (taskId == openedTaskId) openedPrefill else null
        val effectivePreset = presetDate ?: restoredPreset
        val effectivePrefill = prefill ?: restoredPrefill

        openedTaskId = taskId
        openedPresetDate = effectivePreset
        openedPrefill = effectivePrefill
        savedStateHandle[TASK_ID] = taskId
        savedStateHandle[PRESET_DATE] = effectivePreset?.toEpochDay() ?: NO_DATE
        savedStateHandle[PREFILL] = effectivePrefill

        start(taskId, effectivePreset, effectivePrefill)
    }

    private fun start(taskId: Long, presetDate: LocalDate?, prefill: ParsedTask?) {
        loadJob?.cancel()
        completionsJob?.cancel()
        baseline = null
        closed = false
        val restored = EditorDraft.forTask(taskId, draftToRestore)
        if (restored == null) {
            // A draft of another task never applies, and a clean start leaves
            // nothing to restore later.
            draftToRestore = null
            clearDraft()
        }
        val date = when {
            prefill != null -> LocalDate.ofEpochDay(prefill.dateEpochDay)
            presetDate != null -> presetDate
            else -> today()
        }
        val hasPrefillTime = (prefill?.timeMinutes ?: -1) >= 0
        val fresh = EditorUiState(
            taskId = taskId,
            title = prefill?.title ?: "",
            priority = prefill?.priority ?: 1,
            date = date,
            hasTime = hasPrefillTime,
            timeMinutes = if (hasPrefillTime) prefill!!.timeMinutes else 9 * 60,
            deadline = today(),
            reminders = listOfNotNull(prefill?.reminderMinutesBefore?.takeIf { it >= 0 }),
            repeatType = prefill?.repeatType ?: "NONE",
            repeatInterval = prefill?.repeatInterval ?: 1,
            repeatWeekdays = prefill?.repeatWeekdays ?: 0,
            categories = _uiState.value.categories,
            loaded = taskId == 0L,
        )
        if (taskId == 0L) {
            draftToRestore = null
            rebase(fresh)
            applyPrefillCategory(fresh.categories)
            if (restored != null) update { withDraft(it, restored) }
        } else {
            _uiState.value = fresh
            loadJob = viewModelScope.launch { load(taskId) }
        }
    }

    private suspend fun load(taskId: Long) {
        val task = repo.getTask(taskId)
        if (openedTaskId != taskId) return
        if (task == null) {
            draftToRestore = null
            clearDraft()
            update { it.copy(existing = null, loaded = true) }
            return
        }
        val attachmentRows = repo.attachments(taskId)
        val subRows = repo.subtasksOf(taskId).first()
        if (openedTaskId != taskId) return
        watchCompletions(taskId)
        val safeEpoch = task.dateEpochDay.coerceIn(MIN_DAY, MAX_DAY)
        val hasTime = task.timeMinutes in 0..1439
        val hasDeadline = task.deadlineEpochDay in MIN_DAY..MAX_DAY
        val current = _uiState.value
        val loaded = current.copy(
            existing = task,
            loaded = true,
            title = task.title,
            notes = task.notes,
            categoryId = task.categoryId,
            priority = task.priority,
            starred = task.starred,
            date = LocalDate.ofEpochDay(safeEpoch),
            hasTime = hasTime,
            timeMinutes = if (hasTime) task.timeMinutes else current.timeMinutes,
            hasDeadline = hasDeadline,
            deadline = if (hasDeadline) LocalDate.ofEpochDay(task.deadlineEpochDay) else current.deadline,
            reminders = repo.reminders(taskId),
            repeatType = task.repeatType,
            repeatInterval = task.repeatInterval,
            repeatWeekdays = task.repeatWeekdays,
            subtasks = subRows.map { SubDraft(nextKey(), it.title, it.done) },
            attachments = attachmentRows.map { AttachmentDraft(nextKey(), it.path, it.kind) },
        )
        // The unsaved edits from before a process death win over the row, and
        // the row stays the baseline so they count as dirty.
        val restored = draftToRestore
        draftToRestore = null
        baseline = snapshotOf(loaded)
        publish(if (restored != null) withDraft(loaded, restored) else loaded)
    }

    private fun watchCompletions(taskId: Long) {
        completionsJob?.cancel()
        completionsJob = viewModelScope.launch {
            repo.completionsOf(taskId).collect { list -> update { it.copy(completions = list) } }
        }
    }

    /** Picks the category named in the prefill text, without marking an edit. */
    private fun applyPrefillCategory(categories: List<CategoryEntity>) {
        val wanted = openedPrefill?.categoryName
        if (wanted.isNullOrBlank() || openedTaskId != 0L) return
        val current = _uiState.value
        if (current.categoryId != 0L) return
        val match = categories.firstOrNull { it.name.equals(wanted, ignoreCase = true) } ?: return
        baseline = baseline?.copy(categoryId = match.id)
        update { it.copy(categoryId = match.id) }
    }

    // Fields.

    fun setTitle(value: String) = update { it.copy(title = value) }

    fun setNotes(value: String) = update { it.copy(notes = value) }

    fun setCategory(categoryId: Long) = update { it.copy(categoryId = categoryId) }

    fun setPriority(priority: Int) = update { it.copy(priority = priority) }

    fun toggleStar() = update { it.copy(starred = !it.starred) }

    fun setDate(date: LocalDate) = update { it.copy(date = date) }

    fun disableTime() = update { it.copy(hasTime = false) }

    fun setTime(minutes: Int) = update { it.copy(timeMinutes = minutes, hasTime = true) }

    fun enableDeadline() = update { it.copy(hasDeadline = true, deadline = it.date) }

    fun disableDeadline() = update { it.copy(hasDeadline = false) }

    fun setDeadline(date: LocalDate) = update { it.copy(deadline = date, hasDeadline = true) }

    /**
     * Adds a reminder offset, or removes it when it is already set, so one
     * chip both adds and removes a reminder.
     */
    fun toggleReminder(minutesBefore: Int) = update {
        val next = if (minutesBefore in it.reminders) {
            it.reminders - minutesBefore
        } else {
            (it.reminders + minutesBefore).distinct().sorted()
        }
        it.copy(reminders = next)
    }

    fun clearReminders() = update { it.copy(reminders = emptyList()) }

    fun setRepeatType(type: String) = update {
        val weekdays = if (type == "CUSTOM" && it.repeatWeekdays == 0) weekdayBit(it.date.dayOfWeek) else it.repeatWeekdays
        it.copy(repeatType = type, repeatWeekdays = weekdays)
    }

    fun setRepeatInterval(value: Int) = update { it.copy(repeatInterval = value.coerceIn(1, 30)) }

    fun toggleWeekday(day: DayOfWeek) {
        val bit = weekdayBit(day)
        update {
            it.copy(repeatWeekdays = if (it.repeatWeekdays and bit != 0) it.repeatWeekdays and bit.inv() else it.repeatWeekdays or bit)
        }
    }

    // Subtasks.

    fun setNewSubText(value: String) = update { it.copy(newSubText = value) }

    fun addSubtask() {
        val state = _uiState.value
        val clean = state.newSubText.trim()
        if (clean.isEmpty()) return
        val draft = SubDraft(nextKey(), clean, false)
        update { it.copy(subtasks = it.subtasks + draft, newSubText = "") }
    }

    fun setSubtaskTitle(key: Long, title: String) = update { state ->
        state.copy(subtasks = state.subtasks.map { if (it.key == key) it.copy(title = title) else it })
    }

    fun toggleSubtaskDone(key: Long) = update { state ->
        state.copy(subtasks = state.subtasks.map { if (it.key == key) it.copy(done = !it.done) else it })
    }

    fun removeSubtask(key: Long) = update { state ->
        state.copy(subtasks = state.subtasks.filterNot { it.key == key })
    }

    // Attachments. The file copy itself runs in the UI layer; these events
    // only stage its result or its failure.

    fun beginAttachmentCopy() = update { it.copy(copying = it.copying + 1, attachError = null) }

    /** A picked image was copied and waits in the crop dialog. */
    fun imageCopied(path: String) = update {
        it.copy(copying = (it.copying - 1).coerceAtLeast(0), cropSource = path)
    }

    /** A copied audio or video file is attached right away. */
    fun attachmentCopied(path: String, kind: String) {
        val draft = AttachmentDraft(nextKey(), path, kind)
        update { it.copy(copying = (it.copying - 1).coerceAtLeast(0), attachments = it.attachments + draft) }
    }

    fun attachmentCopyFailed(error: AttachmentError) = update {
        it.copy(copying = (it.copying - 1).coerceAtLeast(0), attachError = error)
    }

    fun cancelCrop() = update { it.copy(cropSource = null) }

    fun useOriginalCrop() {
        val path = _uiState.value.cropSource ?: return
        val draft = AttachmentDraft(nextKey(), path, "image")
        update { it.copy(cropSource = null, attachments = it.attachments + draft) }
    }

    fun croppedImage(path: String) {
        val draft = AttachmentDraft(nextKey(), path, "image")
        update { it.copy(cropSource = null, attachments = it.attachments + draft) }
    }

    fun removeAttachment(key: Long) = update { state ->
        state.copy(attachments = state.attachments.filterNot { it.key == key })
    }

    // Save, delete and the dialogs.

    private fun subEntities(state: EditorUiState): List<SubTaskEntity> =
        state.subtasks.mapIndexed { index, draft ->
            SubTaskEntity(taskId = 0, title = draft.title.trim(), done = draft.done, sortOrder = index)
        }.filter { it.title.isNotEmpty() }

    private fun finish() {
        loadJob?.cancel()
        completionsJob?.cancel()
        clearDraft()
        savedStateHandle[PREFILL] = null
        savedStateHandle[PRESET_DATE] = NO_DATE
        openedPrefill = null
        openedPresetDate = null
        closed = true
        _effects.trySend(EditorEffect.CLOSE)
    }

    fun save() {
        val state = _uiState.value
        // A second tap while the first save is still running must not insert
        // the task twice.
        if (state.saving) return
        // Saving before the row has loaded would write a new task with the
        // default fields, and a row that no longer exists cannot be saved.
        if (state.taskId > 0 && state.existing == null) {
            update { it.copy(error = if (state.missing) EditorError.TASK_MISSING else EditorError.TASK_LOADING) }
            return
        }
        val cleanTitle = state.title.trim()
        if (cleanTitle.isEmpty()) {
            update { it.copy(error = EditorError.TITLE_REQUIRED) }
            return
        }
        if (state.repeatType == "CUSTOM" && state.repeatWeekdays == 0) {
            update { it.copy(error = EditorError.CUSTOM_DAYS_REQUIRED) }
            return
        }
        if (state.existing?.completed != true && state.reminders.any { minutes ->
                ReminderTime.isPast(
                    state.date.toEpochDay(),
                    if (state.hasTime) state.timeMinutes else -1,
                    minutes,
                    now(),
                )
            }
        ) {
            update { it.copy(error = EditorError.REMINDER_PAST) }
            return
        }
        val base = state.existing
        val anchorDay = when {
            base != null && base.repeatType == state.repeatType && base.repeatAnchorDay > 0 &&
                base.dateEpochDay == state.date.toEpochDay() -> base.repeatAnchorDay
            else -> RepeatLogic.startAnchor(state.repeatType, state.date)
        }
        val entity = TaskEntity(
            id = base?.id ?: 0,
            title = cleanTitle,
            notes = state.notes.trim(),
            categoryId = state.categoryId,
            priority = state.priority,
            starred = state.starred,
            dateEpochDay = state.date.toEpochDay(),
            timeMinutes = if (state.hasTime) state.timeMinutes else -1,
            deadlineEpochDay = if (state.hasDeadline) state.deadline.toEpochDay() else -1,
            reminderMinutesBefore = state.reminders.maxOrNull() ?: -1,
            repeatType = state.repeatType,
            repeatInterval = state.repeatInterval.coerceAtLeast(1),
            repeatWeekdays = state.repeatWeekdays,
            repeatAnchorDay = anchorDay,
            attachmentPath = "",
            attachmentKind = "",
            calendarEventId = base?.calendarEventId ?: 0,
            completed = base?.completed ?: false,
            completedAtEpochMs = base?.completedAtEpochMs ?: 0,
            createdAtEpochMs = base?.createdAtEpochMs ?: 0,
            updatedAtEpochMs = 0,
            sortOrder = base?.sortOrder ?: 0,
        )
        val subList = subEntities(state)
        val attachmentPairs = state.attachments.map { it.path to it.kind }
        update { it.copy(saving = true) }
        viewModelScope.launch {
            try {
                // The row may have changed while the editor was open, for
                // example completed from a reminder. Writing the whole stale
                // row would undo that, so the latest row is compared first.
                val latest = if (entity.id > 0L) repo.getTask(entity.id) else null
                if (entity.id > 0L && latest == null) {
                    update { it.copy(saving = false, error = EditorError.TASK_MISSING) }
                    return@launch
                }
                if (latest != null && latest.updatedAtEpochMs != base?.updatedAtEpochMs) {
                    update { it.copy(saving = false, conflict = true) }
                    return@launch
                }
                repo.saveTask(entity, subList, attachmentPairs, state.reminders)
                finish()
            } catch (e: Exception) {
                update { it.copy(saving = false, error = EditorError.SAVE_FAILED) }
            }
        }
    }

    fun requestBack() {
        if (_uiState.value.saving) return
        if (_uiState.value.dirty) {
            update { it.copy(confirmDiscard = true) }
        } else {
            finish()
        }
    }

    fun cancelDiscard() = update { it.copy(confirmDiscard = false) }

    fun confirmDiscard() {
        update { it.copy(confirmDiscard = false) }
        finish()
    }

    fun requestDelete() = update { it.copy(confirmDelete = true) }

    fun cancelDelete() = update { it.copy(confirmDelete = false) }

    fun confirmDelete() {
        val existing = _uiState.value.existing ?: return
        update { it.copy(confirmDelete = false) }
        viewModelScope.launch {
            repo.deleteTask(existing)
            finish()
        }
    }

    /** Completes or reopens the latest row, or reports that it changed. */
    fun toggleComplete(onToggle: (TaskEntity) -> Unit) {
        val existing = _uiState.value.existing ?: return
        viewModelScope.launch {
            val latest = repo.getTask(existing.id)
            when {
                latest == null -> update { it.copy(error = EditorError.TASK_MISSING) }
                latest.updatedAtEpochMs != existing.updatedAtEpochMs -> update { it.copy(conflict = true) }
                else -> {
                    onToggle(latest)
                    finish()
                }
            }
        }
    }

    fun duplicate(copySuffix: String) {
        val state = _uiState.value
        val base = state.existing ?: return
        val subList = subEntities(state)
        val attachmentPairs = state.attachments.map { it.path to it.kind }
        viewModelScope.launch {
            repo.duplicateTask(
                base.copy(
                    id = 0,
                    title = base.title + copySuffix,
                    completed = false,
                    completedAtEpochMs = 0,
                    calendarEventId = 0,
                    attachmentPath = "",
                    attachmentKind = "",
                ),
                subList,
                attachmentPairs,
                state.reminders,
            )
            finish()
        }
    }

    /** The text the Share action sends, built from the current draft. */
    fun shareText(): String {
        val state = _uiState.value
        return buildString {
            append(state.title.trim())
            if (state.notes.isNotBlank()) append("\n").append(state.notes.trim())
            append("\n").append(formatDate(state.date))
            if (state.hasTime) append(" ").append(formatTimeMinutes(state.timeMinutes))
            state.subtasks.filter { it.title.isNotBlank() }.forEach { draft ->
                append("\n").append(if (draft.done) "- [x] " else "- [ ] ").append(draft.title.trim())
            }
        }
    }

    fun cancelConflict() = update { it.copy(conflict = false) }

    fun confirmConflictReload() {
        update { it.copy(conflict = false) }
        val taskId = _uiState.value.taskId
        loadJob?.cancel()
        loadJob = viewModelScope.launch { load(taskId) }
    }

    private companion object {
        const val TASK_ID = "taskId"
        const val PRESET_DATE = "presetDate"
        const val PREFILL = "prefill"
        const val NO_DATE = Long.MIN_VALUE
        const val NO_TASK = Long.MIN_VALUE

        /** How long an edit waits before the draft is written to the saved state. */
        const val DRAFT_DEBOUNCE_MS = 300L
        val MIN_DAY: Long = LocalDate.of(1900, 1, 1).toEpochDay()
        val MAX_DAY: Long = LocalDate.of(2200, 12, 31).toEpochDay()
    }
}
