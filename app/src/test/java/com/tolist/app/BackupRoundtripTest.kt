package com.tolist.app

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.tolist.app.data.CategoryEntity
import com.tolist.app.data.HabitEntity
import com.tolist.app.data.HabitLogEntity
import com.tolist.app.data.NoteEntity
import com.tolist.app.data.SubTaskEntity
import com.tolist.app.data.TaskAttachmentEntity
import com.tolist.app.data.TaskCompletionEntity
import com.tolist.app.data.TaskEntity
import com.tolist.app.data.TaskReminderEntity
import com.tolist.app.data.TemplateEntity
import com.tolist.app.data.ToListDatabase
import com.tolist.app.data.ToListRepository
import com.tolist.app.domain.BackupLimits
import com.tolist.app.domain.BackupTooLargeException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.time.LocalDate

/**
 * Round trips the real backup code: fill every table, export the ZIP, wipe the
 * database, import it again and compare.
 */
@RunWith(RobolectricTestRunner::class)
class BackupRoundtripTest {
    private lateinit var context: Context
    private lateinit var repository: ToListRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        resetDatabaseSingleton()
        repository = ToListRepository(context)
    }

    @After
    fun tearDown() {
        resetDatabaseSingleton()
    }

    /**
     * The production database is a process-wide singleton. Each test gets a
     * fresh Robolectric application, so the old instance has to be closed and
     * forgotten or it keeps pointing at the previous test's files.
     */
    private fun resetDatabaseSingleton() {
        val field = ToListDatabase::class.java.getDeclaredField("instance")
        field.isAccessible = true
        (field.get(null) as? ToListDatabase)?.close()
        field.set(null, null)
    }

    @Test
    fun exportThenImportRestoresEverything() = runTest {
        val db = repository.database()
        val day = LocalDate.of(2026, 5, 4).toEpochDay()

        val attachmentDir = File(context.filesDir, "attachments").apply { mkdirs() }
        val attachmentFile = File(attachmentDir, "roundtrip-photo.jpg")
        attachmentFile.writeText("fake image bytes")

        val categoryId = db.categoryDao().insert(CategoryEntity(name = "Work", colorHex = 0xFF112233, sortOrder = 1))
        val habitId = db.habitDao().insert(
            HabitEntity(name = "Read", colorHex = 0xFF445566, targetPerWeek = 5, createdAtEpochMs = 1_000L),
        )
        db.habitLogDao().insert(HabitLogEntity(habitId = habitId, dateEpochDay = day, done = true))
        val taskId = db.taskDao().insert(
            TaskEntity(
                title = "Write report",
                notes = "Draft",
                categoryId = categoryId,
                priority = 2,
                dateEpochDay = day,
                timeMinutes = 540,
                reminderMinutesBefore = -1,
                createdAtEpochMs = 2_000L,
            ),
        )
        db.subTaskDao().insert(SubTaskEntity(taskId = taskId, title = "Outline", done = true, sortOrder = 1))
        db.taskCompletionDao().insert(
            TaskCompletionEntity(taskId = taskId, dateEpochDay = day, completedAtEpochMs = 4_000L),
        )
        db.taskReminderDao().insert(TaskReminderEntity(taskId = taskId, minutesBefore = 30))
        db.taskReminderDao().insert(TaskReminderEntity(taskId = taskId, minutesBefore = 10))
        db.attachmentDao().insert(
            TaskAttachmentEntity(taskId = taskId, path = attachmentFile.absolutePath, kind = "image", sortOrder = 0),
        )
        val noteId = db.noteDao().insert(
            NoteEntity(title = "Ideas", body = "One line", pinned = true, colorHex = 0xFFAABBCC, updatedAtEpochMs = 3_000L),
        )
        val templateId = db.templateDao().insert(
            TemplateEntity(title = "Weekly review", categoryId = categoryId, priority = 1, subtaskTitles = "Plan\nCheck"),
        )

        val backup = repository.exportBackupFile()
        assertTrue(backup.exists())
        assertTrue(backup.length() > 0L)

        // Wipe every table so the import has to restore the data itself.
        db.subTaskDao().deleteAll()
        db.attachmentDao().deleteAll()
        db.taskCompletionDao().deleteAll()
        db.taskReminderDao().deleteAll()
        db.habitLogDao().deleteAll()
        db.taskDao().deleteAll()
        db.habitDao().deleteAll()
        db.noteDao().deleteAll()
        db.templateDao().deleteAll()
        db.categoryDao().deleteAll()
        assertTrue(db.taskDao().observeAll().first().isEmpty())
        assertTrue(db.categoryDao().observeAll().first().isEmpty())

        val uri = Uri.parse("content://com.tolist.app.test/backup")
        shadowOf(context.contentResolver).registerInputStream(uri, backup.inputStream())

        assertTrue(repository.importBackup(uri))

        val restoredTask = db.taskDao().getById(taskId)
        assertNotNull(restoredTask)
        assertEquals("Write report", restoredTask!!.title)
        assertEquals("Draft", restoredTask.notes)
        assertEquals(categoryId, restoredTask.categoryId)
        assertEquals(day, restoredTask.dateEpochDay)

        val restoredSubtask = db.subTaskDao().getByTask(taskId).single()
        assertEquals("Outline", restoredSubtask.title)
        assertTrue(restoredSubtask.done)

        val restoredCompletion = db.taskCompletionDao().getByTask(taskId).single()
        assertEquals(day, restoredCompletion.dateEpochDay)
        assertEquals(4_000L, restoredCompletion.completedAtEpochMs)

        assertEquals(listOf(10, 30), db.taskReminderDao().getByTask(taskId).map { it.minutesBefore })

        val restoredCategory = db.categoryDao().getById(categoryId)
        assertNotNull(restoredCategory)
        assertEquals("Work", restoredCategory!!.name)

        val restoredHabit = db.habitDao().observeAll().first().single()
        assertEquals("Read", restoredHabit.name)
        assertEquals(5, restoredHabit.targetPerWeek)
        assertEquals(1, db.habitLogDao().getByHabit(habitId).size)

        val restoredNote = db.noteDao().getById(noteId)
        assertNotNull(restoredNote)
        assertEquals("Ideas", restoredNote!!.title)
        assertTrue(restoredNote.pinned)

        val restoredTemplate = db.templateDao().getById(templateId)
        assertNotNull(restoredTemplate)
        assertEquals("Weekly review", restoredTemplate!!.title)
        assertEquals("Plan\nCheck", restoredTemplate.subtaskTitles)

        val restoredAttachment = db.attachmentDao().getByTask(taskId).single()
        assertEquals("image", restoredAttachment.kind)
        assertTrue(File(restoredAttachment.path).exists())
    }

    @Test
    fun importRejectsAFileThatIsNotATolistBackup() = runTest {
        val db = repository.database()
        val taskId = db.taskDao().insert(TaskEntity(title = "Keep me", dateEpochDay = 20_000))
        val invalid = File(context.cacheDir, "invalid-backup.zip")
        java.util.zip.ZipOutputStream(invalid.outputStream()).use { zip ->
            zip.putNextEntry(java.util.zip.ZipEntry("backup.json"))
            zip.write("""{"app":"other","version":1}""".toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        val uri = Uri.parse("content://com.tolist.app.test/invalid")
        shadowOf(context.contentResolver).registerInputStream(uri, invalid.inputStream())

        assertFalse(repository.importBackup(uri))
        assertNotNull(db.taskDao().getById(taskId))
    }

    @Test
    fun importRejectsACompletionForAMissingTask() = runTest {
        val db = repository.database()
        val file = File(context.cacheDir, "orphan-completion.json")
        file.writeText(
            """{"app":"tolist","version":1,"tasks":[{"id":1,"title":"Real","categoryId":0,""" +
                """"priority":1,"dateEpochDay":20000,"timeMinutes":-1,"deadlineEpochDay":-1,""" +
                """"reminderMinutesBefore":-1,"repeatType":"NONE","repeatInterval":1,"repeatWeekdays":0}],""" +
                """"taskCompletions":[{"taskId":99,"dateEpochDay":20000,"completedAtEpochMs":1}]}""",
        )
        val uri = Uri.parse("content://com.tolist.app.test/orphan-completion")
        shadowOf(context.contentResolver).registerInputStream(uri, file.inputStream())

        assertFalse(repository.importBackup(uri))
        // The whole file is rejected before the database is touched.
        assertNull(db.taskDao().getById(1L))
        assertTrue(db.taskCompletionDao().observeAll().first().isEmpty())
    }

    @Test
    fun anOldBackupReminderLandsInTheTable() = runTest {
        val db = repository.database()
        val file = File(context.cacheDir, "old-reminder.json")
        file.writeText(
            """{"app":"tolist","version":1,"tasks":[{"id":1,"title":"Old","categoryId":0,""" +
                """"priority":1,"dateEpochDay":20000,"timeMinutes":-1,"deadlineEpochDay":-1,""" +
                """"reminderMinutesBefore":30,"repeatType":"NONE","repeatInterval":1,"repeatWeekdays":0}]}""",
        )
        val uri = Uri.parse("content://com.tolist.app.test/old-reminder")
        shadowOf(context.contentResolver).registerInputStream(uri, file.inputStream())

        assertTrue(repository.importBackup(uri))
        assertEquals(listOf(30), db.taskReminderDao().getByTask(1L).map { it.minutesBefore })
    }

    @Test
    fun importRejectsAReminderForAMissingTask() = runTest {
        val db = repository.database()
        val file = File(context.cacheDir, "orphan-reminder.json")
        file.writeText(
            """{"app":"tolist","version":1,"tasks":[{"id":1,"title":"Real","categoryId":0,""" +
                """"priority":1,"dateEpochDay":20000,"timeMinutes":-1,"deadlineEpochDay":-1,""" +
                """"reminderMinutesBefore":-1,"repeatType":"NONE","repeatInterval":1,"repeatWeekdays":0}],""" +
                """"taskReminders":[{"taskId":99,"minutesBefore":10}]}""",
        )
        val uri = Uri.parse("content://com.tolist.app.test/orphan-reminder")
        shadowOf(context.contentResolver).registerInputStream(uri, file.inputStream())

        assertFalse(repository.importBackup(uri))
        assertNull(db.taskDao().getById(1L))
        assertTrue(db.taskReminderDao().getAll().isEmpty())
    }

    @Test
    fun exportRejectsABackupTheImporterCouldNotRestore() = runTest {
        val db = repository.database()
        val taskId = db.taskDao().insert(TaskEntity(title = "Video task", dateEpochDay = 20_000))
        val attachmentDir = File(context.filesDir, "attachments").apply { mkdirs() }
        // 11 videos of 25 MB: the old export produced a file the importer
        // rejected for its total size.
        repeat(11) { index ->
            val file = File(attachmentDir, "video-$index.mp4")
            java.io.RandomAccessFile(file, "rw").use { it.setLength(25_000_000L) }
            db.attachmentDao().insert(
                TaskAttachmentEntity(taskId = taskId, path = file.absolutePath, kind = "video", sortOrder = index),
            )
        }

        val error = try {
            repository.exportBackupFile()
            null
        } catch (e: BackupTooLargeException) {
            e
        }
        assertNotNull("an unrestorable backup must not be exported", error)
        assertEquals(BackupLimits.ExportLimit.TOTAL_ATTACHMENTS, error!!.limit)
    }

    @Test
    fun exportRejectsOneAttachmentOverThePerFileLimit() = runTest {
        val db = repository.database()
        val taskId = db.taskDao().insert(TaskEntity(title = "Huge file", dateEpochDay = 20_000))
        val attachmentDir = File(context.filesDir, "attachments").apply { mkdirs() }
        val file = File(attachmentDir, "huge.mp4")
        java.io.RandomAccessFile(file, "rw").use { it.setLength(BackupLimits.MAX_ATTACHMENT_BYTES + 1) }
        db.attachmentDao().insert(
            TaskAttachmentEntity(taskId = taskId, path = file.absolutePath, kind = "video", sortOrder = 0),
        )

        val error = try {
            repository.exportBackupFile()
            null
        } catch (e: BackupTooLargeException) {
            e
        }
        assertNotNull(error)
        assertEquals(BackupLimits.ExportLimit.ATTACHMENT, error!!.limit)
    }

    @Test
    fun largeAttachmentRoundtrips() = runTest {
        val db = repository.database()
        val attachmentDir = File(context.filesDir, "attachments").apply { mkdirs() }
        val bytes = ByteArray(2_000_000) { (it % 251).toByte() }
        val file = File(attachmentDir, "big-voice.m4a").apply { writeBytes(bytes) }
        val taskId = db.taskDao().insert(TaskEntity(title = "With audio", dateEpochDay = 20_001))
        db.attachmentDao().insert(
            TaskAttachmentEntity(taskId = taskId, path = file.absolutePath, kind = "audio", sortOrder = 0),
        )

        val backup = repository.exportBackupFile()

        // Wipe the attachment so the import has to restore it from the archive.
        db.attachmentDao().deleteAll()
        file.delete()
        val uri = Uri.parse("content://com.tolist.app.test/big-backup")
        shadowOf(context.contentResolver).registerInputStream(uri, backup.inputStream())
        assertTrue(repository.importBackup(uri))

        val restored = db.attachmentDao().getByTask(taskId).single()
        assertArrayEquals(bytes, File(restored.path).readBytes())
    }

    @Test
    fun exportedJsonIsCompact() = runTest {
        repository.database().taskDao().insert(TaskEntity(title = "Compact", dateEpochDay = 20_000))
        val backup = repository.exportBackupFile()
        val json = java.util.zip.ZipFile(backup).use { zip ->
            zip.getInputStream(zip.getEntry("backup.json")).readBytes().toString(Charsets.UTF_8)
        }
        // No indentation: one copy instead of a pretty printed second one.
        assertFalse(json.contains("\n"))
        assertTrue(json.contains("\"app\":\"tolist\""))
    }

    @Test
    fun trashedTaskRoundtripsThroughBackup() = runTest {
        val db = repository.database()
        val attachmentDir = File(context.filesDir, "attachments").apply { mkdirs() }
        val file = File(attachmentDir, "trashed-photo.jpg").apply { writeText("fake image bytes") }
        val taskId = db.taskDao().insert(
            TaskEntity(title = "In the trash", dateEpochDay = 20_000, deletedAtEpochMs = 1_234_567L),
        )
        db.attachmentDao().insert(
            TaskAttachmentEntity(taskId = taskId, path = file.absolutePath, kind = "image", sortOrder = 0),
        )

        val backup = repository.exportBackupFile()
        db.attachmentDao().deleteAll()
        db.taskDao().deleteAll()
        val uri = Uri.parse("content://com.tolist.app.test/trash-backup")
        shadowOf(context.contentResolver).registerInputStream(uri, backup.inputStream())

        assertTrue(repository.importBackup(uri))

        val restored = db.taskDao().getById(taskId)
        assertNotNull(restored)
        assertEquals(1_234_567L, restored!!.deletedAtEpochMs)
        // It comes back into the Trash, not into the lists.
        assertTrue(db.taskDao().observeAll().first().isEmpty())
        assertEquals(listOf(taskId), db.taskDao().observeTrashed().first().map { it.id })
        val restoredAttachment = db.attachmentDao().getByTask(taskId).single()
        assertTrue(File(restoredAttachment.path).exists())
    }
}
