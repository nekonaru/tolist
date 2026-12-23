package com.tolist.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TaskEntity::class,
        SubTaskEntity::class,
        CategoryEntity::class,
        HabitEntity::class,
        HabitLogEntity::class,
        NoteEntity::class,
        FocusSessionEntity::class,
        TemplateEntity::class,
        RoutineItemEntity::class,
        TaskAttachmentEntity::class,
        TaskCompletionEntity::class,
        TaskReminderEntity::class,
    ],
    version = 6,
    exportSchema = true,
)
abstract class ToListDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun subTaskDao(): SubTaskDao
    abstract fun attachmentDao(): AttachmentDao
    abstract fun categoryDao(): CategoryDao
    abstract fun habitDao(): HabitDao
    abstract fun habitLogDao(): HabitLogDao
    abstract fun noteDao(): NoteDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun templateDao(): TemplateDao
    abstract fun routineItemDao(): RoutineItemDao
    abstract fun taskCompletionDao(): TaskCompletionDao
    abstract fun taskReminderDao(): TaskReminderDao

    companion object {
        @Volatile
        private var instance: ToListDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `attachments` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`taskId` INTEGER NOT NULL, " +
                        "`path` TEXT NOT NULL, " +
                        "`kind` TEXT NOT NULL, " +
                        "`sortOrder` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`taskId`) REFERENCES `tasks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_attachments_taskId` ON `attachments` (`taskId`)")
                db.execSQL(
                    "INSERT INTO attachments (taskId, path, kind, sortOrder) " +
                        "SELECT id, attachmentPath, attachmentKind, 0 FROM tasks WHERE attachmentPath != ''",
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `repeatAnchorDay` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_tasks_completed_dateEpochDay` " +
                        "ON `tasks` (`completed`, `dateEpochDay`)",
                )
                // The unique index below needs one row per start time, so older
                // duplicates are dropped first and the oldest row is kept.
                db.execSQL(
                    "DELETE FROM `focus_sessions` WHERE `id` NOT IN " +
                        "(SELECT MIN(`id`) FROM `focus_sessions` GROUP BY `startedAtEpochMs`)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_focus_sessions_startedAtEpochMs` " +
                        "ON `focus_sessions` (`startedAtEpochMs`)",
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `task_completions` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`taskId` INTEGER NOT NULL, " +
                        "`dateEpochDay` INTEGER NOT NULL, " +
                        "`completedAtEpochMs` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`taskId`) REFERENCES `tasks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_task_completions_taskId` " +
                        "ON `task_completions` (`taskId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_task_completions_dateEpochDay` " +
                        "ON `task_completions` (`dateEpochDay`)",
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Existing rows are live tasks, so they start outside the Trash.
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `deletedAtEpochMs` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `task_reminders` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`taskId` INTEGER NOT NULL, " +
                        "`minutesBefore` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`taskId`) REFERENCES `tasks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_task_reminders_taskId_minutesBefore` " +
                        "ON `task_reminders` (`taskId`, `minutesBefore`)",
                )
                // The one reminder a task could have becomes its first row.
                db.execSQL(
                    "INSERT INTO `task_reminders` (`taskId`, `minutesBefore`) " +
                        "SELECT `id`, `reminderMinutesBefore` FROM `tasks` WHERE `reminderMinutesBefore` >= 0",
                )
            }
        }

        fun get(context: Context): ToListDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ToListDatabase::class.java,
                    "tolist.db",
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6).build().also { instance = it }
            }
        }
    }
}
