package com.tolist.app

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.tolist.app.data.ToListDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Runs the real Room migration against the exported schemas in app/schemas,
 * so a schema change that forgets a migration fails here instead of on a user's
 * phone.
 */
@RunWith(RobolectricTestRunner::class)
class DatabaseMigrationTest {
    private val databaseName = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        ToListDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    private fun insertLegacyTask(db: androidx.sqlite.db.SupportSQLiteDatabase, id: Long, path: String, kind: String) {
        db.execSQL(
            "INSERT INTO tasks (id, title, notes, categoryId, priority, starred, dateEpochDay, " +
                "timeMinutes, deadlineEpochDay, reminderMinutesBefore, repeatType, repeatInterval, " +
                "repeatWeekdays, attachmentPath, attachmentKind, calendarEventId, completed, " +
                "completedAtEpochMs, createdAtEpochMs, updatedAtEpochMs, sortOrder) VALUES " +
                "($id, 'Legacy task $id', '', 0, 1, 0, 20000, -1, -1, -1, 'NONE', 1, 0, " +
                "'$path', '$kind', 0, 0, 0, 0, 0, 0)",
        )
    }

    @Test
    fun migrate1To2CopiesLegacyAttachmentPaths() {
        helper.createDatabase(databaseName, 1).apply {
            insertLegacyTask(this, 1, "/data/user/0/com.tolist.app/files/attachments/legacy.jpg", "image")
            insertLegacyTask(this, 2, "/data/user/0/com.tolist.app/files/attachments/voice.m4a", "audio")
            insertLegacyTask(this, 3, "", "")
            close()
        }

        val db = helper.runMigrationsAndValidate(databaseName, 2, true, ToListDatabase.MIGRATION_1_2)

        db.query("SELECT taskId, path, kind, sortOrder FROM attachments ORDER BY taskId").use { cursor ->
            assertEquals(2, cursor.count)
            assertTrue(cursor.moveToFirst())
            assertEquals(1L, cursor.getLong(0))
            assertEquals("/data/user/0/com.tolist.app/files/attachments/legacy.jpg", cursor.getString(1))
            assertEquals("image", cursor.getString(2))
            assertEquals(0, cursor.getInt(3))
            assertTrue(cursor.moveToNext())
            assertEquals(2L, cursor.getLong(0))
            assertEquals("/data/user/0/com.tolist.app/files/attachments/voice.m4a", cursor.getString(1))
            assertEquals("audio", cursor.getString(2))
        }
        db.close()
    }

    @Test
    fun migrate1To2KeepsTasksWithoutAnAttachment() {
        helper.createDatabase(databaseName, 1).apply {
            insertLegacyTask(this, 7, "", "")
            close()
        }

        val db = helper.runMigrationsAndValidate(databaseName, 2, true, ToListDatabase.MIGRATION_1_2)

        db.query("SELECT COUNT(*) FROM attachments").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM tasks").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1, cursor.getInt(0))
        }
        db.close()
    }
}
