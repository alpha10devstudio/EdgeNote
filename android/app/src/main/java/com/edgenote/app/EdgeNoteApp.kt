package com.edgenote.app

import android.app.Application
import com.edgenote.app.data.local.EdgeNoteDatabase
import com.edgenote.app.data.preferences.SettingsDataStore
import com.edgenote.app.data.repository.NoteRepository

class EdgeNoteApp : Application() {
    val database: EdgeNoteDatabase by lazy { EdgeNoteDatabase.getInstance(this) }
    val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(this) }
    val repository: NoteRepository by lazy {
        NoteRepository(
            dailyNoteDao = database.dailyNoteDao(),
            regularNoteDao = database.regularNoteDao()
        )
    }
}
