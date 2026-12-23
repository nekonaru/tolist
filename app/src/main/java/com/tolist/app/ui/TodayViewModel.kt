package com.tolist.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tolist.app.data.AppSettings
import com.tolist.app.data.CategoryEntity
import com.tolist.app.data.TaskEntity
import com.tolist.app.data.TodayDataSource
import com.tolist.app.domain.ParsedTask
import com.tolist.app.domain.ReminderTime
import com.tolist.app.domain.RepeatLogic
import com.tolist.app.domain.SmartOptions
import com.tolist.app.domain.SmartParser
import com.tolist.app.domain.TaskOrder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** The segment a Today list is showing, or CATEGORY with its chip id. */
enum class TodayFilter { TODAY, UPCOMING, COMPLETED, STARRED, CATEGORY }

/**
 * Everything the Today screen draws, as one immutable value. The raw inputs
 * (tasks, categories, filter, query, selection) come first; the lists and
 * counts below them are derived once per change, so a composable never filters
 * or sorts on its own.
 */
data class TodayUiState(
    val today: LocalDate = LocalDate.now(),
    val tasks: List<TaskEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val filter: TodayFilter = TodayFilter.TODAY,
    val filterCategoryId: Long = 0L,
    val query: String = "",
    val searchOpen: Boolean = false,
    val byPriority: Boolean = false,
    val selectedIds: Set<Long> = emptySet(),
    val pendingDelete: TaskEntity? = null,
    val contextTask: TaskEntity? = null,
    val confirmDeleteSelected: Boolean = false,
    val confirmDeleteCompleted: Boolean = false,
    val quickAddOpen: Boolean = false,
    val quickAddText: String = "",
    val quickAddParsed: ParsedTask? = null,
    val quickAddReminderInPast: Boolean = false,
    val categoryById: Map<Long, CategoryEntity> = emptyMap(),
    val overdue: List<TaskEntity> = emptyList(),
    val todayTasks: List<TaskEntity> = emptyList(),
    val visibleTasks: List<TaskEntity> = emptyList(),
    val openTodayCount: Int = 0,
    val doneTodayCount: Int = 0,
) {
    val searching: Boolean get() = query.isNotBlank()

    val selectionMode: Boolean get() = selectedIds.isNotEmpty()

    /**
     * Dragging only makes sense on the plain Today list, where time order
     * (with the manual order inside a time slot) is the sort.
     */
    val canReorder: Boolean
        get() = filter == TodayFilter.TODAY && !searching && !byPriority && selectedIds.isEmpty()
}

/** The mutable part of the screen, kept apart from the derived state. */
private data class TodayLocal(
    val today: LocalDate,
    val filter: TodayFilter = TodayFilter.TODAY,
    val filterCategoryId: Long = 0L,
    val query: String = "",
    val searchOpen: Boolean = false,
    val selectedIds: Set<Long> = emptySet(),
    val pendingDelete: TaskEntity? = null,
    val contextTask: TaskEntity? = null,
    val confirmDeleteSelected: Boolean = false,
    val confirmDeleteCompleted: Boolean = false,
    val quickAddOpen: Boolean = false,
    val quickAddText: String = "",
)

/**
 * Owns the Today screen's state and logic: filtering, sorting, search,
 * selection, quick add and the context actions. The composables only draw
 * [uiState] and send events back here, and every data write runs on the
 * repository's app scope so leaving the tab never cancels it.
 */
