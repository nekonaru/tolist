package com.tolist.app.domain

/**
 * Rules for delivering a reminder that was missed while the device was off.
 * A reminder is only posted once per trigger time, so a boot, a date change
 * or a second boot in the same day cannot post it again.
 */
object ReminderDedupe {
    /** How far back a missed reminder is still worth posting. */
    const val MISSED_WINDOW_MS: Long = 24L * 60L * 60L * 1000L

    /** True when [triggerMs] fired recently enough to be delivered late. */
    fun isMissed(triggerMs: Long, nowMs: Long, windowMs: Long = MISSED_WINDOW_MS): Boolean {
        if (triggerMs == Long.MAX_VALUE) return false
        return triggerMs in (nowMs - windowMs)..nowMs
    }

    /**
     * True when nothing has been posted for this task at or after [triggerMs].
     * [lastNotifiedMs] is the time of the last posted notification, so a snooze
     * that fired later also counts as already delivered.
     */
    fun shouldPost(triggerMs: Long, lastNotifiedMs: Long): Boolean {
        if (triggerMs == Long.MAX_VALUE) return false
        return lastNotifiedMs < triggerMs
    }
}
