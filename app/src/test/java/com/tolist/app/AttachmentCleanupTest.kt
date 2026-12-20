package com.tolist.app

import com.tolist.app.domain.AttachmentCleanup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AttachmentCleanupTest {
    private val now = 10_000_000_000L
    private val window = AttachmentCleanup.SAFETY_WINDOW_MS

    @Test
    fun referencedFileIsKeptEvenWhenOld() {
        val old = now - window * 5
        val result = AttachmentCleanup.orphansToDelete(
            referencedPaths = setOf("/data/attachments/keep.jpg"),
            files = listOf(AttachmentCleanup.FileEntry("/data/attachments/keep.jpg", old)),
            nowMs = now,
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun unreferencedRecentFileIsKept() {
        val result = AttachmentCleanup.orphansToDelete(
            referencedPaths = emptySet(),
            files = listOf(AttachmentCleanup.FileEntry("/data/attachments/staged.jpg", now - window / 2)),
            nowMs = now,
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun unreferencedOldFileIsDeleted() {
        val result = AttachmentCleanup.orphansToDelete(
            referencedPaths = emptySet(),
            files = listOf(AttachmentCleanup.FileEntry("/data/attachments/orphan.jpg", now - window * 2)),
            nowMs = now,
        )
        assertEquals(listOf("/data/attachments/orphan.jpg"), result)
    }

    @Test
    fun onlyUnreferencedOldFilesAreReturned() {
        val result = AttachmentCleanup.orphansToDelete(
            referencedPaths = setOf("/data/attachments/keep.jpg"),
            files = listOf(
                AttachmentCleanup.FileEntry("/data/attachments/keep.jpg", now - window * 3),
                AttachmentCleanup.FileEntry("/data/attachments/recent.jpg", now - 1_000L),
                AttachmentCleanup.FileEntry("/data/attachments/orphan.jpg", now - window * 3),
            ),
            nowMs = now,
        )
        assertEquals(listOf("/data/attachments/orphan.jpg"), result)
    }

    @Test
    fun futureTimestampIsTreatedAsRecent() {
        val result = AttachmentCleanup.orphansToDelete(
            referencedPaths = emptySet(),
            files = listOf(AttachmentCleanup.FileEntry("/data/attachments/skewed.jpg", now + window)),
            nowMs = now,
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun emptyInputsReturnNothing() {
        assertTrue(AttachmentCleanup.orphansToDelete(emptySet(), emptyList(), now).isEmpty())
        assertTrue(
            AttachmentCleanup.orphansToDelete(
                referencedPaths = setOf("/data/attachments/keep.jpg"),
                files = emptyList(),
                nowMs = now,
            ).isEmpty(),
        )
    }
}
