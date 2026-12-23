package com.tolist.app

import androidx.lifecycle.SavedStateHandle
import com.tolist.app.data.CategoryEntity
import com.tolist.app.data.EditorDataSource
import com.tolist.app.data.SubTaskEntity
import com.tolist.app.data.TaskAttachmentEntity
import com.tolist.app.data.TaskCompletionEntity
import com.tolist.app.data.TaskEntity
import com.tolist.app.domain.ParsedTask
import com.tolist.app.ui.AttachmentError
import com.tolist.app.ui.EditorDraft
import com.tolist.app.ui.EditorEffect
import com.tolist.app.ui.EditorError
import com.tolist.app.ui.EditorViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * The editor ViewModel on its own: loading, validation, the save guard, the
 * dirty flag, and the subtask and attachment drafts, with fakes and no Android
 * framework.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EditorViewModelTest {
    private val mainDispatcher = UnconfinedTestDispatcher()
    private val day = LocalDate.of(2026, 3, 10)
    private val now = LocalDateTime.of(2026, 3, 10, 8, 0)

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun row(
        id: Long,
        title: String = "Task $id",
        notes: String = "",
        updatedAt: Long = 0,
    ) = TaskEntity(
        id = id,
        title = title,
        notes = notes,
        dateEpochDay = day.toEpochDay(),
        updatedAtEpochMs = updatedAt,
    )

    private fun TestScope.viewModel(
        fake: FakeEditorDataSource = FakeEditorDataSource(),
        handle: SavedStateHandle = SavedStateHandle(),
    ): EditorViewModel =
        EditorViewModel(
            repo = fake,
            savedStateHandle = handle,
            now = { now },
            today = { day },
        )

    /** What the framework keeps of a SavedStateHandle when the process dies. */
    private fun SavedStateHandle.afterProcessDeath(): SavedStateHandle {
        val restored = SavedStateHandle()
        keys().forEach { key -> restored[key] = get<Any>(key) }
        return restored
    }

    @Test
    fun newTaskStartsCleanAndTheDirtyFlagFollowsEdits() = runTest {
        val viewModel = viewModel()
        viewModel.open(0L)
        assertFalse(viewModel.uiState.value.dirty)

        viewModel.setTitle("Buy milk")
        assertTrue(viewModel.uiState.value.dirty)

        viewModel.setTitle("")
        assertFalse(viewModel.uiState.value.dirty)
    }

    @Test
    fun prefillSeedsTheFieldsAndKeepsTheSessionClean() = runTest {
        val viewModel = viewModel()
        val prefill = ParsedTask(
            title = "Dentist",
            dateEpochDay = day.plusDays(1).toEpochDay(),
            timeMinutes = 540,
            reminderMinutesBefore = 10,
            priority = 2,
            repeatType = "DAILY",
            repeatWeekdays = 3,
        )
        viewModel.open(0L, prefill = prefill)
        val state = viewModel.uiState.value

        assertEquals("Dentist", state.title)
        assertEquals(day.plusDays(1), state.date)
        assertTrue(state.hasTime)
        assertEquals(540, state.timeMinutes)
        assertEquals(listOf(10), state.reminders)
        assertEquals(2, state.priority)
        assertEquals("DAILY", state.repeatType)
        assertEquals(3, state.repeatWeekdays)
        assertFalse(state.dirty)
    }

    @Test
    fun presetDateIsUsedWhenThePrefillHasNone() = runTest {
        val viewModel = viewModel()
        viewModel.open(0L, presetDate = day.plusDays(2))
        assertEquals(day.plusDays(2), viewModel.uiState.value.date)
    }

    @Test
    fun prefillCategoryIsPickedOnceCategoriesArrive() = runTest {
        val fake = FakeEditorDataSource()
        fake.categories.value = listOf(CategoryEntity(id = 5, name = "Health", colorHex = 1L))
        val viewModel = viewModel(fake)
        viewModel.open(0L, prefill = ParsedTask("Dentist", day.toEpochDay(), categoryName = "health"))

        assertEquals(5L, viewModel.uiState.value.categoryId)
        assertFalse(viewModel.uiState.value.dirty)
    }

    @Test
    fun blankTitleIsRefused() = runTest {
        val fake = FakeEditorDataSource()
        val viewModel = viewModel(fake)
        viewModel.open(0L)
        viewModel.setTitle("   ")
        viewModel.save()

        assertEquals(EditorError.TITLE_REQUIRED, viewModel.uiState.value.error)
        assertTrue(fake.savedTasks.isEmpty())
    }

    @Test
    fun customRepeatNeedsAtLeastOneDay() = runTest {
        val fake = FakeEditorDataSource()
        val viewModel = viewModel(fake)
        viewModel.open(0L)
        viewModel.setTitle("Report")
        viewModel.setRepeatType("CUSTOM")
        // Choosing CUSTOM seeds today's weekday, so clear it again.
        viewModel.toggleWeekday(day.dayOfWeek)
        viewModel.save()

        assertEquals(EditorError.CUSTOM_DAYS_REQUIRED, viewModel.uiState.value.error)
        assertTrue(fake.savedTasks.isEmpty())
    }

    @Test
    fun reminderInThePastBlocksSave() = runTest {
        val fake = FakeEditorDataSource()
        val viewModel = viewModel(fake)
        viewModel.open(0L)
        viewModel.setTitle("Report")
        viewModel.setDate(day.minusDays(1))
        viewModel.setTime(10 * 60)
        viewModel.toggleReminder(0)
        viewModel.save()

        assertEquals(EditorError.REMINDER_PAST, viewModel.uiState.value.error)
        assertTrue(fake.savedTasks.isEmpty())
    }

    @Test
    fun remindersAreToggledAsAListAndSavedTogether() = runTest {
        val fake = FakeEditorDataSource()
        fake.tasks[7] = row(7)
        fake.reminderRows[7] = listOf(10)
        val viewModel = viewModel(fake)
        viewModel.open(7L)
        assertEquals(listOf(10), viewModel.uiState.value.reminders)

        // A chip adds its reminder, and tapping it again removes it.
        viewModel.toggleReminder(30)
        assertEquals(listOf(10, 30), viewModel.uiState.value.reminders)
        viewModel.toggleReminder(10)
        assertEquals(listOf(30), viewModel.uiState.value.reminders)

        viewModel.save()
        assertEquals(listOf(30), fake.savedReminders.single())
    }

    @Test
    fun saveWritesOneTaskWithSubtasksAndAttachmentsThenCloses() = runTest {
        val fake = FakeEditorDataSource()
        val viewModel = viewModel(fake)
        viewModel.open(0L)
        viewModel.setTitle("  Groceries  ")
        viewModel.setNotes("  list  ")
        viewModel.setPriority(2)
        viewModel.setNewSubText("  Milk  ")
        viewModel.addSubtask()
        viewModel.beginAttachmentCopy()
        viewModel.attachmentCopied("/files/a.m4a", "audio")
        viewModel.save()

        val saved = fake.savedTasks.single()
        assertEquals("Groceries", saved.title)
        assertEquals("list", saved.notes)
        assertEquals(2, saved.priority)
        assertEquals(day.toEpochDay(), saved.dateEpochDay)
        assertEquals(listOf("Milk"), fake.savedSubtasks.single().map { it.title })
        assertEquals(listOf("/files/a.m4a" to "audio"), fake.savedAttachments.single())
        assertEquals(EditorEffect.CLOSE, viewModel.effects.first())
    }

    @Test
    fun secondTapWhileSavingIsIgnored() = runTest {
        val fake = FakeEditorDataSource()
        fake.saveGate = CompletableDeferred()
        val viewModel = viewModel(fake)
        viewModel.open(0L)
        viewModel.setTitle("Report")

        viewModel.save()
        viewModel.save()
        assertEquals(1, fake.saveCalls)
        assertTrue(viewModel.uiState.value.saving)

        fake.saveGate?.complete(Unit)
        assertEquals(1, fake.savedTasks.size)
        assertEquals(EditorEffect.CLOSE, viewModel.effects.first())
    }

    @Test
    fun existingTaskLoadsFieldsDraftsAndHistory() = runTest {
        val fake = FakeEditorDataSource()
        fake.tasks[7] = row(7, title = "Report", notes = "Q1").copy(
            timeMinutes = 600,
            priority = 3,
            repeatType = "WEEKLY",
            repeatInterval = 2,
        )
        fake.subRows = listOf(SubTaskEntity(id = 1, taskId = 7, title = "Draft", done = true))
        fake.attachmentRows = listOf(TaskAttachmentEntity(id = 3, taskId = 7, path = "/files/a.jpg", kind = "image"))
        fake.completions.value = listOf(TaskCompletionEntity(id = 1, taskId = 7, dateEpochDay = day.toEpochDay()))

        val viewModel = viewModel(fake)
        viewModel.open(7L)
        val state = viewModel.uiState.value

        assertEquals("Report", state.title)
        assertEquals("Q1", state.notes)
        assertTrue(state.hasTime)
        assertEquals(600, state.timeMinutes)
        assertEquals(3, state.priority)
        assertEquals("WEEKLY", state.repeatType)
        assertEquals(2, state.repeatInterval)
        assertEquals(listOf("Draft" to true), state.subtasks.map { it.title to it.done })
        assertEquals(listOf("/files/a.jpg"), state.attachments.map { it.path })
        assertEquals(1, state.completions.size)
        assertFalse(state.dirty)
        assertEquals(row(7).id, state.existing?.id)
    }

    @Test
    fun saveIsRefusedWhenTheRowChangedElsewhere() = runTest {
        val fake = FakeEditorDataSource()
        fake.tasks[7] = row(7, updatedAt = 5)
        val viewModel = viewModel(fake)
        viewModel.open(7L)
        fake.tasks[7] = row(7, updatedAt = 9)

        viewModel.setTitle("New title")
        viewModel.save()

        assertTrue(viewModel.uiState.value.conflict)
        assertTrue(fake.savedTasks.isEmpty())
    }

    @Test
    fun saveReportsAMissingRowInsteadOfRecreatingIt() = runTest {
        val fake = FakeEditorDataSource()
        fake.tasks[7] = row(7)
        val viewModel = viewModel(fake)
        viewModel.open(7L)
        fake.tasks.remove(7)

        viewModel.save()

        assertEquals(EditorError.TASK_MISSING, viewModel.uiState.value.error)
        assertTrue(fake.savedTasks.isEmpty())
    }

    @Test
    fun subtasksAreAddedEditedToggledAndRemoved() = runTest {
        val viewModel = viewModel()
        viewModel.open(0L)
        viewModel.setNewSubText("  First  ")
        viewModel.addSubtask()

        val key = viewModel.uiState.value.subtasks.single().key
        assertEquals("First", viewModel.uiState.value.subtasks.single().title)
        assertEquals("", viewModel.uiState.value.newSubText)

        viewModel.setSubtaskTitle(key, "Second")
        viewModel.toggleSubtaskDone(key)
        assertEquals("Second", viewModel.uiState.value.subtasks.single().title)
        assertTrue(viewModel.uiState.value.subtasks.single().done)

        viewModel.removeSubtask(key)
        assertTrue(viewModel.uiState.value.subtasks.isEmpty())
    }

    @Test
    fun emptySubtaskTextIsNotAdded() = runTest {
        val viewModel = viewModel()
        viewModel.open(0L)
        viewModel.setNewSubText("   ")
        viewModel.addSubtask()
        assertTrue(viewModel.uiState.value.subtasks.isEmpty())
    }

    @Test
    fun imageCopyStagesTheCropSourceAndAddsTheAttachment() = runTest {
        val viewModel = viewModel()
        viewModel.open(0L)
        viewModel.beginAttachmentCopy()
        assertEquals(1, viewModel.uiState.value.copying)

        viewModel.imageCopied("/files/a.jpg")
        assertEquals(0, viewModel.uiState.value.copying)
        assertEquals("/files/a.jpg", viewModel.uiState.value.cropSource)

        viewModel.useOriginalCrop()
        assertNull(viewModel.uiState.value.cropSource)
        val draft = viewModel.uiState.value.attachments.single()
        assertEquals("/files/a.jpg", draft.path)
        assertEquals("image", draft.kind)

        viewModel.removeAttachment(draft.key)
        assertTrue(viewModel.uiState.value.attachments.isEmpty())
    }

    @Test
    fun cropDismissLeavesNoAttachmentAndTheCroppedFileWins() = runTest {
        val viewModel = viewModel()
        viewModel.open(0L)
        viewModel.beginAttachmentCopy()
        viewModel.imageCopied("/files/original.jpg")
        viewModel.cancelCrop()
        assertTrue(viewModel.uiState.value.attachments.isEmpty())

        viewModel.beginAttachmentCopy()
        viewModel.imageCopied("/files/original.jpg")
        viewModel.croppedImage("/files/cropped.jpg")
        assertEquals("/files/cropped.jpg", viewModel.uiState.value.attachments.single().path)
    }

    @Test
    fun attachmentFailureIsReportedAndClearsTheProgress() = runTest {
        val viewModel = viewModel()
        viewModel.open(0L)
        viewModel.beginAttachmentCopy()
        viewModel.attachmentCopyFailed(AttachmentError.TOO_LARGE)

        assertEquals(0, viewModel.uiState.value.copying)
        assertEquals(AttachmentError.TOO_LARGE, viewModel.uiState.value.attachError)
        assertTrue(viewModel.uiState.value.attachments.isEmpty())
    }

    @Test
    fun backClosesACleanEditorAndAsksFirstWhenDirty() = runTest {
        val viewModel = viewModel()
        viewModel.open(0L)
        viewModel.requestBack()
        assertEquals(EditorEffect.CLOSE, viewModel.effects.first())

        viewModel.open(0L)
        viewModel.setTitle("Draft")
        viewModel.requestBack()
        assertTrue(viewModel.uiState.value.confirmDiscard)

        viewModel.cancelDiscard()
        assertFalse(viewModel.uiState.value.confirmDiscard)
        viewModel.requestBack()
        viewModel.confirmDiscard()
        assertEquals(EditorEffect.CLOSE, viewModel.effects.first())
    }

    @Test
    fun reopeningTheSameTaskAfterClosingReloadsIt() = runTest {
        val fake = FakeEditorDataSource()
        fake.tasks[7] = row(7, title = "Report")
        val viewModel = viewModel(fake)
        viewModel.open(7L)
        viewModel.setTitle("Edited")

        // A recomposition with the same args keeps the draft.
        viewModel.open(7L)
        assertEquals("Edited", viewModel.uiState.value.title)

        viewModel.requestBack()
        viewModel.confirmDiscard()
        assertEquals(EditorEffect.CLOSE, viewModel.effects.first())
        viewModel.open(7L)
        assertEquals("Report", viewModel.uiState.value.title)
    }

    @Test
    fun duplicateCopiesTheDraftAndCloses() = runTest {
        val fake = FakeEditorDataSource()
        fake.tasks[7] = row(7, title = "Report")
        val viewModel = viewModel(fake)
        viewModel.open(7L)
        viewModel.setNewSubText("Part")
        viewModel.addSubtask()

        viewModel.duplicate(" (copy)")

        val copy = fake.duplicatedTasks.single()
        assertEquals(0L, copy.id)
        assertEquals("Report (copy)", copy.title)
        assertFalse(copy.completed)
        assertEquals(listOf("Part"), fake.duplicatedSubtasks.single().map { it.title })
        assertEquals(EditorEffect.CLOSE, viewModel.effects.first())
    }

    @Test
    fun shareTextCarriesTheDraft() = runTest {
        val viewModel = viewModel()
        viewModel.open(0L)
        viewModel.setTitle("Title")
        viewModel.setNotes("Notes")
        viewModel.setDate(day)
        viewModel.setTime(600)
        viewModel.setNewSubText("Sub")
        viewModel.addSubtask()

        val text = viewModel.shareText()

        assertTrue(text.startsWith("Title\nNotes\n"))
        assertTrue(text.contains(com.tolist.app.ui.formatDate(day)))
        assertTrue(text.contains(com.tolist.app.ui.formatTimeMinutes(600)))
        assertTrue(text.endsWith("\n- [ ] Sub"))
    }

    @Test
    fun deleteAsksFirstAndRemovesTheLoadedRow() = runTest {
        val fake = FakeEditorDataSource()
        fake.tasks[7] = row(7)
        val viewModel = viewModel(fake)
        viewModel.open(7L)

        viewModel.requestDelete()
        assertTrue(viewModel.uiState.value.confirmDelete)
        viewModel.confirmDelete()

        assertEquals(listOf(7L), fake.deletedTasks.map { it.id })
        assertEquals(EditorEffect.CLOSE, viewModel.effects.first())
    }

    @Test
    fun completingTheTaskUsesTheLatestRow() = runTest {
        val fake = FakeEditorDataSource()
        fake.tasks[7] = row(7, updatedAt = 5)
        val viewModel = viewModel(fake)
        viewModel.open(7L)

        var completed: TaskEntity? = null
        viewModel.toggleComplete { completed = it }

        assertEquals(7L, completed?.id)
        assertEquals(EditorEffect.CLOSE, viewModel.effects.first())
    }

    // The draft kept in the saved state across a process death.

    @Test
    fun draftFieldsComeBackAfterProcessDeath() = runTest {
        val handle = SavedStateHandle()
        val first = viewModel(handle = handle)
        first.open(0L)
        first.setTitle("Buy milk")
        first.setNotes("two liters")
        first.setPriority(3)
        first.toggleStar()
        first.setDate(day.plusDays(1))
        first.setTime(600)
        first.setDeadline(day.plusDays(2))
        first.toggleReminder(15)
        first.setRepeatType("WEEKLY")
        first.setRepeatInterval(2)
        first.setNewSubText("Bread")
        first.addSubtask()
        first.beginAttachmentCopy()
        first.attachmentCopied("/files/a.m4a", "audio")
        advanceUntilIdle()

        val second = viewModel(handle = handle.afterProcessDeath())
        second.open(0L)
        val state = second.uiState.value

        assertEquals("Buy milk", state.title)
        assertEquals("two liters", state.notes)
        assertEquals(3, state.priority)
        assertTrue(state.starred)
        assertEquals(day.plusDays(1), state.date)
        assertTrue(state.hasTime)
        assertEquals(600, state.timeMinutes)
        assertTrue(state.hasDeadline)
        assertEquals(day.plusDays(2), state.deadline)
        assertEquals(listOf(15), state.reminders)
        assertEquals("WEEKLY", state.repeatType)
        assertEquals(2, state.repeatInterval)
        assertEquals(listOf("Bread" to false), state.subtasks.map { it.title to it.done })
        assertEquals(listOf("/files/a.m4a" to "audio"), state.attachments.map { it.path to it.kind })
        assertTrue(state.dirty)
    }

    @Test
    fun draftOfAnotherTaskIsDropped() = runTest {
        val fake = FakeEditorDataSource()
        fake.tasks[7] = row(7, title = "Seven")
        fake.tasks[8] = row(8, title = "Eight")
        val handle = SavedStateHandle()
        val first = viewModel(fake, handle)
        first.open(7L)
        first.setTitle("Edited seven")
        advanceUntilIdle()
        val restoredHandle = handle.afterProcessDeath()

        val second = viewModel(fake, restoredHandle)
        second.open(8L)

        assertEquals("Eight", second.uiState.value.title)
        assertNull(EditorDraft.readFrom(restoredHandle))
    }

    @Test
    fun restoredDraftIsDirtyAgainstTheLoadedRow() = runTest {
        val fake = FakeEditorDataSource()
        fake.tasks[7] = row(7, title = "Report")
        val handle = SavedStateHandle()
        val first = viewModel(fake, handle)
        first.open(7L)
        first.setTitle("Edited")
        advanceUntilIdle()

        val other = FakeEditorDataSource()
        other.tasks[7] = row(7, title = "Report")
        val second = viewModel(other, handle.afterProcessDeath())
        second.open(7L)

        assertEquals("Edited", second.uiState.value.title)
        assertTrue(second.uiState.value.dirty)
    }

    @Test
    fun theDraftIsWrittenOnlyAfterTheDebounce() = runTest {
        val handle = SavedStateHandle()
        val viewModel = viewModel(handle = handle)
        viewModel.open(0L)
        viewModel.setTitle("Typed")

        advanceTimeBy(299)
        assertNull(EditorDraft.readFrom(handle))
        advanceTimeBy(2)
        assertEquals("Typed", EditorDraft.readFrom(handle)?.title)
    }

    @Test
    fun draftIsClearedAfterASave() = runTest {
        val handle = SavedStateHandle()
        val viewModel = viewModel(handle = handle)
        viewModel.open(0L)
        viewModel.setTitle("Keep me")
        advanceUntilIdle()
        assertNotNull(EditorDraft.readFrom(handle))

        viewModel.save()
        advanceUntilIdle()
        assertNull(EditorDraft.readFrom(handle))
    }

    @Test
    fun draftIsClearedAfterADiscard() = runTest {
        val handle = SavedStateHandle()
        val viewModel = viewModel(handle = handle)
        viewModel.open(0L)
        viewModel.setTitle("Throw away")
        advanceUntilIdle()

        viewModel.requestBack()
        viewModel.confirmDiscard()
        advanceUntilIdle()
        assertNull(EditorDraft.readFrom(handle))
    }
}

