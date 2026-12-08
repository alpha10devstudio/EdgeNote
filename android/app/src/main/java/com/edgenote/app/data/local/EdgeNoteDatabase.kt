package com.edgenote.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        DailyNoteEntity::class,
        QuickNoteEntryEntity::class,
        RegularNoteEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class EdgeNoteDatabase : RoomDatabase() {
    abstract fun dailyNoteDao(): DailyNoteDao
    abstract fun regularNoteDao(): RegularNoteDao

    companion object {
        @Volatile
        private var INSTANCE: EdgeNoteDatabase? = null

        fun getInstance(context: Context): EdgeNoteDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    EdgeNoteDatabase::class.java,
                    "edgenote.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
