package com.edgenote.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(
    tableName = "daily_notes",
    indices = [Index(value = ["note_date"], unique = true)]
)
data class DailyNoteEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "note_date")
    val noteDate: String, // YYYY-MM-DD in device local timezone
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)

@Entity(
    tableName = "quick_note_entries",
    foreignKeys = [
        ForeignKey(
            entity = DailyNoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["daily_note_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["daily_note_id"])]
)
data class QuickNoteEntryEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "daily_note_id")
    val dailyNoteId: String,
    @ColumnInfo(name = "title")
    val title: String = "Untitled Note",
    @ColumnInfo(name = "content")
    val content: String,
    @ColumnInfo(name = "is_pinned")
    val isPinned: Boolean = false,
    @ColumnInfo(name = "color")
    val color: Long = 0L,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)

data class DailyNoteWithEntries(
    @Embedded val dailyNote: DailyNoteEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "daily_note_id"
    )
    val entries: List<QuickNoteEntryEntity>
)

@Entity(tableName = "regular_notes")
data class RegularNoteEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "content")
    val content: String,
    @ColumnInfo(name = "content_html", defaultValue = "")
    val contentHtml: String = "",
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    @ColumnInfo(name = "is_pinned")
    val isPinned: Boolean = false,
    @ColumnInfo(name = "is_favorite", defaultValue = "0")
    val isFavorite: Boolean = false,
    @ColumnInfo(name = "color")
    val color: Long = 0L,
    @ColumnInfo(name = "is_trashed")
    val isTrashed: Boolean = false,
    @ColumnInfo(name = "trashed_at")
    val trashedAt: Long? = null
)
