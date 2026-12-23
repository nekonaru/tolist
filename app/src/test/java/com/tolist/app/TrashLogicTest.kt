package com.tolist.app

import com.tolist.app.domain.TrashLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Trash retention decision: which rows the purge at app start removes. */
class TrashLogicTest {
    private val now = 1_700_000_000_000L
    private val day = 24L * 60L * 60L * 1000L

    @Test
    fun liveRowsNeverExpire() {
        assertFalse(TrashLogic.isExpired(0L, now))
        assertFalse(TrashLogic.isExpired(0L, Long.MAX_VALUE))
    }

    @Test
    fun aRowExactlyThirtyDaysOldExpires() {
        assertTrue(TrashLogic.isExpired(now - 30 * day, now))
    }

    @Test
    fun aRowJustInsideTheWindowSurvives() {
        assertFalse(TrashLogic.isExpired(now - 30 * day + 1, now))
        assertFalse(TrashLogic.isExpired(now - day, now))
    }

    @Test
    fun aDeletionInTheFutureSurvives() {
        // A clock change must never purge a row deleted "later".
        assertFalse(TrashLogic.isExpired(now + day, now))
    }

    @Test
    fun expiredIdsKeepsOnlyTheOldRows() {
        val rows = listOf(
            1L to now - 31 * day,
            2L to now - 10 * day,
            3L to now - 30 * day,
            4L to 0L,
        )
        assertEquals(listOf(1L, 3L), TrashLogic.expiredIds(rows, now))
    }

    @Test
    fun theCutoffIsTheWindowStart() {
        assertEquals(now - TrashLogic.RETENTION_MS, TrashLogic.expiryCutoff(now))
        assertEquals(30L, TrashLogic.RETENTION_DAYS)
    }
}
