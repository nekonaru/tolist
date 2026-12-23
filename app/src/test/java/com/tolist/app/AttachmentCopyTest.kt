package com.tolist.app

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.tolist.app.domain.AttachmentCopyResult
import com.tolist.app.ui.copyAttachment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream

/** A picked attachment reports success, size or read failures instead of null. */
@RunWith(RobolectricTestRunner::class)
class AttachmentCopyTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    private fun register(uri: Uri, input: InputStream) {
        shadowOf(context.contentResolver).registerInputStream(uri, input)
    }

    private fun attachmentFiles(): List<File> =
        File(context.filesDir, "attachments").listFiles()?.toList() ?: emptyList()

    @Test
    fun copiesAPickedFile() {
        val uri = Uri.parse("content://com.tolist.app.test/pick")
        register(uri, ByteArrayInputStream("hello attachment".toByteArray()))

        val result = copyAttachment(context, uri, "image")

        assertTrue(result is AttachmentCopyResult.Success)
        val path = (result as AttachmentCopyResult.Success).path
        assertEquals("hello attachment", File(path).readText())
    }

    @Test
    fun reportsATooLargeFileAndLeavesNothingBehind() {
        val uri = Uri.parse("content://com.tolist.app.test/large")
        register(uri, ByteArrayInputStream(ByteArray(100)))

        assertEquals(AttachmentCopyResult.TooLarge, copyAttachment(context, uri, "audio", maxBytes = 50))
        assertTrue(attachmentFiles().isEmpty())
    }

    @Test
    fun reportsAReadFailureAndLeavesNothingBehind() {
        val uri = Uri.parse("content://com.tolist.app.test/broken")
        register(
            uri,
            object : InputStream() {
                override fun read(): Int = throw IOException("unreadable")
            },
        )

        assertEquals(AttachmentCopyResult.ReadFailed, copyAttachment(context, uri, "video"))
        assertTrue(attachmentFiles().isEmpty())
    }

    @Test
    fun reportsAMissingStream() {
        val uri = Uri.parse("content://com.tolist.app.test/missing")
        assertEquals(AttachmentCopyResult.ReadFailed, copyAttachment(context, uri, "image"))
    }

    @Test
    fun reportsAnEmptyFile() {
        val uri = Uri.parse("content://com.tolist.app.test/empty")
        register(uri, ByteArrayInputStream(ByteArray(0)))
        assertEquals(AttachmentCopyResult.ReadFailed, copyAttachment(context, uri, "image"))
    }
}
