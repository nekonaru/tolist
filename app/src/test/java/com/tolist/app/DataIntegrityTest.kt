package com.tolist.app

import com.tolist.app.domain.BackupValidation
import com.tolist.app.domain.PinHashLogic
import com.tolist.app.domain.PinLockLogic
import com.tolist.app.domain.ReminderDedupe
import com.tolist.app.domain.RestoreFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DataIntegrityTest {
    // Backup JSON validation helpers.

    @Test
    fun backupDayRangeCoversOnlyRealDates() {
        assertTrue(BackupValidation.isValidDay(LocalDate.of(1900, 1, 1).toEpochDay()))
        assertTrue(BackupValidation.isValidDay(LocalDate.of(2200, 12, 31).toEpochDay()))
        assertFalse(BackupValidation.isValidDay(LocalDate.of(1899, 12, 31).toEpochDay()))
        assertFalse(BackupValidation.isValidDay(LocalDate.of(2201, 1, 1).toEpochDay()))
    }

    @Test
    fun backupFieldRangesMatchTheDatabase() {
        assertTrue(BackupValidation.isValidTime(-1))
        assertTrue(BackupValidation.isValidTime(0))
        assertTrue(BackupValidation.isValidTime(1439))
        assertFalse(BackupValidation.isValidTime(1440))
        assertFalse(BackupValidation.isValidTime(-2))

        assertTrue(BackupValidation.isValidReminder(-1))
        assertTrue(BackupValidation.isValidReminder(0))
        assertTrue(BackupValidation.isValidReminder(43200))
        assertFalse(BackupValidation.isValidReminder(43201))

        assertTrue(BackupValidation.isValidPriority(0))
        assertTrue(BackupValidation.isValidPriority(3))
        assertFalse(BackupValidation.isValidPriority(4))
        assertFalse(BackupValidation.isValidPriority(-1))

        assertTrue(BackupValidation.isValidRepeatInterval(1))
        assertTrue(BackupValidation.isValidRepeatInterval(366))
        assertFalse(BackupValidation.isValidRepeatInterval(0))
        assertFalse(BackupValidation.isValidRepeatInterval(367))

        assertTrue(BackupValidation.isValidWeekdays(0))
        assertTrue(BackupValidation.isValidWeekdays(127))
        assertFalse(BackupValidation.isValidWeekdays(128))
        assertFalse(BackupValidation.isValidWeekdays(-1))
    }

    @Test
    fun backupRepeatTypesMatchTheApp() {
        listOf("NONE", "DAILY", "WEEKLY", "MONTHLY", "YEARLY", "CUSTOM").forEach {
            assertTrue(BackupValidation.isValidRepeatType(it))
        }
        assertFalse(BackupValidation.isValidRepeatType("HOURLY"))
        assertFalse(BackupValidation.isValidRepeatType(""))
    }

    @Test
    fun attachmentNamesMustStayInOneFolder() {
        assertTrue(BackupValidation.isSafeAttachmentName("photo.jpg"))
        assertTrue(BackupValidation.isSafeAttachmentName("voice note 1.m4a"))
        assertFalse(BackupValidation.isSafeAttachmentName(""))
        assertFalse(BackupValidation.isSafeAttachmentName("   "))
        assertFalse(BackupValidation.isSafeAttachmentName(".hidden"))
        assertFalse(BackupValidation.isSafeAttachmentName("../escape.jpg"))
        assertFalse(BackupValidation.isSafeAttachmentName("sub/photo.jpg"))
        assertFalse(BackupValidation.isSafeAttachmentName("sub\\photo.jpg"))
    }

    @Test
    fun restoreRenamesCollidingAttachmentsInsteadOfOverwriting() {
        assertEquals("a.jpg", RestoreFiles.uniqueTargetName("a.jpg", emptySet()))
        assertEquals("a-1.jpg", RestoreFiles.uniqueTargetName("a.jpg", setOf("a.jpg")))
        assertEquals("a-2.jpg", RestoreFiles.uniqueTargetName("a.jpg", setOf("a.jpg", "a-1.jpg")))
        assertEquals("noext-1", RestoreFiles.uniqueTargetName("noext", setOf("noext")))
        assertEquals(
            "archive.tar-1.gz",
            RestoreFiles.uniqueTargetName("archive.tar.gz", setOf("archive.tar.gz")),
        )
    }

    @Test
    fun referencedNamesIgnoreBlankPaths() {
        assertEquals(
            setOf("a.jpg", "b.mp3"),
            RestoreFiles.referencedNames(listOf("/data/attachments/a.jpg", "", "/data/attachments/b.mp3")),
        )
        assertTrue(RestoreFiles.referencedNames(emptyList()).isEmpty())
    }

    // PIN lock timing and hash upgrade.

    @Test
    fun pinBackoffGrowsAndCaps() {
        assertEquals(0L, PinLockLogic.backoffMs(0))
        assertEquals(0L, PinLockLogic.backoffMs(PinLockLogic.FREE_ATTEMPTS))
        assertEquals(30_000L, PinLockLogic.backoffMs(PinLockLogic.FREE_ATTEMPTS + 1))
        assertEquals(60_000L, PinLockLogic.backoffMs(PinLockLogic.FREE_ATTEMPTS + 2))
        assertEquals(PinLockLogic.MAX_BACKOFF_MS, PinLockLogic.backoffMs(124))
        assertEquals(PinLockLogic.MAX_BACKOFF_MS, PinLockLogic.backoffMs(500))
    }

    @Test
    fun pinLockCountsDownOnTheMonotonicClock() {
        val anchorElapsed = 1_000_000L
        val anchorWall = 5_000_000L
        val deadline = anchorElapsed + 30_000L
        assertEquals(
            20_000L,
            PinLockLogic.remainingMs(
                deadlineElapsedMs = deadline,
                anchorElapsedMs = anchorElapsed,
                nowElapsedMs = anchorElapsed + 10_000L,
                anchorWallMs = anchorWall,
                nowWallMs = anchorWall + 10_000L,
            ),
        )
        assertEquals(
            0L,
            PinLockLogic.remainingMs(
                deadlineElapsedMs = deadline,
                anchorElapsedMs = anchorElapsed,
                nowElapsedMs = anchorElapsed + 60_000L,
                anchorWallMs = anchorWall,
                nowWallMs = anchorWall + 60_000L,
            ),
        )
        assertEquals(
            0L,
            PinLockLogic.remainingMs(0L, 0L, 0L, 0L, 0L),
        )
    }

    @Test
    fun movingTheWallClockForwardNeverShortensThePinLock() {
        val anchorElapsed = 1_000_000L
        val anchorWall = 5_000_000L
        val remaining = PinLockLogic.remainingMs(
            deadlineElapsedMs = anchorElapsed + 30_000L,
            anchorElapsedMs = anchorElapsed,
            nowElapsedMs = anchorElapsed + 1_000L,
            anchorWallMs = anchorWall,
            nowWallMs = anchorWall + 10L * 24L * 60L * 60L * 1000L,
        )
        assertTrue(remaining >= 29_000L)
    }

    @Test
    fun rebootKeepsAtLeastTheRemainingWait() {
        val remaining = PinLockLogic.remainingMs(
            deadlineElapsedMs = 1_030_000L,
            anchorElapsedMs = 1_000_000L,
            nowElapsedMs = 5_000L,
            anchorWallMs = 5_000_000L,
            nowWallMs = 5_100_000L,
        )
        assertEquals(30_000L, remaining)
    }

    @Test
    fun rebootWithTheClockMovedBackIsCapped() {
        val remaining = PinLockLogic.remainingMs(
            deadlineElapsedMs = 1_030_000L,
            anchorElapsedMs = 1_000_000L,
            nowElapsedMs = 5_000L,
            anchorWallMs = 5_000_000L,
            nowWallMs = 1_000_000L,
        )
        assertEquals(PinLockLogic.MAX_BACKOFF_MS, remaining)
    }

    @Test
    fun legacyPinHashIsUpgradedOnlyAfterAMatch() {
        assertFalse(PinHashLogic.isLegacy(""))
        assertTrue(PinHashLogic.isLegacy("9f86d081884c7d65"))
        assertFalse(PinHashLogic.isLegacy("pbkdf2:310000:aabb:ccdd"))
        assertTrue(PinHashLogic.shouldUpgrade("9f86d081884c7d65", matched = true))
        assertFalse(PinHashLogic.shouldUpgrade("9f86d081884c7d65", matched = false))
        assertFalse(PinHashLogic.shouldUpgrade("pbkdf2:310000:aabb:ccdd", matched = true))
    }

    // Reminder dedupe.

    @Test
    fun missedReminderWindowIsTheLastDay() {
        val now = 1_000_000_000L
        assertTrue(ReminderDedupe.isMissed(now, now))
        assertTrue(ReminderDedupe.isMissed(now - ReminderDedupe.MISSED_WINDOW_MS, now))
        assertFalse(ReminderDedupe.isMissed(now - ReminderDedupe.MISSED_WINDOW_MS - 1L, now))
        assertFalse(ReminderDedupe.isMissed(now + 1L, now))
        assertFalse(ReminderDedupe.isMissed(Long.MAX_VALUE, now))
    }

    @Test
    fun aReminderIsPostedAtMostOncePerTrigger() {
        assertTrue(ReminderDedupe.shouldPost(500L, 0L))
        assertTrue(ReminderDedupe.shouldPost(500L, 499L))
        assertFalse(ReminderDedupe.shouldPost(500L, 500L))
        assertFalse(ReminderDedupe.shouldPost(500L, 700L))
        assertFalse(ReminderDedupe.shouldPost(Long.MAX_VALUE, 0L))
    }
}
