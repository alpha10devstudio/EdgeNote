package com.edgenote.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyNoteDao {

    @Transaction
    @Query("SELECT * FROM daily_notes ORDER BY note_date DESC")
    fun observeAllDailyNotesWithEntries(): Flow<List<DailyNoteWithEntries>>

    @Transaction
    @Query("SELECT * FROM daily_notes WHERE note_date = :noteDate LIMIT 1")
    fun observeDailyNoteByDate(noteDate: String): Flow<DailyNoteWithEntries?>

    @Query("SELECT * FROM daily_notes WHERE note_date = :noteDate LIMIT 1")
    suspend fun getDailyNoteByDate(noteDate: String): DailyNoteEntity?

    @Query("SELECT * FROM daily_notes WHERE id = :id LIMIT 1")
    suspend fun getDailyNoteById(id: String): DailyNoteEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDailyNote(dailyNote: DailyNoteEntity): Long

    @Query("UPDATE daily_notes SET updated_at = :updatedAt WHERE id = :dailyNoteId")
    suspend fun touchDailyNote(dailyNoteId: String, updatedAt: Long)

    @Query("SELECT * FROM quick_note_entries WHERE id = :entryId LIMIT 1")
    suspend fun getEntryById(entryId: String): QuickNoteEntryEntity?

    @Query("SELECT * FROM quick_note_entries ORDER BY updated_at DESC")
    fun observeAllEntries(): Flow<List<QuickNoteEntryEntity>>

    @Query("SELECT * FROM quick_note_entries WHERE content LIKE '%' || :query || '%' OR title LIKE '%' || :query || '%' ORDER BY updated_at DESC")
    fun searchEntries(query: String): Flow<List<QuickNoteEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntry(entry: QuickNoteEntryEntity)

    @Update
    suspend fun updateEntry(entry: QuickNoteEntryEntity)

    @Query("DELETE FROM quick_note_entries WHERE id = :entryId")
    suspend fun deleteEntryById(entryId: String)

    @Query("DELETE FROM daily_notes WHERE id NOT IN (SELECT DISTINCT daily_note_id FROM quick_note_entries)")
    suspend fun pruneEmptyDailyNotes()

    @Query("SELECT * FROM daily_notes")
    suspend fun getAllDailyNotesOnce(): List<DailyNoteEntity>

    @Query("SELECT * FROM quick_note_entries")
    suspend fun getAllEntriesOnce(): List<QuickNoteEntryEntity>

    @Query("DELETE FROM quick_note_entries")
    suspend fun clearAllEntries()

    @Query("DELETE FROM daily_notes")
    suspend fun clearAllDailyNotes()
}

@Dao
interface RegularNoteDao {

    @Query("SELECT * FROM regular_notes WHERE is_trashed = 0 ORDER BY is_pinned DESC, updated_at DESC")
    fun observeActiveNotes(): Flow<List<RegularNoteEntity>>

    @Query("SELECT * FROM regular_notes WHERE is_trashed = 0 AND is_pinned = 1 ORDER BY updated_at DESC")
    fun observePinnedNotes(): Flow<List<RegularNoteEntity>>

    @Query("SELECT * FROM regular_notes WHERE is_trashed = 1 ORDER BY trashed_at DESC")
    fun observeTrashedNotes(): Flow<List<RegularNoteEntity>>

    @Query("SELECT * FROM regular_notes WHERE id = :id LIMIT 1")
    suspend fun getNoteById(id: String): RegularNoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: RegularNoteEntity)

    @Query("UPDATE regular_notes SET is_pinned = :pinned, updated_at = :updatedAt WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean, updatedAt: Long)

    @Query("UPDATE regular_notes SET is_favorite = :favorite, updated_at = :updatedAt WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean, updatedAt: Long)

    @Query("UPDATE regular_notes SET title = :title, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateTitle(id: String, title: String, updatedAt: Long)

    @Query("UPDATE regular_notes SET is_trashed = 1, is_pinned = 0, trashed_at = :trashedAt WHERE id = :id")
    suspend fun moveToTrash(id: String, trashedAt: Long)

    @Query("UPDATE regular_notes SET is_trashed = 0, trashed_at = NULL, updated_at = :updatedAt WHERE id = :id")
    suspend fun restoreFromTrash(id: String, updatedAt: Long)

    @Query("DELETE FROM regular_notes WHERE id = :id")
    suspend fun deletePermanently(id: String)

    @Query("DELETE FROM regular_notes WHERE is_trashed = 1")
    suspend fun emptyTrash()

    @Query("DELETE FROM regular_notes WHERE is_trashed = 1 AND trashed_at IS NOT NULL AND trashed_at < :cutoffMillis")
    suspend fun purgeOldTrash(cutoffMillis: Long)

    @Query("SELECT * FROM regular_notes")
    suspend fun getAllOnce(): List<RegularNoteEntity>

    @Query("DELETE FROM regular_notes")
    suspend fun clearAll()
}
