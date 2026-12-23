package com.tolist.app

import androidx.lifecycle.SavedStateHandle
import com.tolist.app.ui.EditorDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The editor draft encoding on its own: what round-trips through the saved
 * state, which draft applies to which task, and what clearing leaves behind.
 */
class EditorDraftTest {
    private fun sample(taskId: Long = 7) = EditorDraft(
        taskId = taskId,
        title = "Buy milk",
        notes = "Two liters",
        categoryId = 2,
        priority = 3,
        starred = true,
        dateEpochDay = 20_000,
        hasTime = true,
        timeMinutes = 600,
        hasDeadline = true,
        deadlineEpochDay = 20_001,
        reminders = listOf(15, 60),
        repeatType = "WEEKLY",
        repeatInterval = 2,
        repeatWeekdays = 5,
        subtasks = listOf("Bread" to false, "Eggs" to true),
        attachments = listOf("/files/a.jpg" to "image", "/files/b.m4a" to "audio"),
    )

    @Test
    fun draftRoundTripsThroughTheSavedState() {
        val handle = SavedStateHandle()
        sample().writeTo(handle)
        assertEquals(sample(), EditorDraft.readFrom(handle))
    }

    @Test
    fun nothingIsReadWhenNoDraftWasWritten() {
        assertNull(EditorDraft.readFrom(SavedStateHandle()))
    }

    @Test
    fun aDraftOnlyAppliesToItsOwnTask() {
        val draft = sample(taskId = 7)
        assertEquals(draft, EditorDraft.forTask(7, draft))
        assertNull(EditorDraft.forTask(8, draft))
        assertNull(EditorDraft.forTask(7, null))
    }

    @Test
    fun clearRemovesEveryStoredKey() {
        val handle = SavedStateHandle()
        sample().writeTo(handle)
        EditorDraft.clearFrom(handle)

        assertTrue(handle.keys().isEmpty())
        assertNull(EditorDraft.readFrom(handle))
    }

    @Test
    fun separatorsInsideTitlesAndPathsSurvive() {
        val draft = sample().copy(
            subtasks = listOf("a|b" to true),
            attachments = listOf("/files/odd|name.jpg" to "image"),
        )
        val handle = SavedStateHandle()
        draft.writeTo(handle)

        assertEquals(draft, EditorDraft.readFrom(handle))
    }
}
