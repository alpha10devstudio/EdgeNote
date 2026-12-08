package com.edgenote.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DailyNoteEntity::class,
        QuickNoteEntryEntity::class,
        RegularNoteEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class EdgeNoteDatabase : RoomDatabase() {
    abstract fun dailyNoteDao(): DailyNoteDao
    abstract fun regularNoteDao(): RegularNoteDao

    companion object {
        @Volatile
        private var INSTANCE: EdgeNoteDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE regular_notes ADD COLUMN content_html TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE regular_notes ADD COLUMN is_favorite INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): EdgeNoteDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    EdgeNoteDatabase::class.java,
                    "edgenote.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
