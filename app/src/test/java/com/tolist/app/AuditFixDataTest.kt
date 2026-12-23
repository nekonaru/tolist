package com.tolist.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.tolist.app.data.TaskAttachmentEntity
import com.tolist.app.data.TaskEntity
import com.tolist.app.data.ToListDatabase
import com.tolist.app.data.ToListRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipInputStream

/**
 * Runs the audit fixes against the real repository and database:
 * duplicates get their own attachment files, a shared file name no longer
 * breaks the ZIP export, and a full wipe drops transient state.
 */
@RunWith(RobolectricTestRunner::class)
class AuditFixDataTest {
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

    private fun resetDatabaseSingleton() {
        val field = ToListDatabase::class.java.getDeclaredField("instance")
        field.isAccessible = true
        (field.get(null) as? ToListDatabase)?.close()
        field.set(null, null)
    }

    private fun attachmentDir(): File = File(context.filesDir, "attachments").apply { mkdirs() }

    @Test
    fun duplicatingATaskCopiesItsAttachmentFile() = runTest {
        val db = repository.database()
        val original = File(attachmentDir(), "shared-photo.jpg").apply { writeText("image bytes") }
        val taskId = db.taskDao().insert(
            TaskEntity(title = "Photo task", dateEpochDay = LocalDate.of(2026, 5, 4).toEpochDay()),
        )
        db.attachmentDao().insert(
            TaskAttachmentEntity(taskId = taskId, path = original.absolutePath, kind = "image"),
        )
        val task = db.taskDao().getById(taskId)!!

        val copyId = repository.duplicateTask(
            task.copy(id = 0, title = "Photo task (copy)"),
            emptyList(),
            repository.attachments(taskId).map { it.path to it.kind },
            repository.reminders(taskId),
        )

        assertNotEquals(taskId, copyId)
        val copied = db.attachmentDao().getByTask(copyId).single()
        assertNotEquals(original.absolutePath, copied.path)
        assertEquals("image bytes", File(copied.path).readText())

        // Deleting the original moves it to the Trash, which keeps its file;
        // deleting it forever removes only that file, never the copy's.
        repository.deleteTask(task)
        assertTrue(original.exists())
        assertTrue(File(copied.path).exists())
        repository.deleteTaskForever(db.taskDao().getById(taskId)!!)
        assertFalse(original.exists())
        assertTrue(File(copied.path).exists())
    }

    @Test
    fun exportWritesASharedFileNameOnlyOnce() = runTest {
        val db = repository.database()
        val firstDir = File(context.filesDir, "first").apply { mkdirs() }
        val secondDir = File(context.filesDir, "second").apply { mkdirs() }
        val first = File(firstDir, "same-name.jpg").apply { writeText("one") }
        val second = File(secondDir, "same-name.jpg").apply { writeText("two") }
        val firstTask = db.taskDao().insert(TaskEntity(title = "A", dateEpochDay = 20_000))
        val secondTask = db.taskDao().insert(TaskEntity(title = "B", dateEpochDay = 20_001))
        db.attachmentDao().insert(TaskAttachmentEntity(taskId = firstTask, path = first.absolutePath, kind = "image"))
        db.attachmentDao().insert(TaskAttachmentEntity(taskId = secondTask, path = second.absolutePath, kind = "image"))

        val backup = repository.exportBackupFile()

        assertTrue(backup.exists() && backup.length() > 0L)
        val names = mutableListOf<String>()
        ZipInputStream(backup.inputStream()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                names.add(entry.name)
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        assertEquals(1, names.count { it == "attachments/same-name.jpg" })
        assertTrue(names.contains("backup.json"))
    }

    @Test
    fun clearAllDataDropsTransientPreferences() = runTest {
        val flags = context.getSharedPreferences("flags", Context.MODE_PRIVATE)
        flags.edit()
            .putBoolean("routine_seeded_123", true)
            .putBoolean("onboarding_done", true)
            .apply()
        val snoozes = context.getSharedPreferences("snoozes", Context.MODE_PRIVATE)
        snoozes.edit().putLong("7", 1_000L).apply()
        val notified = context.getSharedPreferences("reminder_notified", Context.MODE_PRIVATE)
        notified.edit().putLong("7", 1_000L).apply()
        val widgetCache = context.getSharedPreferences("widget_cache", Context.MODE_PRIVATE)
        widgetCache.edit().putString("today_body", "Secret title").apply()

        repository.clearAllData()

        assertFalse(flags.getBoolean("routine_seeded_123", false))
        assertTrue(flags.getBoolean("onboarding_done", false))
        assertTrue(snoozes.all.isEmpty())
        assertTrue(notified.all.isEmpty())
        assertNotEquals("Secret title", widgetCache.getString("today_body", ""))
    }

    @Test
    fun importingABackupDropsRoutineSeedFlags() = runTest {
        val flags = context.getSharedPreferences("flags", Context.MODE_PRIVATE)
        flags.edit().putBoolean("routine_seeded_456", true).apply()
        val backup = repository.exportBackupFile()

        val uri = android.net.Uri.parse("content://com.tolist.app.test/routine-backup")
        org.robolectric.Shadows.shadowOf(context.contentResolver)
            .registerInputStream(uri, backup.inputStream())

        assertTrue(repository.importBackup(uri))
        assertFalse(flags.getBoolean("routine_seeded_456", false))
    }

    @Test
    fun focusSessionIsRecordedOncePerStart() = runTest {
        val startedAt = 1_000L
        assertTrue(
            repository.insertFocusSessionOnce(startedAt, "Work", 25, 1500, 2_000L, completed = true),
        )
        // A second record of the same run, from the alarm or a double tap.
        assertFalse(
            repository.insertFocusSessionOnce(startedAt, "Work", 25, 1500, 3_000L, completed = false),
        )
        val sessions = repository.database().focusSessionDao().observeAllSessions().first()
        assertEquals(1, sessions.size)
        assertEquals(2_000L, sessions.single().finishedAtEpochMs)
    }

    @Test
    fun exportDropsOldBackupFilesFromTheCache() = runTest {
        val dir = File(context.cacheDir, "backup").apply { mkdirs() }
        val old = File(dir, "tolist-backup-19700101-000000.zip").apply { writeText("old") }

        val backup = repository.exportBackupFile()

        assertFalse(old.exists())
        assertTrue(backup.exists())
        assertEquals(dir.canonicalFile, backup.canonicalFile.parentFile)
    }

    @Test
    fun importMapsAnUnknownCategoryToTheDefaultOne() = runTest {
        val file = File(context.cacheDir, "unknown-category.json")
        file.writeText(
            """{"app":"tolist","version":1,"tasks":[{"id":1,"title":"Orphan","categoryId":99,""" +
                """"priority":1,"dateEpochDay":20000,"timeMinutes":-1,"deadlineEpochDay":-1,""" +
                """"reminderMinutesBefore":-1,"repeatType":"NONE","repeatInterval":1,"repeatWeekdays":0}]}""",
        )
        val uri = android.net.Uri.parse("content://com.tolist.app.test/unknown-category")
        org.robolectric.Shadows.shadowOf(context.contentResolver)
            .registerInputStream(uri, file.inputStream())

        assertTrue(repository.importBackup(uri))
        val task = repository.database().taskDao().getById(1L)
        assertEquals(0L, task!!.categoryId)
    }
}
