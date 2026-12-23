package com.tolist.app

import com.tolist.app.data.AppSettings
import com.tolist.app.data.CategoryEntity
import com.tolist.app.data.DeletedTask
import com.tolist.app.data.SubTaskEntity
import com.tolist.app.data.TaskAttachmentEntity
import com.tolist.app.data.TaskEntity
import com.tolist.app.data.TodayDataSource
import com.tolist.app.ui.COMPLETED_PAGE_SIZE
import com.tolist.app.ui.TodayFilter
import com.tolist.app.ui.TodaySectionKind
import com.tolist.app.ui.TodayViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/**
 * The Today ViewModel on its own: filtering, sorting, search, selection and the
 * quick add and delete state, with fake flows and no Android framework.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModelTest {
    private val mainDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val day = LocalDate.of(2026, 3, 10)

    private fun task(
        id: Long,
        title: String = "Task $id",
        notes: String = "",
        date: LocalDate = day,
        completed: Boolean = false,
        completedAt: Long = 0,
        timeMinutes: Int = -1,
        priority: Int = 1,
        sortOrder: Int = 0,
        starred: Boolean = false,
        categoryId: Long = 0,
    ) = TaskEntity(
        id = id,
        title = title,
        notes = notes,
        categoryId = categoryId,
        priority = priority,
        starred = starred,
        dateEpochDay = date.toEpochDay(),
        timeMinutes = timeMinutes,
        completed = completed,
        completedAtEpochMs = completedAt,
        sortOrder = sortOrder,
    )

    private fun TestScope.viewModel(fake: FakeTodayDataSource): TodayViewModel =
        TodayViewModel(
            repo = fake,
            appScope = CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
            now = { 42L },
        ).also { it.setToday(day) }

    @Test
    fun todaySegmentKeepsTodayAndListsOverdueApart() = runTest {
        val fake = FakeTodayDataSource()
        fake.tasks.value = listOf(
            task(1, timeMinutes = 600),
            task(2),
            task(3, completed = true, completedAt = 5),
            task(4, date = day.plusDays(1)),
            task(5, date = day.minusDays(1)),
        )
        val state = viewModel(fake).uiState.value

        assertEquals(listOf(1L, 2L, 3L), state.todayTasks.map { it.id })
        assertEquals(listOf(5L), state.overdue.map { it.id })
        assertEquals(3, state.openTodayCount)
        assertEquals(1, state.doneTodayCount)
        assertEquals(state.todayTasks, state.visibleTasks)
    }

    @Test
    fun segmentsFilterAndSortTheList() = runTest {
        val fake = FakeTodayDataSource()
        fake.tasks.value = listOf(
            task(1, date = day.plusDays(2)),
            task(2, date = day.plusDays(1)),
            task(3, completed = true, completedAt = 100),
            task(4, completed = true, completedAt = 200),
            task(5, starred = true, date = day.plusDays(3)),
            task(6, categoryId = 7),
        )
        val viewModel = viewModel(fake)

        viewModel.setFilter(TodayFilter.UPCOMING)
        assertEquals(listOf(2L, 1L, 5L), viewModel.uiState.value.visibleTasks.map { it.id })

        viewModel.setFilter(TodayFilter.COMPLETED)
        assertEquals(listOf(4L, 3L), viewModel.uiState.value.visibleTasks.map { it.id })

        viewModel.setFilter(TodayFilter.STARRED)
        assertEquals(listOf(5L), viewModel.uiState.value.visibleTasks.map { it.id })

        viewModel.setCategoryFilter(7)
        assertEquals(TodayFilter.CATEGORY, viewModel.uiState.value.filter)
        assertEquals(listOf(6L), viewModel.uiState.value.visibleTasks.map { it.id })
    }

    @Test
    fun prioritySortRanksOpenTasksAndTheChipSwitchesBack() = runTest {
        val fake = FakeTodayDataSource()
        fake.settings.value = AppSettings(todaySort = "PRIORITY")
        fake.tasks.value = listOf(
            task(1, priority = 1, timeMinutes = 100),
            task(2, priority = 3, timeMinutes = 900),
            task(3, priority = 2, timeMinutes = 200),
            task(4, completed = true, priority = 3, completedAt = 10),
        )
        val viewModel = viewModel(fake)
        val state = viewModel.uiState.value

        assertTrue(state.byPriority)
        assertEquals(listOf(2L, 3L, 1L, 4L), state.todayTasks.map { it.id })
        assertFalse(state.canReorder)

        viewModel.toggleSort()
        assertEquals("TIME", fake.settings.value.todaySort)
        assertFalse(viewModel.uiState.value.byPriority)
    }

    @Test
    fun manualOrderSortsInsideATimeSlot() = runTest {
        val fake = FakeTodayDataSource()
        fake.tasks.value = listOf(
            task(1, timeMinutes = 100, sortOrder = 2),
            task(2, timeMinutes = 100, sortOrder = 1),
            task(3, timeMinutes = 60, sortOrder = 9),
        )
        val state = viewModel(fake).uiState.value

        assertEquals(listOf(3L, 2L, 1L), state.todayTasks.map { it.id })
    }

    @Test
    fun searchMatchesTitleAndNotesThenClears() = runTest {
        val fake = FakeTodayDataSource()
        fake.tasks.value = listOf(
            task(1, title = "Buy milk", date = day.plusDays(2)),
            task(2, title = "Call mom", notes = "about milk", date = day.plusDays(1)),
            task(3, title = "Other"),
        )
        val viewModel = viewModel(fake)
        viewModel.openSearch()
        viewModel.setQuery("MILK")

        assertTrue(viewModel.uiState.value.searching)
        assertEquals(listOf(2L, 1L), viewModel.uiState.value.visibleTasks.map { it.id })
        assertFalse(viewModel.uiState.value.canReorder)

        viewModel.closeSearch()
        assertEquals("", viewModel.uiState.value.query)
        assertEquals(viewModel.uiState.value.todayTasks, viewModel.uiState.value.visibleTasks)
    }

    @Test
    fun selectionTogglesAndBulkCompleteClearsIt() = runTest {
        val fake = FakeTodayDataSource()
        fake.tasks.value = listOf(task(1), task(2), task(3))
        val viewModel = viewModel(fake)
        val first = viewModel.uiState.value.tasks.first { it.id == 1L }

        viewModel.toggleSelect(first)
        assertEquals(setOf(1L), viewModel.uiState.value.selectedIds)
        viewModel.toggleSelect(first)
        assertTrue(viewModel.uiState.value.selectedIds.isEmpty())

        viewModel.toggleSelect(first)
        viewModel.selectTask(viewModel.uiState.value.tasks.first { it.id == 2L })
        assertTrue(viewModel.uiState.value.selectionMode)
        assertFalse(viewModel.uiState.value.canReorder)

        var completed: List<TaskEntity>? = null
        viewModel.bulkComplete { completed = it }
        assertEquals(listOf(1L, 2L), completed?.map { it.id })
        assertTrue(viewModel.uiState.value.selectedIds.isEmpty())
    }

    @Test
    fun quickAddSavesParsedTaskAndCloses() = runTest {
        val fake = FakeTodayDataSource()
        fake.categories.value = listOf(CategoryEntity(id = 5, name = "Health", colorHex = 1L))
        val viewModel = viewModel(fake)
        viewModel.openQuickAdd()
        viewModel.setQuickAddText("Dentist tomorrow 9 am @Health")

        val parsed = viewModel.uiState.value.quickAddParsed
        assertEquals("Dentist", parsed?.title)

        viewModel.saveQuickAdd()
        val saved = fake.savedTasks.single()
        assertEquals("Dentist", saved.title)
        assertEquals(day.plusDays(1).toEpochDay(), saved.dateEpochDay)
        assertEquals(540, saved.timeMinutes)
        assertEquals(5L, saved.categoryId)
        assertEquals(42L, saved.createdAtEpochMs)
        assertFalse(viewModel.uiState.value.quickAddOpen)
    }

    @Test
    fun pendingDeleteRestoresOnUndoAndDiscardsOtherwise() = runTest {
        val fake = FakeTodayDataSource()
        fake.tasks.value = listOf(task(1), task(2))
        val viewModel = viewModel(fake)
        val first = viewModel.uiState.value.tasks.first { it.id == 1L }

        viewModel.requestDelete(first)
        assertEquals(first, viewModel.uiState.value.pendingDelete)

        viewModel.confirmPendingDelete { true }
        assertEquals(listOf(listOf(first)), fake.deletedBatches)
        assertEquals(1, fake.restored?.size)
        assertNull(fake.discarded)
        assertNull(viewModel.uiState.value.pendingDelete)

        viewModel.requestDelete(first)
        viewModel.confirmPendingDelete { false }
        assertEquals(2, fake.deletedBatches.size)
        assertEquals(1, fake.discarded?.size)
    }

    @Test
    fun moveTaskUpRenumbersTheTodayOrder() = runTest {
        val fake = FakeTodayDataSource()
        fake.tasks.value = listOf(
            task(1, timeMinutes = 100, sortOrder = 1),
            task(2, timeMinutes = 100, sortOrder = 2),
        )
        val viewModel = viewModel(fake)
        val second = viewModel.uiState.value.todayTasks.first { it.id == 2L }

        viewModel.moveTask(second, -1)
        assertEquals(listOf(2L, 1L), fake.renumbered)
    }

    @Test
    fun moveToTomorrowUsesTheStateDate() = runTest {
        val fake = FakeTodayDataSource()
        fake.tasks.value = listOf(task(1))
        val viewModel = viewModel(fake)

        viewModel.moveToTomorrow(viewModel.uiState.value.tasks.first())
        assertEquals(listOf(1L to day.plusDays(1)), fake.movedTo)
    }

    @Test
    fun todaySectionsGroupByTimeOfDayWithCompletedLast() = runTest {
        val fake = FakeTodayDataSource()
        fake.tasks.value = listOf(
            task(1, timeMinutes = 600),
            task(2, timeMinutes = 840),
            task(3, timeMinutes = 1140),
            task(4, timeMinutes = 60),
            task(5),
            task(6, completed = true, completedAt = 10, timeMinutes = 600),
            task(7, date = day.minusDays(1)),
        )
        val sections = viewModel(fake).uiState.value.todaySections

        assertEquals(
            listOf(
                TodaySectionKind.OVERDUE,
                TodaySectionKind.MORNING,
                TodaySectionKind.AFTERNOON,
                TodaySectionKind.EVENING,
                TodaySectionKind.NIGHT,
                TodaySectionKind.NO_TIME,
                TodaySectionKind.COMPLETED,
            ),
            sections.map { it.kind },
        )
        assertEquals(listOf(1L), sections.first { it.kind == TodaySectionKind.MORNING }.tasks.map { it.id })
        assertEquals(listOf(6L), sections.first { it.kind == TodaySectionKind.COMPLETED }.tasks.map { it.id })
    }

    @Test
    fun reorderModeGatesTheDragHandles() = runTest {
        val fake = FakeTodayDataSource()
        fake.tasks.value = listOf(task(1), task(2))
        val viewModel = viewModel(fake)

        assertFalse(viewModel.uiState.value.canReorder)
        viewModel.toggleReorderMode()
        assertTrue(viewModel.uiState.value.reorderMode)
        assertTrue(viewModel.uiState.value.canReorder)

        viewModel.setFilter(TodayFilter.UPCOMING)
        assertFalse(viewModel.uiState.value.reorderMode)
        assertFalse(viewModel.uiState.value.canReorder)
    }

    @Test
    fun completedShelfFoldsAndUnfolds() = runTest {
        val fake = FakeTodayDataSource()
        fake.tasks.value = listOf(task(1, completed = true, completedAt = 5))
        val viewModel = viewModel(fake)

        assertTrue(viewModel.uiState.value.completedExpanded)
        viewModel.toggleCompletedSection()
        assertFalse(viewModel.uiState.value.completedExpanded)
        viewModel.toggleCompletedSection()
        assertTrue(viewModel.uiState.value.completedExpanded)
    }

    @Test
    fun completedSegmentLoadsOnePageAtATime() = runTest {
        val fake = FakeTodayDataSource()
        fake.tasks.value = (1..250L).map { task(it, completed = true, completedAt = it) }
        val viewModel = viewModel(fake)
        viewModel.setFilter(TodayFilter.COMPLETED)

        assertEquals(COMPLETED_PAGE_SIZE, viewModel.uiState.value.visibleTasks.size)
        assertTrue(viewModel.uiState.value.completedHasMore)

        viewModel.loadMoreCompleted()
        assertEquals(2 * COMPLETED_PAGE_SIZE, viewModel.uiState.value.visibleTasks.size)
        assertEquals(2 * COMPLETED_PAGE_SIZE, fake.completedLimit)
        assertTrue(viewModel.uiState.value.completedHasMore)

        viewModel.loadMoreCompleted()
        assertEquals(250, viewModel.uiState.value.visibleTasks.size)
        assertFalse(viewModel.uiState.value.completedHasMore)
    }
}

private class FakeTodayDataSource : TodayDataSource {
    val tasks = MutableStateFlow<List<TaskEntity>>(emptyList())
    override val categories = MutableStateFlow<List<CategoryEntity>>(emptyList())
    override val settings = MutableStateFlow(AppSettings())

    val savedTasks = mutableListOf<TaskEntity>()
    val savedReminders = mutableListOf<List<Int>>()
    val deletedBatches = mutableListOf<List<TaskEntity>>()
    val movedTo = mutableListOf<Pair<Long, LocalDate>>()
    var restored: List<DeletedTask>? = null
    var discarded: List<DeletedTask>? = null
    var renumbered: List<Long>? = null
    var completedLimit = 0

    override fun tasksOnDay(day: Long, includeCompleted: Boolean): Flow<List<TaskEntity>> =
        tasks.map { list -> list.filter { it.dateEpochDay == day && (includeCompleted || !it.completed) } }

    override fun overdueTasks(day: Long): Flow<List<TaskEntity>> =
        tasks.map { list -> list.filter { !it.completed && it.dateEpochDay < day } }

    override fun upcomingTasks(day: Long): Flow<List<TaskEntity>> =
        tasks.map { list -> list.filter { !it.completed && it.dateEpochDay > day }.sortedBy { it.dateEpochDay } }

    override fun completedTasksPage(limit: Int): Flow<List<TaskEntity>> {
        completedLimit = limit
        return tasks.map { list ->
            list.filter { it.completed }.sortedByDescending { it.completedAtEpochMs }.take(limit)
        }
    }

    override fun starredTasks(): Flow<List<TaskEntity>> =
        tasks.map { list -> list.filter { it.starred }.sortedBy { it.dateEpochDay } }

    override fun tasksByCategory(categoryId: Long): Flow<List<TaskEntity>> =
        tasks.map { list -> list.filter { it.categoryId == categoryId }.sortedBy { it.dateEpochDay } }

    override fun matchingTasks(query: String): Flow<List<TaskEntity>> =
        tasks.map { list ->
            list.filter { it.title.contains(query, true) || it.notes.contains(query, true) }
                .sortedBy { it.dateEpochDay }
        }

    override fun openCountUpTo(day: Long): Flow<Int> =
        tasks.map { list -> list.count { !it.completed && it.dateEpochDay <= day } }

    override fun completedCountOn(day: Long): Flow<Int> =
        tasks.map { list -> list.count { it.completed && it.dateEpochDay == day } }

    override suspend fun setTodaySort(value: String) {
        settings.value = settings.value.copy(todaySort = value)
    }

    override suspend fun saveTask(
        task: TaskEntity,
        subtasks: List<SubTaskEntity>,
        attachments: List<Pair<String, String>>,
        reminders: List<Int>,
    ): Long {
        savedTasks += task
        savedReminders += reminders
        return 1L
    }

    override fun subtasksOf(taskId: Long): Flow<List<SubTaskEntity>> = flowOf(emptyList())

    override suspend fun attachments(taskId: Long): List<TaskAttachmentEntity> = emptyList()

    override suspend fun reminders(taskId: Long): List<Int> = emptyList()

    override suspend fun duplicateTask(
        task: TaskEntity,
        subtasks: List<SubTaskEntity>,
        attachments: List<Pair<String, String>>,
        reminders: List<Int>,
    ): Long = 1L

    override suspend fun toggleStarred(id: Long) = Unit

    override suspend fun moveTaskToDate(task: TaskEntity, date: LocalDate, moveSeries: Boolean) {
        movedTo += task.id to date
    }

    override suspend fun renumberSortOrder(orderedIds: List<Long>) {
        renumbered = orderedIds
    }

    override suspend fun deleteTasksForUndo(tasks: List<TaskEntity>): List<DeletedTask> {
        deletedBatches += tasks
        return tasks.map { DeletedTask(it, emptyList(), emptyList(), emptyList()) }
    }

    override suspend fun restoreDeletedTasks(deleted: List<DeletedTask>) {
        restored = deleted
    }

    override suspend fun discardDeletedTasks(deleted: List<DeletedTask>) {
        discarded = deleted
    }

    override suspend fun deleteCompletedTasks() = Unit
}
