package com.tolist.app

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.tolist.app.data.SubTaskEntity
import com.tolist.app.data.TaskEntity
import com.tolist.app.data.ToListDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The Today screen's TaskDao queries against a real in-memory Room database,
 * so the SQL filter and order are tested, not only their Kotlin callers.
 */
@RunWith(RobolectricTestRunner::class)
class TodayQueriesTest {
    private lateinit var db: ToListDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            ToListDatabase::class.java,
        ).build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun insert(
        title: String,
        day: Long,
        notes: String = "",
        completed: Boolean = false,
        completedAt: Long = 0,
        time: Int = -1,
        sortOrder: Int = 0,
        starred: Boolean = false,
        categoryId: Long = 0,
    ): Long = db.taskDao().insert(
        TaskEntity(
            title = title,
            notes = notes,
            categoryId = categoryId,
            starred = starred,
            dateEpochDay = day,
            timeMinutes = time,
            sortOrder = sortOrder,
            completed = completed,
            completedAtEpochMs = completedAt,
        ),
    )

    @Test
    fun daySliceKeepsCompletedRowsOnlyWhenAsked() = runBlocking {
        insert("open", 10)
        insert("done", 10, completed = true)
        insert("other day", 11)

        assertEquals(listOf("open"), db.taskDao().observeDay(10, includeCompleted = false).first().map { it.title })
        assertEquals(
            setOf("open", "done"),
            db.taskDao().observeDay(10, includeCompleted = true).first().map { it.title }.toSet(),
        )
    }

    @Test
    fun overdueOnlyHoldsOpenRowsBeforeTheDay() = runBlocking {
        insert("late", 9)
        insert("finished late", 8, completed = true)
        insert("today", 10)
        insert("tomorrow", 11)

        assertEquals(listOf("late"), db.taskDao().observeOverdue(10).first().map { it.title })
    }

    @Test
    fun upcomingStartsAfterTheDay() = runBlocking {
        insert("today", 10)
        insert("tomorrow", 11)
        insert("next", 12)
        insert("done tomorrow", 11, completed = true)

        assertEquals(listOf("tomorrow", "next"), db.taskDao().observeOpenAfter(10).first().map { it.title })
    }

    @Test
    fun completedPageIsNewestFirstAndLimited() = runBlocking {
        (1..5).forEach { n -> insert("done $n", 10, completed = true, completedAt = n.toLong()) }

        val page = db.taskDao().observeCompletedPage(3).first()

        assertEquals(listOf("done 5", "done 4", "done 3"), page.map { it.title })
    }

    @Test
    fun matchingSearchesTitleAndNotesOnly() = runBlocking {
        insert("Buy milk", 10)
        val mom = insert("Call mom", 10, notes = "about the milk order")
        insert("Other", 10)
        db.subTaskDao().insert(SubTaskEntity(taskId = mom, title = "milk run"))

        assertEquals(
            listOf("Buy milk", "Call mom"),
            db.taskDao().observeMatching("milk").first().map { it.title },
        )
    }

    @Test
    fun countsSplitOpenUpToTheDayAndCompletedOnIt() = runBlocking {
        insert("open today", 10)
        insert("open overdue", 9)
        insert("open tomorrow", 11)
        insert("done today", 10, completed = true)
        insert("done yesterday", 9, completed = true)

        assertEquals(2, db.taskDao().observeOpenCountUpTo(10).first())
        assertEquals(1, db.taskDao().observeCompletedCountOn(10).first())
    }

    @Test
    fun starredAndCategorySlices() = runBlocking {
        insert("starred", 11, starred = true)
        insert("plain", 10)
        insert("in category", 10, categoryId = 7)

        assertEquals(listOf("starred"), db.taskDao().observeStarred().first().map { it.title })
        assertEquals(listOf("in category"), db.taskDao().observeByCategory(7).first().map { it.title })
    }

    @Test
    fun trashedRowsLeaveEveryListButStayForBackupAndRestore() = runBlocking {
        val live = insert("live", 10, starred = true, categoryId = 7)
        val trashed = insert("trashed", 10, starred = true, categoryId = 7)
        db.taskDao().trashByIds(listOf(trashed), 500L)

        // Every list query skips the Trash.
        assertEquals(listOf("live"), db.taskDao().observeAll().first().map { it.title })
        assertEquals(listOf("live"), db.taskDao().observeDay(10, includeCompleted = true).first().map { it.title })
        assertEquals(listOf("live"), db.taskDao().observeOverdue(11).first().map { it.title })
        assertEquals(listOf("live"), db.taskDao().observeStarred().first().map { it.title })
        assertEquals(listOf("live"), db.taskDao().observeByCategory(7).first().map { it.title })
        assertTrue(db.taskDao().observeMatching("trashed").first().isEmpty())
        assertTrue(db.taskDao().search("trashed").first().isEmpty())
        assertTrue(db.taskDao().getOpen().none { it.id == trashed })

        // The Trash itself, the backup and the attachment cleanup still see it.
        assertEquals(listOf("trashed"), db.taskDao().observeTrashed().first().map { it.title })
        assertTrue(db.taskDao().observeAllIncludingTrashed().first().any { it.id == trashed })
        assertEquals(1, db.taskDao().getTrashedBefore(500L).size)

        // Restoring clears the stamp and brings it back to the lists.
        db.taskDao().restoreByIds(listOf(trashed))
        assertEquals(2, db.taskDao().observeDay(10, includeCompleted = true).first().size)
        assertTrue(db.taskDao().observeTrashed().first().isEmpty())
        assertEquals(live, db.taskDao().observeAll().first().first { it.title == "live" }.id)
    }
}
