package com.tolist.app.domain

import java.time.Instant
import java.time.ZoneId

/**
 * When the home screen widgets should reload for a new day. ACTION_DATE_CHANGED
 * is not delivered to manifest receivers on modern Android, so the widgets
 * arm their own alarm instead.
 */
object WidgetClock {
    /** Five seconds after midnight, so the date has already changed. */
    const val MIDNIGHT_OFFSET_MS = 5_000L

    /** Epoch millis of the next midnight plus [MIDNIGHT_OFFSET_MS] after [nowMs] in [zone]. */
    fun nextMidnightMs(nowMs: Long, zone: ZoneId): Long {
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        return today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() + MIDNIGHT_OFFSET_MS
    }
}
