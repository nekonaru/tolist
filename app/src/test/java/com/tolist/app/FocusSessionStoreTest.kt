package com.tolist.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.tolist.app.data.FocusSessionController
import com.tolist.app.domain.FocusSessionLogic
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The focus timer is stored outside the composition. A new controller reads
 * the same saved session, which is what a tab switch, a lock or process
 * death looks like from the screen's point of view.
 */
@RunWith(RobolectricTestRunner::class)
class FocusSessionStoreTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun aRunningSessionIsRestoredByANewController() = runTest {
        val first = FocusSessionController(context)
        first.clear()
        assertTrue(first.start(taskId = 3L, label = "Write", plannedMinutes = 25, nowMs = 1_000_000L))

        val restored = FocusSessionController(context).current()!!
        assertEquals(1_000_000L, restored.startedAtEpochMs)
        assertEquals(1_000_000L + 25 * 60_000L, restored.endAtEpochMs)
        assertEquals("Write", restored.label)
        assertEquals(3L, restored.taskId)
        assertEquals(25, restored.plannedMinutes)
        assertFalse(restored.paused)

        first.clear()
        assertNull(FocusSessionController(context).current())
    }

    @Test
    fun aSecondSessionCannotReplaceARunningOne() = runTest {
        val controller = FocusSessionController(context)
        controller.clear()
        assertTrue(controller.start(taskId = 0L, label = "First", plannedMinutes = 10, nowMs = 1_000L))
        // The end alarm of the first session must not be overwritten.
        assertFalse(controller.start(taskId = 0L, label = "Second", plannedMinutes = 10, nowMs = 2_000L))
        assertEquals("First", controller.current()?.label)
        controller.clear()
    }

    @Test
    fun pauseKeepsTheRemainingTimeAcrossARestore() = runTest {
        val controller = FocusSessionController(context)
        controller.clear()
        controller.start(taskId = 0L, label = "Read", plannedMinutes = 10, nowMs = 1_000L)
        controller.pause(nowMs = 1_000L + 3 * 60_000L)

        val restored = FocusSessionController(context).current()!!
        assertTrue(restored.paused)
        // The clock does not move a paused timer.
        assertEquals(7 * 60_000L, FocusSessionLogic.remainingMs(restored, 9_999_999L))
        controller.clear()
    }
}
