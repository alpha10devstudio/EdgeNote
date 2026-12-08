package com.edgenote.app.data.repository

import com.edgenote.app.data.local.DailyNoteDao
import com.edgenote.app.data.local.DailyNoteEntity
import com.edgenote.app.data.local.DailyNoteWithEntries
import com.edgenote.app.data.local.QuickNoteEntryEntity
import com.edgenote.app.data.local.RegularNoteDao
import com.edgenote.app.data.local.RegularNoteEntity
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

class NoteRepository(
    private val dailyNoteDao: DailyNoteDao,
    private val regularNoteDao: RegularNoteDao
) {
    // --- Daily Quick Notes System (Date-Based Document + Entries) ---

    fun observeAllDailyNotes(): Flow<List<DailyNoteWithEntries>> =
        dailyNoteDao.observeAllDailyNotesWithEntries()

    fun observeTodayDailyNote(): Flow<DailyNoteWithEntries?> =
        dailyNoteDao.observeDailyNoteByDate(todayDateString())

    fun observeAllQuickEntries(): Flow<List<QuickNoteEntryEntity>> =
        dailyNoteDao.observeAllEntries()

    fun todayDateString(): String = LocalDate.now().toString()

    suspend fun getOrCreateDailyNoteForDate(dateString: String): DailyNoteEntity {
        val existing = dailyNoteDao.getDailyNoteByDate(dateString)
        if (existing != null) return existing

        val now = System.currentTimeMillis()
        val candidate = DailyNoteEntity(
            id = UUID.randomUUID().toString(),
            noteDate = dateString,
            createdAt = now,
            updatedAt = now
        )
        dailyNoteDao.insertDailyNote(candidate)
        return dailyNoteDao.getDailyNoteByDate(dateString) ?: candidate
    }

    /**
     * Saves a Quick Note Entry under today's Daily Document (or updates an existing entry in-place
     * without ever creating duplicates or mixing calendar dates).
     */
    suspend fun saveQuickEntry(
        entryId: String?,
        title: String,
        content: String,
        isPinned: Boolean = false,
        color: Long = 0L
    ): QuickNoteEntryEntity {
        val now = System.currentTimeMillis()
        val resolvedTitle = title.ifBlank { "Untitled Note" }

        if (!entryId.isNullOrBlank()) {
            val existing = dailyNoteDao.getEntryById(entryId)
            if (existing != null) {
                val updated = existing.copy(
                    title = resolvedTitle,
                    content = content,
                    isPinned = isPinned,
                    color = color,
                    updatedAt = now
                )
                dailyNoteDao.updateEntry(updated)
                dailyNoteDao.touchDailyNote(existing.dailyNoteId, now)
                return updated
            }
        }

        val todayDoc = getOrCreateDailyNoteForDate(todayDateString())
        val newId = entryId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val newEntry = QuickNoteEntryEntity(
            id = newId,
            dailyNoteId = todayDoc.id,
            title = resolvedTitle,
            content = content,
            isPinned = isPinned,
            color = color,
            createdAt = now,
            updatedAt = now
        )
        dailyNoteDao.upsertEntry(newEntry)
        dailyNoteDao.touchDailyNote(todayDoc.id, now)
        return newEntry
    }

    suspend fun getQuickEntryById(entryId: String): QuickNoteEntryEntity? =
        dailyNoteDao.getEntryById(entryId)

    suspend fun togglePinQuickEntry(entryId: String) {
        val existing = dailyNoteDao.getEntryById(entryId) ?: return
        val now = System.currentTimeMillis()
        dailyNoteDao.updateEntry(existing.copy(isPinned = !existing.isPinned, updatedAt = now))
        dailyNoteDao.touchDailyNote(existing.dailyNoteId, now)
    }

    suspend fun deleteQuickEntry(entryId: String) {
        dailyNoteDao.deleteEntryById(entryId)
        dailyNoteDao.pruneEmptyDailyNotes()
    }

    // --- Regular Notes System (Independent Notes) ---

    fun observeActiveRegularNotes(): Flow<List<RegularNoteEntity>> =
        regularNoteDao.observeActiveNotes()

    fun observePinnedRegularNotes(): Flow<List<RegularNoteEntity>> =
        regularNoteDao.observePinnedNotes()

    fun observeTrashedRegularNotes(): Flow<List<RegularNoteEntity>> =
        regularNoteDao.observeTrashedNotes()

    suspend fun getRegularNoteById(id: String): RegularNoteEntity? =
        regularNoteDao.getNoteById(id)

    suspend fun saveRegularNote(
        id: String?,
        title: String,
        content: String,
        contentHtml: String = "",
        isPinned: Boolean = false,
        isFavorite: Boolean = false,
        color: Long = 0L
    ): RegularNoteEntity {
        val now = System.currentTimeMillis()
        val existing = id?.takeIf { it.isNotBlank() }?.let { regularNoteDao.getNoteById(it) }
        val resolvedTitle = title.ifBlank { "Untitled Note" }

        val entity = if (existing != null) {
            existing.copy(
                title = resolvedTitle,
                content = content,
                contentHtml = contentHtml,
                isPinned = isPinned,
                isFavorite = isFavorite,
                color = color,
                updatedAt = now
            )
        } else {
            RegularNoteEntity(
                id = id?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
                title = resolvedTitle,
                content = content,
                contentHtml = contentHtml,
                createdAt = now,
                updatedAt = now,
                isPinned = isPinned,
                isFavorite = isFavorite,
                color = color,
                isTrashed = false,
                trashedAt = null
            )
        }
        regularNoteDao.upsertNote(entity)
        return entity
    }

    suspend fun togglePinRegularNote(id: String) {
        val existing = regularNoteDao.getNoteById(id) ?: return
        regularNoteDao.setPinned(id, !existing.isPinned, System.currentTimeMillis())
    }

    suspend fun toggleFavoriteRegularNote(id: String) {
        val existing = regularNoteDao.getNoteById(id) ?: return
        regularNoteDao.setFavorite(id, !existing.isFavorite, System.currentTimeMillis())
    }

    suspend fun renameRegularNote(id: String, newTitle: String) {
        val resolved = newTitle.trim().ifBlank { "Untitled Note" }
        regularNoteDao.updateTitle(id, resolved, System.currentTimeMillis())
    }

    suspend fun duplicateRegularNote(id: String): RegularNoteEntity? {
        val existing = regularNoteDao.getNoteById(id) ?: return null
        val now = System.currentTimeMillis()
        val copy = existing.copy(
            id = UUID.randomUUID().toString(),
            title = "${existing.title} (Copy)",
            createdAt = now,
            updatedAt = now,
            isPinned = false,
            isTrashed = false,
            trashedAt = null
        )
        regularNoteDao.upsertNote(copy)
        return copy
    }

    suspend fun moveRegularNoteToTrash(id: String) {
        regularNoteDao.moveToTrash(id, System.currentTimeMillis())
    }

    suspend fun restoreRegularNote(id: String) {
        regularNoteDao.restoreFromTrash(id, System.currentTimeMillis())
    }

    suspend fun deleteRegularNotePermanently(id: String) {
        regularNoteDao.deletePermanently(id)
    }

    suspend fun emptyTrash() {
        regularNoteDao.emptyTrash()
    }

    suspend fun purgeExpiredTrash(retentionDays: Int) {
        if (retentionDays <= 0) return
        val cutoff = System.currentTimeMillis() - retentionDays * 86_400_000L
        regularNoteDao.purgeOldTrash(cutoff)
    }

    // --- Backup, Export, Import, Clear ---

    suspend fun exportAllAsJson(): String {
        val dailyDocs = dailyNoteDao.getAllDailyNotesOnce()
        val entries = dailyNoteDao.getAllEntriesOnce()
        val regular = regularNoteDao.getAllOnce()

        val root = JSONObject().apply {
            put("app", "EdgeNote")
            put("version", 2)
            put("exportedAt", System.currentTimeMillis())

            put("dailyNotes", JSONArray().apply {
                dailyDocs.forEach { d ->
                    put(JSONObject().apply {
                        put("id", d.id)
                        put("noteDate", d.noteDate)
                        put("createdAt", d.createdAt)
                        put("updatedAt", d.updatedAt)
                    })
                }
            })

            put("quickEntries", JSONArray().apply {
                entries.forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id)
                        put("dailyNoteId", e.dailyNoteId)
                        put("title", e.title)
                        put("content", e.content)
                        put("isPinned", e.isPinned)
                        put("color", e.color)
                        put("createdAt", e.createdAt)
                        put("updatedAt", e.updatedAt)
                    })
                }
            })

            put("regularNotes", JSONArray().apply {
                regular.forEach { r ->
                    put(JSONObject().apply {
                        put("id", r.id)
                        put("title", r.title)
                        put("content", r.content)
                        put("contentHtml", r.contentHtml)
                        put("createdAt", r.createdAt)
                        put("updatedAt", r.updatedAt)
                        put("isPinned", r.isPinned)
                        put("isFavorite", r.isFavorite)
                        put("color", r.color)
                        put("isTrashed", r.isTrashed)
                        put("trashedAt", r.trashedAt ?: JSONObject.NULL)
                    })
                }
            })
        }
        return root.toString(2)
    }

    suspend fun importAllFromJson(jsonString: String): Int {
        val root = JSONObject(jsonString)
        var importedCount = 0

        val dailyArr = root.optJSONArray("dailyNotes")
        if (dailyArr != null) {
            for (i in 0 until dailyArr.length()) {
                val obj = dailyArr.getJSONObject(i)
                val entity = DailyNoteEntity(
                    id = obj.getString("id"),
                    noteDate = obj.getString("noteDate"),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                )
                dailyNoteDao.insertDailyNote(entity)
            }
        }

        val entryArr = root.optJSONArray("quickEntries")
        if (entryArr != null) {
            for (i in 0 until entryArr.length()) {
                val obj = entryArr.getJSONObject(i)
                val entry = QuickNoteEntryEntity(
                    id = obj.getString("id"),
                    dailyNoteId = obj.getString("dailyNoteId"),
                    title = obj.optString("title", "Untitled Note"),
                    content = obj.optString("content", ""),
                    isPinned = obj.optBoolean("isPinned", false),
                    color = obj.optLong("color", 0L),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                )
                if (dailyNoteDao.getDailyNoteById(entry.dailyNoteId) != null) {
                    dailyNoteDao.upsertEntry(entry)
                    importedCount++
                }
            }
        }

        val regArr = root.optJSONArray("regularNotes")
        if (regArr != null) {
            for (i in 0 until regArr.length()) {
                val obj = regArr.getJSONObject(i)
                val note = RegularNoteEntity(
                    id = obj.getString("id"),
                    title = obj.optString("title", "Untitled Note"),
                    content = obj.optString("content", ""),
                    contentHtml = obj.optString("contentHtml", ""),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    isPinned = obj.optBoolean("isPinned", false),
                    isFavorite = obj.optBoolean("isFavorite", false),
                    color = obj.optLong("color", 0L),
                    isTrashed = obj.optBoolean("isTrashed", false),
                    trashedAt = if (obj.isNull("trashedAt")) null else obj.optLong("trashedAt")
                )
                regularNoteDao.upsertNote(note)
                importedCount++
            }
        }
        return importedCount
    }

    suspend fun clearAllData() {
        dailyNoteDao.clearAllEntries()
        dailyNoteDao.clearAllDailyNotes()
        regularNoteDao.clearAll()
    }
}
