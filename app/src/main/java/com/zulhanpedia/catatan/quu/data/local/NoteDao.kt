package com.zulhanpedia.catatan.quu.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {

    @Query(
        """
        SELECT * FROM notes
        WHERE (:category IS NULL OR :category = 'Semua' OR category = :category)
          AND (:month IS NULL OR :month = 0 OR month = :month)
          AND (:year IS NULL OR :year = 0 OR year = :year)
          AND (
              :search = ''
              OR title LIKE '%' || :search || '%'
              OR content LIKE '%' || :search || '%'
              OR tags LIKE '%' || :search || '%'
              OR category LIKE '%' || :search || '%'
          )
        ORDER BY isPinned DESC, year DESC, month DESC, day DESC, updatedAt DESC
        """
    )
    fun observeFilteredNotes(
        search: String,
        category: String?,
        month: Int?,
        year: Int?
    ): Flow<List<NoteEntity>>

    @Query("SELECT DISTINCT year FROM notes ORDER BY year DESC")
    fun observeAvailableYears(): Flow<List<Int>>

    @Query("SELECT * FROM notes ORDER BY isPinned DESC, updatedAt DESC")
    suspend fun getAllNotes(): List<NoteEntity>

    @Query("SELECT * FROM notes ORDER BY isPinned DESC, updatedAt DESC LIMIT :limit")
    suspend fun getTopNotesForWidget(limit: Int = 2): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getNoteById(id: Long): NoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: NoteEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(notes: List<NoteEntity>)

    @Delete
    suspend fun delete(note: NoteEntity)

    @Query("UPDATE notes SET isPinned = :pinned, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM notes")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAllNotes(notes: List<NoteEntity>) {
        deleteAll()
        if (notes.isNotEmpty()) {
            insertAll(notes)
        }
    }
}
