package com.tolist.app.data

import kotlinx.coroutines.flow.Flow

/** The note domain: free-form notes kept on the device. */
class NoteRepository(private val db: ToListDatabase) {
    val notes: Flow<List<NoteEntity>> = db.noteDao().observeAll()

    fun noteById(id: Long): Flow<NoteEntity?> = db.noteDao().observeById(id)

    suspend fun saveNote(note: NoteEntity): Long {
        val now = System.currentTimeMillis()
        val stamped = note.copy(
            createdAtEpochMs = if (note.id == 0L) now else note.createdAtEpochMs.takeIf { it != 0L } ?: now,
            updatedAtEpochMs = now,
        )
        return if (stamped.id == 0L) db.noteDao().insert(stamped) else {
            db.noteDao().update(stamped)
            stamped.id
        }
    }

    suspend fun deleteNote(id: Long) {
        db.noteDao().deleteById(id)
    }
}
