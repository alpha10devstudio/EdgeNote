package com.edgenote.app.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.edgenote.app.EdgeNoteApp
import com.edgenote.app.data.local.DailyNoteWithEntries
import com.edgenote.app.data.local.QuickNoteEntryEntity
import com.edgenote.app.data.local.RegularNoteEntity
import com.edgenote.app.data.preferences.EdgeNoteSettings
import com.edgenote.app.data.preferences.HandleSide
import com.edgenote.app.data.preferences.HandleSize
import com.edgenote.app.data.preferences.RibbonPosition
import com.edgenote.app.data.preferences.SortOption
import com.edgenote.app.data.preferences.ThemeMode
import com.edgenote.app.data.preferences.ViewMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class NoteFilter { ALL, PINNED, UNPINNED }

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as EdgeNoteApp
    val repository = app.repository
    val settingsStore = app.settingsDataStore

    val settings: StateFlow<EdgeNoteSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EdgeNoteSettings())

    val dailyNotes: StateFlow<List<DailyNoteWithEntries>> = repository.observeAllDailyNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val regularNotes: StateFlow<List<RegularNoteEntity>> = repository.observeActiveRegularNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pinnedNotes: StateFlow<List<RegularNoteEntity>> = repository.observePinnedRegularNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashedNotes: StateFlow<List<RegularNoteEntity>> = repository.observeTrashedRegularNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedDailyDate = MutableStateFlow<String?>(null)
    val selectedDailyDate: StateFlow<String?> = _selectedDailyDate.asStateFlow()

    private val _initReady = MutableStateFlow(false)
    val initReady: StateFlow<Boolean> = _initReady.asStateFlow()

    private val _initProgress = MutableStateFlow(0.15f)
    val initProgress: StateFlow<Float> = _initProgress.asStateFlow()

    private val _initError = MutableStateFlow<String?>(null)
    val initError: StateFlow<String?> = _initError.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching {
                _initProgress.value = 0.35f
                settingsStore.settingsFlow.collect { current ->
                    _initProgress.value = 0.75f
                    repository.purgeExpiredTrash(current.trashRetentionDays)
                    _initProgress.value = 1.0f
                    _initReady.value = true
                }
            }.onFailure { err ->
                _initError.value = err.message ?: "Failed to initialize workspace"
                _initReady.value = true
            }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedDailyDate(date: String?) {
        _selectedDailyDate.value = date
    }

    // --- Quick Note Entry Operations ---

    suspend fun saveQuickEntry(
        entryId: String?,
        title: String,
        content: String,
        isPinned: Boolean,
        color: Long
    ): QuickNoteEntryEntity = repository.saveQuickEntry(entryId, title, content, isPinned, color)

    fun togglePinQuickEntry(entryId: String) {
        viewModelScope.launch { repository.togglePinQuickEntry(entryId) }
    }

    fun deleteQuickEntry(entryId: String) {
        viewModelScope.launch { repository.deleteQuickEntry(entryId) }
    }

    // --- Regular Note Operations ---

    suspend fun saveRegularNote(
        id: String?,
        title: String,
        content: String,
        contentHtml: String = "",
        isPinned: Boolean,
        isFavorite: Boolean = false,
        color: Long
    ): RegularNoteEntity = repository.saveRegularNote(id, title, content, contentHtml, isPinned, isFavorite, color)

    fun togglePinRegularNote(id: String) {
        viewModelScope.launch { repository.togglePinRegularNote(id) }
    }

    fun toggleFavoriteRegularNote(id: String) {
        viewModelScope.launch { repository.toggleFavoriteRegularNote(id) }
    }

    fun renameRegularNote(id: String, newTitle: String) {
        viewModelScope.launch { repository.renameRegularNote(id, newTitle) }
    }

    fun duplicateRegularNote(id: String) {
        viewModelScope.launch { repository.duplicateRegularNote(id) }
    }

    fun moveRegularNoteToTrash(id: String) {
        viewModelScope.launch { repository.moveRegularNoteToTrash(id) }
    }

    fun bulkMoveToTrash(ids: Collection<String>) {
        viewModelScope.launch {
            ids.forEach { repository.moveRegularNoteToTrash(it) }
        }
    }

    fun restoreRegularNote(id: String) {
        viewModelScope.launch { repository.restoreRegularNote(id) }
    }

    fun deleteRegularNotePermanently(id: String) {
        viewModelScope.launch { repository.deleteRegularNotePermanently(id) }
    }

    fun bulkDeletePermanently(ids: Collection<String>) {
        viewModelScope.launch {
            ids.forEach { repository.deleteRegularNotePermanently(it) }
        }
    }

    fun emptyTrash() {
        viewModelScope.launch { repository.emptyTrash() }
    }

    // --- Settings Updates ---

    fun setHandleEnabled(enabled: Boolean) = viewModelScope.launch { settingsStore.updateHandleEnabled(enabled) }
    fun setHandleSide(side: HandleSide) = viewModelScope.launch { settingsStore.updateHandleSide(side) }
    fun setHandleSize(size: HandleSize) = viewModelScope.launch { settingsStore.updateHandleSize(size) }
    fun setHandleOpacity(opacity: Float) = viewModelScope.launch { settingsStore.updateHandleOpacity(opacity) }
    fun setHandleColor(color: Long) = viewModelScope.launch { settingsStore.updateHandleColor(color) }
    fun setPositionLocked(locked: Boolean) = viewModelScope.launch { settingsStore.updatePositionLocked(locked) }

    fun setPanelHeight(percent: Int) = viewModelScope.launch { settingsStore.updatePanelHeight(percent) }
    fun setAutoFocus(enabled: Boolean) = viewModelScope.launch { settingsStore.updateAutoFocus(enabled) }
    fun setAutoKeyboard(enabled: Boolean) = viewModelScope.launch { settingsStore.updateAutoKeyboard(enabled) }
    fun setAutoSave(enabled: Boolean) = viewModelScope.launch { settingsStore.updateAutoSave(enabled) }
    fun setOutsideTapMinimize(enabled: Boolean) = viewModelScope.launch { settingsStore.updateOutsideTapMinimize(enabled) }
    fun setSwipeDownMinimize(enabled: Boolean) = viewModelScope.launch { settingsStore.updateSwipeDownMinimize(enabled) }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsStore.updateThemeMode(mode) }
    fun setAccentColor(color: Long) = viewModelScope.launch { settingsStore.updateAccentColor(color) }
    fun setFontSizeScale(scale: Float) = viewModelScope.launch { settingsStore.updateFontSizeScale(scale) }
    fun setCompactCards(compact: Boolean) = viewModelScope.launch { settingsStore.updateCompactCards(compact) }
    fun setDefaultView(view: ViewMode) = viewModelScope.launch { settingsStore.updateDefaultView(view) }

    fun setDefaultNoteColor(color: Long) = viewModelScope.launch { settingsStore.updateDefaultNoteColor(color) }
    fun setDefaultSort(sort: SortOption) = viewModelScope.launch { settingsStore.updateDefaultSort(sort) }
    fun setConfirmBeforeDelete(confirm: Boolean) = viewModelScope.launch { settingsStore.updateConfirmBeforeDelete(confirm) }
    fun setAutoSaveInterval(ms: Long) = viewModelScope.launch { settingsStore.updateAutoSaveInterval(ms) }
    fun setTrashRetentionDays(days: Int) = viewModelScope.launch { settingsStore.updateTrashRetentionDays(days) }
    fun setRibbonPosition(pos: RibbonPosition) = viewModelScope.launch { settingsStore.updateRibbonPosition(pos) }

    suspend fun exportBackupJson(): String = repository.exportAllAsJson()
    suspend fun importBackupJson(json: String): Int = repository.importAllFromJson(json)
    fun clearAllData() = viewModelScope.launch { repository.clearAllData() }
}
