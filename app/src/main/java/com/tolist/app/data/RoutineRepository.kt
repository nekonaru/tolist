package com.tolist.app.data

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** The daily routine domain: morning and evening checklist items per day. */
class RoutineRepository(private val core: RepositoryCore) {
    private val db = core.db

    fun routineFor(day: Long): Flow<List<RoutineItemEntity>> = db.routineItemDao().observeByDate(day)

    suspend fun ensureRoutineFor(day: LocalDate) {
        val epochDay = day.toEpochDay()
        if (core.isRoutineSeeded(epochDay)) return
        val existing = db.routineItemDao().getByDate(epochDay)
        if (existing.isNotEmpty()) {
            core.markRoutineSeeded(epochDay)
            return
        }
        val indonesian = LanguagePrefs.isIndonesian(core.appContext)
        val morning = if (indonesian) {
            listOf("Bangun dan minum air", "Olahraga ringan", "Mandi dan sarapan", "Tulis tiga prioritas hari ini")
        } else {
            listOf("Wake up and drink water", "Light exercise", "Shower and breakfast", "Write today's top three")
        }
        val evening = if (indonesian) {
            listOf("Review tugas yang selesai", "Tulis jurnal singkat", "Siapkan pakaian besok", "Matikan layar 30 menit sebelum tidur")
        } else {
            listOf("Review finished tasks", "Write a short journal", "Prepare tomorrow's clothes", "Screens off 30 minutes before bed")
        }
        val items = mutableListOf<RoutineItemEntity>()
        morning.forEachIndexed { index, title ->
            items.add(RoutineItemEntity(dateEpochDay = epochDay, phase = "MORNING", title = title, sortOrder = index))
        }
        evening.forEachIndexed { index, title ->
            items.add(RoutineItemEntity(dateEpochDay = epochDay, phase = "EVENING", title = title, sortOrder = index))
        }
        db.routineItemDao().insertAll(items)
        core.markRoutineSeeded(epochDay)
    }

    suspend fun addRoutineItem(day: LocalDate, phase: String, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        ensureRoutineFor(day)
        val existing = db.routineItemDao().getByDate(day.toEpochDay())
        val nextOrder = (existing.filter { it.phase == phase }.maxOfOrNull { it.sortOrder } ?: -1) + 1
        db.routineItemDao().insert(
            RoutineItemEntity(dateEpochDay = day.toEpochDay(), phase = phase, title = clean, sortOrder = nextOrder),
        )
    }

    suspend fun setRoutineDone(item: RoutineItemEntity, done: Boolean) {
        db.routineItemDao().update(item.copy(done = done))
    }

    suspend fun deleteRoutineItem(item: RoutineItemEntity) {
        db.routineItemDao().deleteById(item.id)
    }
}