private class FakeEditorDataSource : EditorDataSource {
    override val categories = MutableStateFlow<List<CategoryEntity>>(emptyList())
    val completions = MutableStateFlow<List<TaskCompletionEntity>>(emptyList())
    val tasks = mutableMapOf<Long, TaskEntity>()
    val reminderRows = mutableMapOf<Long, List<Int>>()
    var subRows: List<SubTaskEntity> = emptyList()
    var attachmentRows: List<TaskAttachmentEntity> = emptyList()

    val savedTasks = mutableListOf<TaskEntity>()
    val savedSubtasks = mutableListOf<List<SubTaskEntity>>()
    val savedAttachments = mutableListOf<List<Pair<String, String>>>()
    val savedReminders = mutableListOf<List<Int>>()
    val duplicatedTasks = mutableListOf<TaskEntity>()
    val duplicatedSubtasks = mutableListOf<List<SubTaskEntity>>()
    val duplicatedReminders = mutableListOf<List<Int>>()
    val deletedTasks = mutableListOf<TaskEntity>()
    var saveCalls = 0
    var saveGate: CompletableDeferred<Unit>? = null

    override fun subtasksOf(taskId: Long): Flow<List<SubTaskEntity>> = flowOf(subRows)

    override fun completionsOf(taskId: Long): Flow<List<TaskCompletionEntity>> = completions

    override suspend fun getTask(id: Long): TaskEntity? = tasks[id]

    override suspend fun attachments(taskId: Long): List<TaskAttachmentEntity> = attachmentRows

    override suspend fun reminders(taskId: Long): List<Int> = reminderRows[taskId].orEmpty()

    override suspend fun saveTask(
        task: TaskEntity,
        subtasks: List<SubTaskEntity>,
        attachments: List<Pair<String, String>>,
        reminders: List<Int>,
    ): Long {
        saveCalls++
        saveGate?.await()
        savedTasks += task
        savedSubtasks += subtasks
        savedAttachments += attachments
        savedReminders += reminders
        return 1L
    }

    override suspend fun duplicateTask(
        task: TaskEntity,
        subtasks: List<SubTaskEntity>,
        attachments: List<Pair<String, String>>,
        reminders: List<Int>,
    ): Long {
        duplicatedTasks += task
        duplicatedSubtasks += subtasks
        duplicatedReminders += reminders
        return 1L
    }

    override suspend fun deleteTask(task: TaskEntity) {
        deletedTasks += task
        tasks.remove(task.id)
    }
}
