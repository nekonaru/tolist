package com.tolist.app.domain

/**
 * One focus timer that is running (or paused) right now. It is persisted, so
 * a tab switch, a lock or a process death cannot lose it: the end time is the
 * truth and the remaining time is always derived from the clock.
 */
data class FocusSessionState(
    val startedAtEpochMs: Long,
    val endAtEpochMs: Long,
    /** Leftover time saved when the session was paused. */
    val remainingMs: Long,
    val paused: Boolean,
    val label: String,
    val taskId: Long,
    val plannedMinutes: Int,
) {
    /** True while the timer still has time left or is paused. */
    fun isActive(nowMs: Long): Boolean = paused || endAtEpochMs > nowMs
}

/** Pure rules for the focus timer, shared by the UI, the store and the alarm. */
object FocusSessionLogic {
    fun remainingMs(session: FocusSessionState, nowMs: Long): Long =
        if (session.paused) {
            session.remainingMs.coerceAtLeast(0L)
        } else {
            (session.endAtEpochMs - nowMs).coerceAtLeast(0L)
        }

    /** True when a running session has reached its end. */
    fun isFinished(session: FocusSessionState, nowMs: Long): Boolean =
        !session.paused && remainingMs(session, nowMs) == 0L

    /**
     * Seconds actually spent, capped at the planned length. [completed] is
     * true when the timer ran to its end, so the whole plan counts even if
     * the clock check happens a moment later.
     */
    fun elapsedSeconds(session: FocusSessionState, nowMs: Long, completed: Boolean): Int {
        val planned = (session.plannedMinutes * 60).coerceAtLeast(0)
        if (completed) return planned
        val spent = planned - (remainingMs(session, nowMs) / 1000L).toInt()
        return spent.coerceIn(0, planned)
    }

    /** 0 at the start, 1 at the end, for the ring. */
    fun progress(session: FocusSessionState, nowMs: Long): Float {
        val total = session.plannedMinutes.toLong() * 60_000L
        if (total <= 0L) return 0f
        return (1f - remainingMs(session, nowMs).toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }

    /** The moment the session ends, for the alarm when it is resumed. */
    fun endAtAfterResume(session: FocusSessionState, nowMs: Long): Long =
        nowMs + remainingMs(session, nowMs)

    /**
     * The end tone plays once, and only when the timer finished by itself.
     * A manual finish and a tone that is already playing stay silent, so two
     * sounds never overlap.
     */
    fun shouldPlayEndTone(autoFinished: Boolean, alreadyPlaying: Boolean): Boolean =
        autoFinished && !alreadyPlaying
}
