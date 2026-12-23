package com.tolist.app.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

/** The habit domain: habits and their daily logs. */
class HabitRepository(private val db: ToListDatabase) {
    val habits: Flow<List<HabitEntity>> = db.habitDao().observeAll()
    val habitLogs: Flow<List<HabitLogEntity>> = db.habitLogDao().observeAll()

    suspend fun saveHabit(habit: HabitEntity): Long {
        return if (habit.id == 0L) {
            db.habitDao().insert(habit.copy(createdAtEpochMs = System.currentTimeMillis()))
        } else {
            db.habitDao().update(habit)
            habit.id
        }
    }

    suspend fun deleteHabit(habit: HabitEntity) {
        db.habitDao().deleteById(habit.id)
    }

    suspend fun toggleHabitDay(habitId: Long, day: Long) {
        db.withTransaction {
            val existing = db.habitLogDao().getOnDay(habitId, day)
            if (existing != null) {
                db.habitLogDao().deleteOnDay(habitId, day)
            } else {
                db.habitLogDao().insert(HabitLogEntity(habitId = habitId, dateEpochDay = day, done = true))
            }
        }
    }

    suspend fun habitLogsFor(habitId: Long): List<HabitLogEntity> = db.habitLogDao().getByHabit(habitId)
}
