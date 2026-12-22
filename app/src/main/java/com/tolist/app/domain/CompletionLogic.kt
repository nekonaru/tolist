package com.tolist.app.domain

/**
 * Statistics over the stored completion history. Everything takes epoch
 * values and stays pure so the rules are testable on the JVM.
 *
 * A missed occurrence leaves no row, so a streak can only be a best effort:
 * it counts the latest completions backwards while the distance between two
 * of them still fits the repeat schedule.
 */
object CompletionStats {
    /** Distinct completion days, newest first. */
    fun distinctDescending(days: List<Long>): List<Long> = days.distinct().sortedDescending()

    /**
     * Longest distance in days between two scheduled occurrences of a repeat.
     * A shorter distance fits the schedule, a longer one means an occurrence
     * was skipped.
     */
    fun maxGapDays(repeatType: String, interval: Int, weekdaysBitmask: Int = 0): Long {
        val step = interval.coerceAtLeast(1).toLong()
        return when (repeatType) {
            "DAILY" -> step
            "WEEKLY" -> 7L * step
            // A month has 28 to 31 days and a year 365 or 366, so the widest
            // length is the tolerance.
            "MONTHLY" -> 31L * step
            "YEARLY" -> 366L * step
            "CUSTOM" -> {
                // Walk two weeks so the wrap from Sunday to Monday counts too,
                // and take the largest distance between two selected days.
                var maxGap = 0
                var lastSelected = -1
                for (index in 0 until 14) {
                    if (weekdaysBitmask and (1 shl (index % 7)) == 0) continue
                    if (lastSelected >= 0) {
                        val gap = index - lastSelected
                        if (gap > maxGap) maxGap = gap
                    }
                    lastSelected = index
                }
                if (maxGap == 0) 7L else maxGap.toLong()
            }
            else -> 0L
        }
    }

    /**
     * How many of the latest scheduled occurrences were completed in a row,
     * counted backwards from the newest one. Zero without history.
     */
    fun currentStreak(days: List<Long>, repeatType: String, interval: Int, weekdaysBitmask: Int = 0): Int {
        val ordered = distinctDescending(days)
        if (ordered.isEmpty()) return 0
        val maxGap = maxGapDays(repeatType, interval, weekdaysBitmask)
        if (maxGap <= 0L) return ordered.size
        var streak = 1
        for (index in 1 until ordered.size) {
            if (ordered[index - 1] - ordered[index] > maxGap) break
            streak++
        }
        return streak
    }

    /** How many of [timesMs] fall inside the range, both ends included. */
    fun countBetween(timesMs: List<Long>, fromEpochMs: Long, toEpochMs: Long): Int =
        if (fromEpochMs > toEpochMs) 0 else timesMs.count { it in fromEpochMs..toEpochMs }
}
