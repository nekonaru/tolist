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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** The segment a Today list is showing, or CATEGORY with its chip id. */
enum class TodayFilter { TODAY, UPCOMING, COMPLETED, STARRED, CATEGORY }

/** The time-of-day group a Today row belongs to, or the finished shelf. */
enum class TodaySectionKind { OVERDUE, MORNING, AFTERNOON, EVENING, NIGHT, NO_TIME, COMPLETED }

/** One titled group of the Today list. */
data class TodaySection(val kind: TodaySectionKind, val tasks: List<TaskEntity>)

/** How many completed tasks one page holds. */
const val COMPLETED_PAGE_SIZE = 100

/**
 * Everything the Today screen draws, as one immutable value. The database rows
 * and counts come first; the lists below them are already filtered by the
 * database, so a composable never filters the task table on its own.
 */
data class TodayUiState(
    val today: LocalDate = LocalDate.now(),
    /** Every row the screen has shown, for selection and the bulk actions. */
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
    val todaySections: List<TodaySection> = emptyList(),
    val completedExpanded: Boolean = true,
    val reorderMode: Boolean = false,
    val visibleTasks: List<TaskEntity> = emptyList(),
    val completedHasMore: Boolean = false,
    val openTodayCount: Int = 0,
    val doneTodayCount: Int = 0,
) {
    val searching: Boolean get() = query.isNotBlank()

    val selectionMode: Boolean get() = selectedIds.isNotEmpty()

    /**
     * Dragging only makes sense on the plain Today list while reorder mode is
     * on, where time order (with the manual order inside a time slot) is the
     * sort and no row is selected.
     */
    val canReorder: Boolean
        get() = reorderMode && filter == TodayFilter.TODAY && !searching && !byPriority && selectedIds.isEmpty()
}

/** The mutable part of the screen, kept apart from the queried rows. */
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
    val completedLimit: Int = COMPLETED_PAGE_SIZE,
    val completedExpanded: Boolean = true,
    val reorderMode: Boolean = false,
)

/**
 * The inputs that decide which queries run, so opening a dialog or selecting
 * a row never reopens them.
 */
private data class TodayQuery(
    val today: LocalDate,
    val filter: TodayFilter,
    val filterCategoryId: Long,
    val query: String,
    val completedLimit: Int,
)

/** The rows and counts the database returned for one [TodayQuery]. */
private data class TodayRows(
    val todayTasks: List<TaskEntity> = emptyList(),
    val overdue: List<TaskEntity> = emptyList(),
    val visible: List<TaskEntity> = emptyList(),
    val openTodayCount: Int = 0,
    val doneTodayCount: Int = 0,
)

/**
 * Owns the Today screen's state and logic: filtering, sorting, search,
 * selection, quick add and the context actions. Each list is one database
 * query, so the screen never filters the whole task table, and every data
 * write runs on the repository's app scope so leaving the tab never cancels it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModel(
    private val repo: TodayDataSource,
    private val appScope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val local = MutableStateFlow(TodayLocal(today = LocalDate.now()))

    private val queryInputs = local
        .map { TodayQuery(it.today, it.filter, it.filterCategoryId, it.query, it.completedLimit) }
        .distinctUntilChanged()

    /** The rows each list shows, loaded by the database instead of filtered here. */
    private val rows: Flow<TodayRows> = combine(queryInputs, repo.settings) { query, settings ->
        query to settings
    }.flatMapLatest { (query, settings) ->
        val day = query.today.toEpochDay()
        val byPriority = settings.todaySort == "PRIORITY"
        val todayFlow = repo.tasksOnDay(day, settings.showCompletedOnToday)
        // The segment query, or null while the plain Today list is shown.
        val segmentFlow: Flow<List<TaskEntity>?> = when {
            query.query.isNotBlank() -> repo.matchingTasks(query.query)
            query.filter == TodayFilter.UPCOMING -> repo.upcomingTasks(day)
            query.filter == TodayFilter.COMPLETED -> repo.completedTasksPage(query.completedLimit)
            query.filter == TodayFilter.STARRED -> repo.starredTasks()
            query.filter == TodayFilter.CATEGORY -> repo.tasksByCategory(query.filterCategoryId)
            else -> flowOf(null)
        }
        combine(
            todayFlow,
            repo.overdueTasks(day),
            segmentFlow,
            repo.openCountUpTo(day),
            repo.completedCountOn(day),
        ) { todayTasks, overdue, segment, openCount, doneCount ->
            val sortedToday = sortToday(todayTasks, byPriority)
            TodayRows(
                todayTasks = sortedToday,
                overdue = sortOverdue(overdue, byPriority),
                visible = segment ?: sortedToday,
                openTodayCount = openCount,
                doneTodayCount = doneCount,
            )
        }
    }

    val uiState: StateFlow<TodayUiState> = combine(
        rows,
        local,
        repo.categories,
        repo.settings,
    ) { rows, current, categories, settings ->
        buildTodayState(current, categories, settings, rows)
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

    fun setFilter(filter: TodayFilter) = update { it.copy(filter = filter, reorderMode = false) }

    fun setCategoryFilter(categoryId: Long) =
        update { it.copy(filter = TodayFilter.CATEGORY, filterCategoryId = categoryId, reorderMode = false) }

    /** Opens or closes the drag handles on the plain Today list. */
    fun toggleReorderMode() = update { it.copy(reorderMode = !it.reorderMode) }

    /** Opens or closes the finished shelf under the Today list. */
    fun toggleCompletedSection() = update { it.copy(completedExpanded = !it.completedExpanded) }

    /** Asks for the next page of the Completed segment. */
    fun loadMoreCompleted() = update { it.copy(completedLimit = it.completedLimit + COMPLETED_PAGE_SIZE) }

    fun toggleSort() {
        val next = if (uiState.value.byPriority) "TIME" else "PRIORITY"
        // The drag handles only exist in the time order, so a sort switch
        // leaves reorder mode.
        update { it.copy(reorderMode = false) }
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
        update { it.copy(confirmDeleteCompleted = false, completedLimit = COMPLETED_PAGE_SIZE) }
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
            val reminders = repo.reminders(task.id)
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
                reminders,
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

    /** Opens the quick add sheet with [text] already typed, for a share. */
    fun openQuickAddWithText(text: String) = update {
        it.copy(quickAddOpen = true, quickAddText = text)
    }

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
        val reminders = if (reminderPast || result.reminderMinutesBefore < 0) {
            emptyList()
        } else {
            listOf(result.reminderMinutesBefore)
        }
        appScope.launch { repo.saveTask(task, emptyList(), emptyList(), reminders) }
    }

    fun quickAddMoreOptions(onMore: (ParsedTask) -> Unit) {
        val state = uiState.value
        if (state.quickAddText.isBlank()) return
        val base = state.quickAddParsed ?: ParsedTask(state.quickAddText.trim(), state.today.toEpochDay())
        dismissQuickAdd()
        onMore(base)
    }
}

