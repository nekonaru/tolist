package com.tolist.app

import android.database.sqlite.SQLiteConstraintException
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.tolist.app.data.ToListDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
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

    @Test
    fun migrate1To3ThroughBothMigrations() {
        helper.createDatabase(databaseName, 1).apply {
            insertLegacyTask(this, 1, "/data/user/0/com.tolist.app/files/attachments/legacy.jpg", "image")
            close()
        }

        val db = helper.runMigrationsAndValidate(
            databaseName,
            3,
            true,
            ToListDatabase.MIGRATION_1_2,
            ToListDatabase.MIGRATION_2_3,
        )

        db.query("SELECT COUNT(*) FROM attachments").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1, cursor.getInt(0))
        }
        // The new column exists on migrated rows with its default.
        db.query("SELECT repeatAnchorDay FROM tasks WHERE id = 1").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
        }
        db.close()
    }

    @Test
    fun migrate2To3KeepsTheOldestFocusSessionPerStart() {
        helper.createDatabase(databaseName, 2).apply {
            execSQL(
                "INSERT INTO focus_sessions (id, label, plannedMinutes, elapsedSeconds, startedAtEpochMs, finishedAtEpochMs, completed) " +
                    "VALUES (1, 'first', 25, 1500, 1000, 2000, 1)",
            )
            execSQL(
                "INSERT INTO focus_sessions (id, label, plannedMinutes, elapsedSeconds, startedAtEpochMs, finishedAtEpochMs, completed) " +
                    "VALUES (2, 'second', 20, 800, 1000, 3000, 0)",
            )
            execSQL(
                "INSERT INTO focus_sessions (id, label, plannedMinutes, elapsedSeconds, startedAtEpochMs, finishedAtEpochMs, completed) " +
                    "VALUES (3, 'third', 25, 300, 5000, 6000, 0)",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(databaseName, 3, true, ToListDatabase.MIGRATION_2_3)

        db.query("SELECT id, label, startedAtEpochMs FROM focus_sessions ORDER BY startedAtEpochMs").use { cursor ->
            assertEquals(2, cursor.count)
            assertTrue(cursor.moveToFirst())
            assertEquals(1L, cursor.getLong(0))
            assertEquals("first", cursor.getString(1))
            assertEquals(1000L, cursor.getLong(2))
            assertTrue(cursor.moveToNext())
            assertEquals(3L, cursor.getLong(0))
            assertEquals("third", cursor.getString(1))
            assertEquals(5000L, cursor.getLong(2))
        }
        // The unique index now rejects a second session with the same start.
        try {
            db.execSQL(
                "INSERT INTO focus_sessions (label, plannedMinutes, elapsedSeconds, startedAtEpochMs, finishedAtEpochMs, completed) " +
                    "VALUES ('duplicate', 25, 60, 1000, 4000, 0)",
            )
            fail("a duplicate startedAtEpochMs was accepted")
        } catch (e: SQLiteConstraintException) {
            // Expected: the unique index is in place.
        }
        db.close()
    }
}