class TodayViewModel(
    private val repo: TodayDataSource,
    private val appScope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val local = MutableStateFlow(TodayLocal(today = LocalDate.now()))

    val uiState: StateFlow<TodayUiState> = combine(
        repo.tasks,
        repo.categories,
        repo.settings,
        local,
    ) { tasks, categories, settings, current ->
        buildTodayState(current.today, tasks, categories, settings, current)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = TodayUiState(today = local.value.today),
    )

    private fun update(transform: (TodayLocal) -> TodayLocal) = local.update(transform)

    // Date, search, filter and sort.

    fun setToday(date: LocalDate) = update { it.copy(today = date) }

    fun openSearch() = update { it.copy(searchOpen = true) }

    fun closeSearch() = update { it.copy(searchOpen = false, query = "") }

    fun setQuery(query: String) = update { it.copy(query = query) }

    fun setFilter(filter: TodayFilter) = update { it.copy(filter = filter) }

    fun setCategoryFilter(categoryId: Long) =
        update { it.copy(filter = TodayFilter.CATEGORY, filterCategoryId = categoryId) }

    fun toggleSort() {
        val next = if (uiState.value.byPriority) "TIME" else "PRIORITY"
        appScope.launch { repo.setTodaySort(next) }
    }

    // Selection and bulk actions.

    fun toggleSelect(task: TaskEntity) = update {
        it.copy(
            selectedIds = if (task.id in it.selectedIds) it.selectedIds - task.id else it.selectedIds + task.id,
        )
    }

    fun selectTask(task: TaskEntity) = update { it.copy(selectedIds = it.selectedIds + task.id) }

    fun clearSelection() = update { it.copy(selectedIds = emptySet()) }

    /** A row tap opens the task, or extends the selection while one exists. */
    fun onTaskClick(task: TaskEntity, onOpen: (Long) -> Unit) {
        if (uiState.value.selectionMode) toggleSelect(task) else onOpen(task.id)
    }

    fun bulkComplete(onComplete: (List<TaskEntity>) -> Unit) {
        val state = uiState.value
        val picked = state.tasks.filter { state.selectedIds.contains(it.id) }
        onComplete(picked)
        clearSelection()
    }

    // Deletion with undo. The snackbar is drawn by the screen through
    // [showUndo]; the delete, restore and discard stay here on the app scope.

    fun requestDelete(task: TaskEntity) = update { it.copy(pendingDelete = task) }

    fun cancelPendingDelete() = update { it.copy(pendingDelete = null) }

    fun confirmPendingDelete(showUndo: suspend () -> Boolean) {
        val task = local.value.pendingDelete ?: return
        update { it.copy(pendingDelete = null) }
        deleteWithUndo(listOf(task), showUndo)
    }

    fun requestDeleteSelected() = update { it.copy(confirmDeleteSelected = true) }

    fun cancelDeleteSelected() = update { it.copy(confirmDeleteSelected = false) }

    fun confirmDeleteSelected(showUndo: suspend () -> Boolean) {
        val state = uiState.value
        val picked = state.tasks.filter { state.selectedIds.contains(it.id) }
        update { it.copy(selectedIds = emptySet(), confirmDeleteSelected = false) }
        deleteWithUndo(picked, showUndo)
    }

    fun requestDeleteCompleted() = update { it.copy(confirmDeleteCompleted = true) }

    fun cancelDeleteCompleted() = update { it.copy(confirmDeleteCompleted = false) }

    fun confirmDeleteCompleted() {
        update { it.copy(confirmDeleteCompleted = false) }
        appScope.launch { repo.deleteCompletedTasks() }
    }

    /**
     * Deletes [tasks], keeps them ready for undo, and runs [showUndo] while the
     * snackbar is visible. The restore or discard happens in a finally on a
     * non-cancellable context, so a screen that leaves mid-undo never leaks
     * kept attachment files.
     */
    fun deleteWithUndo(tasks: List<TaskEntity>, showUndo: suspend () -> Boolean) {
        if (tasks.isEmpty()) return
        appScope.launch {
            val deleted = repo.deleteTasksForUndo(tasks)
            var restored = false
            try {
                restored = showUndo()
            } finally {
                withContext(NonCancellable) {
                    if (restored) repo.restoreDeletedTasks(deleted) else repo.discardDeletedTasks(deleted)
                }
            }
        }
    }

    // Context sheet actions.

    fun openContext(task: TaskEntity) = update { it.copy(contextTask = task) }

    fun dismissContext() = update { it.copy(contextTask = null) }

    fun toggleStar(task: TaskEntity) {
        appScope.launch { repo.toggleStarred(task.id) }
    }

    fun duplicateTask(task: TaskEntity, copySuffix: String) {
        appScope.launch {
            val subtasks = repo.subtasksOf(task.id).first()
            val attachments = repo.attachments(task.id)
            repo.duplicateTask(
                task.copy(
                    id = 0,
                    title = task.title + copySuffix,
                    completed = false,
                    completedAtEpochMs = 0,
                    calendarEventId = 0,
                    attachmentPath = "",
                    attachmentKind = "",
                ),
                subtasks,
                attachments.map { it.path to it.kind },
            )
        }
    }

    fun moveToTomorrow(task: TaskEntity, moveSeries: Boolean = false) {
        val date = uiState.value.today.plusDays(1)
        appScope.launch { repo.moveTaskToDate(task, date, moveSeries) }
    }

    fun moveTask(task: TaskEntity, delta: Int) {
        val list = uiState.value.todayTasks
        val index = list.indexOfFirst { it.id == task.id }
        val target = index + delta
        if (index < 0 || target !in list.indices) return
        reorder(TaskOrder.move(list, index, target).map { it.id })
    }

    fun reorder(orderedIds: List<Long>) {
        appScope.launch { repo.renumberSortOrder(orderedIds) }
    }

    /** The text a Share action sends for [task], with its subtasks. */
    suspend fun shareText(task: TaskEntity): String {
        val subtasks = repo.subtasksOf(task.id).first()
        return buildString {
            append(task.title)
            if (task.notes.isNotBlank()) append("\n").append(task.notes)
            append("\n").append(formatDate(LocalDate.ofEpochDay(task.dateEpochDay)))
            if (task.timeMinutes >= 0) append(" ").append(formatTimeMinutes(task.timeMinutes))
            subtasks.forEach { sub ->
                append("\n").append(if (sub.done) "- [x] " else "- [ ] ").append(sub.title)
            }
        }
    }

    // Quick add.

    fun openQuickAdd() = update { it.copy(quickAddOpen = true, quickAddText = "") }

    fun dismissQuickAdd() = update { it.copy(quickAddOpen = false, quickAddText = "") }

    fun setQuickAddText(text: String) = update { it.copy(quickAddText = text) }

    fun saveQuickAdd() {
        val state = uiState.value
        if (state.quickAddText.isBlank()) return
        val result = state.quickAddParsed ?: ParsedTask(state.quickAddText.trim(), state.today.toEpochDay())
        val categoryId = state.categories
            .firstOrNull { it.name.equals(result.categoryName, ignoreCase = true) }
            ?.id ?: 0L
        val nowMs = now()
        // A reminder whose trigger already passed would be silently dropped
        // when the alarm is scheduled, so the task is saved without it.
        val reminderPast = ReminderTime.isPast(
            result.dateEpochDay,
            result.timeMinutes,
            result.reminderMinutesBefore,
        )
        val task = TaskEntity(
            title = result.title,
            categoryId = categoryId,
            priority = result.priority,
            dateEpochDay = result.dateEpochDay,
            timeMinutes = result.timeMinutes,
            reminderMinutesBefore = if (reminderPast) -1 else result.reminderMinutesBefore,
            repeatType = result.repeatType,
            repeatInterval = result.repeatInterval,
            repeatWeekdays = result.repeatWeekdays,
            repeatAnchorDay = RepeatLogic.startAnchor(result.repeatType, LocalDate.ofEpochDay(result.dateEpochDay)),
            createdAtEpochMs = nowMs,
            updatedAtEpochMs = nowMs,
        )
        update { it.copy(quickAddOpen = false, quickAddText = "") }
        appScope.launch { repo.saveTask(task, emptyList(), emptyList()) }
    }

    fun quickAddMoreOptions(onMore: (ParsedTask) -> Unit) {
        val state = uiState.value
        if (state.quickAddText.isBlank()) return
        val base = state.quickAddParsed ?: ParsedTask(state.quickAddText.trim(), state.today.toEpochDay())
        dismissQuickAdd()
        onMore(base)
    }
}