/**
 * The time-of-day group for a task with [timeMinutes], or NO_TIME when it has
 * none. Morning is 5 to 11, afternoon 12 to 16, evening 17 to 22, and the rest
 * counts as night.
 */
fun todaySectionOf(timeMinutes: Int): TodaySectionKind = when {
    timeMinutes < 0 -> TodaySectionKind.NO_TIME
    timeMinutes / 60 in 5..11 -> TodaySectionKind.MORNING
    timeMinutes / 60 in 12..16 -> TodaySectionKind.AFTERNOON
    timeMinutes / 60 in 17..22 -> TodaySectionKind.EVENING
    else -> TodaySectionKind.NIGHT
}

/**
 * Groups the Today rows in reading order: overdue first, then the open tasks by
 * time of day (morning, afternoon, evening, night, no time), then finished ones
 * under one Completed section. The order inside each group is kept as given.
 */
fun groupTodaySections(overdue: List<TaskEntity>, todayTasks: List<TaskEntity>): List<TodaySection> {
    val sections = mutableListOf<TodaySection>()
    if (overdue.isNotEmpty()) sections += TodaySection(TodaySectionKind.OVERDUE, overdue)
    val open = todayTasks.filter { !it.completed }
    listOf(
        TodaySectionKind.MORNING,
        TodaySectionKind.AFTERNOON,
        TodaySectionKind.EVENING,
        TodaySectionKind.NIGHT,
        TodaySectionKind.NO_TIME,
    ).forEach { kind ->
        val tasks = open.filter { todaySectionOf(it.timeMinutes) == kind }
        if (tasks.isNotEmpty()) sections += TodaySection(kind, tasks)
    }
    val completed = todayTasks.filter { it.completed }
    if (completed.isNotEmpty()) sections += TodaySection(TodaySectionKind.COMPLETED, completed)
    return sections
}

/** The Today list order, exactly as [TaskOrder] defines it. */
private fun sortToday(tasks: List<TaskEntity>, byPriority: Boolean): List<TaskEntity> = tasks.sortedWith(
    if (byPriority) {
        compareBy<TaskEntity> { it.completed }
            .thenByDescending { it.priority }
            .thenBy { TaskOrder.timeRank(it.timeMinutes) }
            .thenBy { it.id }
    } else {
        // Time first, then the manual order a drag wrote, so reordering only
        // changes the order inside one time slot.
        compareBy<TaskEntity> { it.completed }
            .thenBy { TaskOrder.timeRank(it.timeMinutes) }
            .thenBy { TaskOrder.manualRank(it.sortOrder) }
            .thenBy { it.id }
    },
)

private fun sortOverdue(tasks: List<TaskEntity>, byPriority: Boolean): List<TaskEntity> = tasks.sortedWith(
    if (byPriority) {
        compareByDescending<TaskEntity> { it.priority }.thenBy { it.dateEpochDay }.thenBy { it.id }
    } else {
        compareBy({ it.dateEpochDay }, { it.timeMinutes }, { it.id })
    },
)

private fun buildTodayState(
    local: TodayLocal,
    categories: List<CategoryEntity>,
    settings: AppSettings,
    rows: TodayRows,
): TodayUiState {
    val today = local.today
    val query = local.query
    val searching = query.isNotBlank()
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
        // Every shown row, so a selected task can still be found when a
        // segment switch takes it off the list.
        tasks = (rows.overdue + rows.todayTasks + rows.visible).distinctBy { it.id },
        categories = categories,
        filter = local.filter,
        filterCategoryId = local.filterCategoryId,
        query = query,
        searchOpen = local.searchOpen,
        byPriority = settings.todaySort == "PRIORITY",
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
        overdue = rows.overdue,
        todayTasks = rows.todayTasks,
        todaySections = groupTodaySections(rows.overdue, rows.todayTasks),
        completedExpanded = local.completedExpanded,
        reorderMode = local.reorderMode,
        visibleTasks = rows.visible,
        completedHasMore = local.filter == TodayFilter.COMPLETED && !searching &&
            rows.visible.size >= local.completedLimit,
        openTodayCount = rows.openTodayCount,
        doneTodayCount = rows.doneTodayCount,
    )
}

