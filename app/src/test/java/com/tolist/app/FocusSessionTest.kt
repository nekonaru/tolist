package com.tolist.app

import com.tolist.app.domain.FocusSessionLogic
import com.tolist.app.domain.FocusSessionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The focus timer is derived from the saved end time, not from a tick, so
 * these rules are what keep it correct after a tab switch, a lock or a
 * process death.
 */
class FocusSessionTest {
    private val start = 1_000_000L
    private val session = FocusSessionState(
        startedAtEpochMs = start,
        endAtEpochMs = start + 25 * 60_000L,
        remainingMs = 25 * 60_000L,
        paused = false,
        label = "Write",
        taskId = 7,
        plannedMinutes = 25,
    )

    @Test
    fun runningRemainingFollowsTheClock() {
        assertEquals(25 * 60_000L, FocusSessionLogic.remainingMs(session, start))
        assertEquals(15 * 60_000L, FocusSessionLogic.remainingMs(session, start + 10 * 60_000L))
        assertEquals(0L, FocusSessionLogic.remainingMs(session, start + 30 * 60_000L))
    }

    @Test
    fun pausedRemainingIgnoresTheClock() {
        val paused = session.copy(paused = true, remainingMs = 5 * 60_000L)
        assertEquals(5 * 60_000L, FocusSessionLogic.remainingMs(paused, start + 60 * 60_000L))
    }

    @Test
    fun onlyARunningSessionFinishes() {
        assertFalse(FocusSessionLogic.isFinished(session, start + 10 * 60_000L))
        assertTrue(FocusSessionLogic.isFinished(session, start + 25 * 60_000L))
        val paused = session.copy(paused = true, remainingMs = 0L)
        assertFalse(FocusSessionLogic.isFinished(paused, start + 25 * 60_000L))
    }

    @Test
    fun elapsedCountsUpAndCapsAtThePlan() {
        assertEquals(0, FocusSessionLogic.elapsedSeconds(session, start, completed = false))
        assertEquals(600, FocusSessionLogic.elapsedSeconds(session, start + 10 * 60_000L, completed = false))
        assertEquals(1500, FocusSessionLogic.elapsedSeconds(session, start + 40 * 60_000L, completed = false))
        // A completed session counts the whole plan even if the check is late.
        assertEquals(1500, FocusSessionLogic.elapsedSeconds(session, start + 40 * 60_000L, completed = true))
    }

    @Test
    fun progressRunsFromZeroToOne() {
        assertEquals(0f, FocusSessionLogic.progress(session, start), 0.0001f)
        assertEquals(0.5f, FocusSessionLogic.progress(session, start + 12 * 60_000L + 30_000L), 0.0001f)
        assertEquals(1f, FocusSessionLogic.progress(session, start + 25 * 60_000L), 0.0001f)
    }

    @Test
    fun resumeKeepsTheRemainingTime() {
        val paused = session.copy(paused = true, remainingMs = 4 * 60_000L)
        assertEquals(1_000_000L + 4 * 60_000L, FocusSessionLogic.endAtAfterResume(paused, 1_000_000L))
    }
}
