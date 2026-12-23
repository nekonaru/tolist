package com.tolist.app

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.tolist.app.data.SubTaskEntity
import com.tolist.app.data.TaskEntity
import com.tolist.app.data.ToListDatabase
import com.tolist.app.data.ToListRepository
import com.tolist.app.reminder.NotifHelper
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate

/**
 * The data side of a completion: its notification is gone, and the undo puts
 * back the exact row, its subtasks and its history entry. Moving a repeating
 * task also has to say whether the anchor follows.
 */
@RunWith(RobolectricTestRunner::class)
class CompletionUndoTest {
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
    fun completingARepeatingTaskIsUndoneExactly() = runTest {
        val db = repository.database()
        val day = LocalDate.now().toEpochDay()
        val id = db.taskDao().insert(
            TaskEntity(title = "Daily", dateEpochDay = day, repeatType = "DAILY", repeatAnchorDay = 1),
        )
        db.subTaskDao().insert(SubTaskEntity(taskId = id, title = "Step", done = true))
        val before = db.taskDao().getById(id)!!

        val snapshot = repository.setTaskCompleted(before, true)!!

        val advanced = db.taskDao().getById(id)!!
        assertEquals(day + 1, advanced.dateEpochDay)
        assertFalse(advanced.completed)
        assertEquals(1, db.taskCompletionDao().getByTask(id).size)

        repository.undoCompletion(listOf(snapshot))

        val restored = db.taskDao().getById(id)!!
        assertEquals(day, restored.dateEpochDay)
        assertFalse(restored.completed)
        assertEquals(0L, restored.completedAtEpochMs)
        assertTrue(db.taskCompletionDao().getByTask(id).isEmpty())
        assertTrue(db.subTaskDao().getByTask(id).single().done)
    }

    @Test
    fun completingATaskRemovesItsNotification() = runTest {
        val db = repository.database()
        val id = db.taskDao().insert(TaskEntity(title = "Call", dateEpochDay = LocalDate.now().toEpochDay()))
        val task = db.taskDao().getById(id)!!
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        NotifHelper.showTaskNotification(context, task, snoozeMinutes = 10, soundUris = "" to "")

        assertEquals(1, shadowOf(manager).allNotifications.size)

        repository.setTaskCompleted(task, true)

        assertEquals(0, shadowOf(manager).allNotifications.size)
    }

    @Test
    fun movingAWholeSeriesReanchorsTheMonthDay() = runTest {
        val db = repository.database()
        val id = db.taskDao().insert(
            TaskEntity(
                title = "Rent",
                dateEpochDay = LocalDate.of(2026, 1, 31).toEpochDay(),
                repeatType = "MONTHLY",
                repeatAnchorDay = 31,
            ),
        )
        repository.moveTaskToDate(db.taskDao().getById(id)!!, LocalDate.of(2026, 6, 15), moveSeries = true)
        assertEquals(15, db.taskDao().getById(id)!!.repeatAnchorDay)

        repository.moveTaskToDate(db.taskDao().getById(id)!!, LocalDate.of(2026, 6, 16), moveSeries = false)
        assertEquals(15, db.taskDao().getById(id)!!.repeatAnchorDay)
    }
}
