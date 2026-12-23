package com.tolist.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.tolist.app.data.TaskEntity
import com.tolist.app.data.ToListDatabase
import com.tolist.app.data.ToListRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

/**
 * Runs the completion history against the real repository: a finished
 * occurrence is recorded, a reopen takes it back, and a bulk completion
 * records every task.
 */
@RunWith(RobolectricTestRunner::class)
class CompletionHistoryTest {
    private lateinit var context: Context
    private lateinit var repository: ToListRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        resetDatabaseSingleton()
        repository = ToListRepository(context)
    }

    @After
    fun tearDown() {
        resetDatabaseSingleton()
    }

    private fun resetDatabaseSingleton() {
        val field = ToListDatabase::class.java.getDeclaredField("instance")
        field.isAccessible = true
        (field.get(null) as? ToListDatabase)?.close()
        field.set(null, null)
    }

    @Test
    fun completingARepeatingTaskRecordsTheOccurrenceAndAdvances() = runTest {
        val db = repository.database()
        val taskId = db.taskDao().insert(
            TaskEntity(title = "Daily", dateEpochDay = LocalDate.now().toEpochDay(), repeatType = "DAILY"),
        )
        val task = db.taskDao().getById(taskId)!!

        repository.setTaskCompleted(task, true)

        val completion = db.taskCompletionDao().getByTask(taskId).single()
        assertEquals(task.dateEpochDay, completion.dateEpochDay)
        assertTrue(completion.completedAtEpochMs > 0L)
        val advanced = db.taskDao().getById(taskId)!!
        assertFalse(advanced.completed)
        assertTrue(advanced.dateEpochDay > task.dateEpochDay)
    }

    @Test
    fun completingANonRepeatingTaskRecordsItOnce() = runTest {
        val db = repository.database()
        val taskId = db.taskDao().insert(TaskEntity(title = "One off", dateEpochDay = 20_000))
        val task = db.taskDao().getById(taskId)!!

        repository.setTaskCompleted(task, true)
        // A second tap on a stale copy must not add another row.
        repository.setTaskCompleted(task, true)

        assertEquals(1, db.taskCompletionDao().getByTask(taskId).size)
    }

    @Test
    fun reopeningRemovesTheLatestCompletion() = runTest {
        val db = repository.database()
        val taskId = db.taskDao().insert(TaskEntity(title = "One off", dateEpochDay = 20_000))

        repository.setTaskCompleted(db.taskDao().getById(taskId)!!, true)
        assertEquals(1, db.taskCompletionDao().getByTask(taskId).size)

        repository.setTaskCompleted(db.taskDao().getById(taskId)!!, false)
        assertTrue(db.taskCompletionDao().getByTask(taskId).isEmpty())
    }

    @Test
    fun bulkCompleteRecordsEveryTask() = runTest {
        val db = repository.database()
        val firstId = db.taskDao().insert(TaskEntity(title = "First", dateEpochDay = 20_000))
        val secondId = db.taskDao().insert(
            TaskEntity(title = "Second", dateEpochDay = 20_001, repeatType = "WEEKLY"),
        )
        val picked = listOf(db.taskDao().getById(firstId)!!, db.taskDao().getById(secondId)!!)

        repository.bulkComplete(picked)

        assertEquals(1, db.taskCompletionDao().getByTask(firstId).size)
        assertEquals(1, db.taskCompletionDao().getByTask(secondId).size)
        assertEquals(20_001L, db.taskCompletionDao().getByTask(secondId).single().dateEpochDay)
    }

    @Test
    fun undoingADeleteRestoresTheHistory() = runTest {
        val db = repository.database()
        val taskId = db.taskDao().insert(TaskEntity(title = "Kept", dateEpochDay = 20_000))
        repository.setTaskCompleted(db.taskDao().getById(taskId)!!, true)
        val task = db.taskDao().getById(taskId)!!

        val deleted = repository.deleteTasksForUndo(listOf(task))
        // A delete only moves the row to the Trash, so its history waits with it.
        assertEquals(1, db.taskCompletionDao().getByTask(taskId).size)
        assertTrue(db.taskDao().observeTrashed().first().any { it.id == taskId })

        repository.restoreDeletedTasks(deleted)
        assertEquals(1, db.taskCompletionDao().getByTask(taskId).size)
        assertTrue(db.taskDao().observeTrashed().first().none { it.id == taskId })
    }
}