private fun buildTodayState(
    today: LocalDate,
    tasks: List<TaskEntity>,
    categories: List<CategoryEntity>,
    settings: AppSettings,
    local: TodayLocal,
): TodayUiState {
    val byPriority = settings.todaySort == "PRIORITY"
    val todayEpochDay = today.toEpochDay()

    val overdue = tasks
        .filter { !it.completed && it.dateEpochDay < todayEpochDay }
        .sortedWith(
            if (byPriority) {
                compareByDescending<TaskEntity> { it.priority }.thenBy { it.dateEpochDay }.thenBy { it.id }
            } else {
                compareBy({ it.dateEpochDay }, { it.timeMinutes }, { it.id })
            },
        )

    val todayTasks = tasks
        .filter { it.dateEpochDay == todayEpochDay && (settings.showCompletedOnToday || !it.completed) }
        .sortedWith(
            if (byPriority) {
                compareBy<TaskEntity> { it.completed }
                    .thenByDescending { it.priority }
                    .thenBy { TaskOrder.timeRank(it.timeMinutes) }
                    .thenBy { it.id }
            } else {
                // Time first, then the manual order a drag wrote, so reordering
                // only changes the order inside one time slot.
                compareBy<TaskEntity> { it.completed }
                    .thenBy { TaskOrder.timeRank(it.timeMinutes) }
                    .thenBy { TaskOrder.manualRank(it.sortOrder) }
                    .thenBy { it.id }
            },
        )

    val query = local.query
    val searching = query.isNotBlank()
    val visible = when {
        searching -> tasks
            .filter {
                it.title.contains(query, ignoreCase = true) || it.notes.contains(query, ignoreCase = true)
            }
            .sortedBy { it.dateEpochDay }
        local.filter == TodayFilter.UPCOMING -> tasks
            .filter { !it.completed && it.dateEpochDay > todayEpochDay }
            .sortedBy { it.dateEpochDay }
        local.filter == TodayFilter.COMPLETED -> tasks
            .filter { it.completed }
            .sortedByDescending { it.completedAtEpochMs }
        local.filter == TodayFilter.STARRED -> tasks
            .filter { it.starred }
            .sortedBy { it.dateEpochDay }
        local.filter == TodayFilter.CATEGORY -> tasks
            .filter { it.categoryId == local.filterCategoryId }
            .sortedBy { it.dateEpochDay }
        else -> todayTasks
    }

    val smartOptions = SmartOptions(
        dates = settings.smartDates,
        times = settings.smartTimes,
        categories = settings.smartCategories,
        priority = settings.smartPriority,
        repeat = settings.smartRepeat,
    )
    val parsed = if (local.quickAddOpen && local.quickAddText.isNotBlank()) {
        SmartParser.parse(local.quickAddText, today, smartOptions)
    } else {
        null
    }

    return TodayUiState(
        today = today,
        tasks = tasks,
        categories = categories,
        filter = local.filter,
        filterCategoryId = local.filterCategoryId,
        query = query,
        searchOpen = local.searchOpen,
        byPriority = byPriority,
        selectedIds = local.selectedIds,
        pendingDelete = local.pendingDelete,
        contextTask = local.contextTask,
        confirmDeleteSelected = local.confirmDeleteSelected,
        confirmDeleteCompleted = local.confirmDeleteCompleted,
        quickAddOpen = local.quickAddOpen,
        quickAddText = local.quickAddText,
        quickAddParsed = parsed,
        quickAddReminderInPast = parsed != null && ReminderTime.isPast(
            parsed.dateEpochDay,
            parsed.timeMinutes,
            parsed.reminderMinutesBefore,
        ),
        categoryById = categories.associateBy { it.id },
        overdue = overdue,
        todayTasks = todayTasks,
        visibleTasks = visible,
        openTodayCount = tasks.count { !it.completed && it.dateEpochDay <= todayEpochDay },
        doneTodayCount = tasks.count { it.completed && it.dateEpochDay == todayEpochDay },
    )
}
