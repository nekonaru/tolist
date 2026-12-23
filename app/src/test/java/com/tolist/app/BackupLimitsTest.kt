package com.tolist.app

import com.tolist.app.domain.BackupLimits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The export and import limits must agree, so every export can be restored. */
class BackupLimitsTest {
    private val video = 25_000_000L

    @Test
    fun elevenVideosWouldNotBeRestorable() {
        // 11 x 25 MB is over the attachment total, so the export is refused
        // instead of producing a file the importer rejects.
        assertEquals(
            BackupLimits.ExportLimit.TOTAL_ATTACHMENTS,
            BackupLimits.exportLimit(List(11) { video }, 1_000L),
        )
    }

    @Test
    fun nineVideosFit() {
        assertNull(BackupLimits.exportLimit(List(9) { video }, 1_000L))
    }

    @Test
    fun oneFileOverThePerFileLimitIsRejected() {
        assertEquals(
            BackupLimits.ExportLimit.ATTACHMENT,
            BackupLimits.exportLimit(listOf(BackupLimits.MAX_ATTACHMENT_BYTES + 1), 0L),
        )
    }

    @Test
    fun aJsonOverTheJsonLimitIsRejected() {
        assertEquals(
            BackupLimits.ExportLimit.JSON,
            BackupLimits.exportLimit(emptyList(), BackupLimits.MAX_JSON_BYTES + 1),
        )
    }

    @Test
    fun jsonPlusAttachmentsMustFitTheWholeFile() {
        // Five files at the per-file limit already fill the attachment total,
        // so adding the largest JSON would make the file itself too big.
        assertEquals(
            BackupLimits.ExportLimit.BACKUP,
            BackupLimits.exportLimit(List(5) { BackupLimits.MAX_ATTACHMENT_BYTES }, BackupLimits.MAX_JSON_BYTES),
        )
    }

    @Test
    fun exactAttachmentBoundariesAreAccepted() {
        assertNull(BackupLimits.exportLimit(listOf(BackupLimits.MAX_ATTACHMENT_BYTES), 0L))
        assertNull(BackupLimits.exportLimit(emptyList(), BackupLimits.MAX_JSON_BYTES))
        // Six files of 50 MB are over the attachment total even though each
        // one alone is allowed.
        assertEquals(
            BackupLimits.ExportLimit.TOTAL_ATTACHMENTS,
            BackupLimits.exportLimit(List(6) { BackupLimits.MAX_ATTACHMENT_BYTES }, 0L),
        )
    }

    @Test
    fun anythingAcceptedForExportFitsEveryImportLimit() {
        // Sweep around each limit. Whenever export accepts a plan, the
        // importer's separate checks (file, JSON, per file, total) all hold.
        val sizes = listOf(
            0L,
            1L,
            video,
            BackupLimits.MAX_ATTACHMENT_BYTES,
            BackupLimits.MAX_ATTACHMENT_BYTES + 1,
            BackupLimits.MAX_TOTAL_ATTACHMENT_BYTES,
        )
        val jsons = listOf(0L, 1_000L, BackupLimits.MAX_JSON_BYTES, BackupLimits.MAX_JSON_BYTES + 1)
        for (first in sizes) {
            for (second in sizes) {
                for (json in jsons) {
                    val attachments = listOf(first, second)
                    if (BackupLimits.exportLimit(attachments, json) != null) continue
                    assertTrue("json $json", json <= BackupLimits.MAX_JSON_BYTES)
                    assertTrue("per file", attachments.all { it <= BackupLimits.MAX_ATTACHMENT_BYTES })
                    assertTrue("total", attachments.sum() <= BackupLimits.MAX_TOTAL_ATTACHMENT_BYTES)
                    assertTrue(
                        "file",
                        json + attachments.sum() + BackupLimits.ARCHIVE_OVERHEAD_BYTES <= BackupLimits.MAX_BACKUP_BYTES,
                    )
                }
            }
        }
    }
}
