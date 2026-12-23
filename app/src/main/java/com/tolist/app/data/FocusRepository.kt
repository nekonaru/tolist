package com.tolist.app.data

import kotlinx.coroutines.flow.Flow

/** The focus domain: finished focus sessions and their history. */
class FocusRepository(private val db: ToListDatabase) {
    val focusSessions: Flow<List<FocusSessionEntity>> = db.focusSessionDao().observeRecent()

    /** Sessions finished inside one window, for the statistics screen. */
    fun sessionsBetween(fromMs: Long, toMs: Long): Flow<List<FocusSessionEntity>> =
        db.focusSessionDao().observeBetween(fromMs, toMs)

    /**
     * Records a focus session once per start time. The unique index on
     * startedAtEpochMs makes a duplicate from the timer screen and the alarm
     * receiver impossible, so one finished session is never counted twice.
     * Returns true when the row was written.
     */
    suspend fun insertFocusSessionOnce(
        startedAtEpochMs: Long,
        label: String,
        plannedMinutes: Int,
        elapsedSeconds: Int,
        finishedAtEpochMs: Long,
        completed: Boolean,
    ): Boolean {
        if (startedAtEpochMs <= 0L) return false
        return db.focusSessionDao().insertOnce(
            FocusSessionEntity(
                label = label,
                plannedMinutes = plannedMinutes,
                elapsedSeconds = elapsedSeconds,
                startedAtEpochMs = startedAtEpochMs,
                finishedAtEpochMs = finishedAtEpochMs,
                completed = completed,
            ),
        ) != -1L
    }

    suspend fun deleteFocusSession(id: Long) {
        db.focusSessionDao().deleteById(id)
    }
}
