package com.edgenote.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "edgenote_settings")

enum class HandleSide { LEFT, RIGHT }
enum class HandleSize { SMALL, MEDIUM, LARGE }
enum class ThemeMode { DARK, LIGHT, SYSTEM }
enum class ViewMode { LIST, GRID }
enum class RibbonPosition { TOP, BOTTOM }
enum class SortOption {
    RECENTLY_EDITED,
    RECENTLY_CREATED,
    OLDEST_FIRST,
    ALPHA_ASC,
    ALPHA_DESC
}

data class EdgeNoteSettings(
    val handleEnabled: Boolean = true,
    val handleSide: HandleSide = HandleSide.RIGHT,
    val handleYFraction: Float = 0.42f,
    val handleSize: HandleSize = HandleSize.MEDIUM,
    val handleOpacity: Float = 0.85f,
    val handleColor: Long = 0xFFA5B4FC,
    val positionLocked: Boolean = false,

    val panelHeightPercent: Int = 45,
    val autoFocus: Boolean = true,
    val autoKeyboard: Boolean = true,
    val autoSave: Boolean = true,
    val outsideTapMinimize: Boolean = true,
    val swipeDownMinimize: Boolean = true,

    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentColor: Long = 0xFFA5B4FC,
    val fontSizeScale: Float = 1.0f,
    val compactCards: Boolean = false,
    val defaultView: ViewMode = ViewMode.LIST,

    val defaultNoteColor: Long = 0L,
    val defaultSort: SortOption = SortOption.RECENTLY_EDITED,
    val confirmBeforeDelete: Boolean = true,
    val autoSaveIntervalMs: Long = 650L,
    val trashRetentionDays: Int = 30,
    val ribbonPosition: RibbonPosition = RibbonPosition.BOTTOM,

    // Crash-safe quick draft recovery
    val draftTargetId: String = "",
    val draftTitle: String = "",
    val draftContent: String = "",
    val draftIsRegularNote: Boolean = false
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val HANDLE_ENABLED = booleanPreferencesKey("handle_enabled")
        val HANDLE_SIDE = stringPreferencesKey("handle_side")
        val HANDLE_Y_FRACTION = floatPreferencesKey("handle_y_fraction")
        val HANDLE_SIZE = stringPreferencesKey("handle_size")
        val HANDLE_OPACITY = floatPreferencesKey("handle_opacity")
        val HANDLE_COLOR = longPreferencesKey("handle_color")
        val POSITION_LOCKED = booleanPreferencesKey("position_locked")

        val PANEL_HEIGHT_PERCENT = intPreferencesKey("panel_height_percent")
        val AUTO_FOCUS = booleanPreferencesKey("auto_focus")
        val AUTO_KEYBOARD = booleanPreferencesKey("auto_keyboard")
        val AUTO_SAVE = booleanPreferencesKey("auto_save")
        val OUTSIDE_TAP_MINIMIZE = booleanPreferencesKey("outside_tap_minimize")
        val SWIPE_DOWN_MINIMIZE = booleanPreferencesKey("swipe_down_minimize")

        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR = longPreferencesKey("accent_color")
        val FONT_SIZE_SCALE = floatPreferencesKey("font_size_scale")
        val COMPACT_CARDS = booleanPreferencesKey("compact_cards")
        val DEFAULT_VIEW = stringPreferencesKey("default_view")

        val DEFAULT_NOTE_COLOR = longPreferencesKey("default_note_color")
        val DEFAULT_SORT = stringPreferencesKey("default_sort")
        val CONFIRM_BEFORE_DELETE = booleanPreferencesKey("confirm_before_delete")
        val AUTO_SAVE_INTERVAL_MS = longPreferencesKey("auto_save_interval_ms")
        val TRASH_RETENTION_DAYS = intPreferencesKey("trash_retention_days")
        val RIBBON_POSITION = stringPreferencesKey("ribbon_position")

        val DRAFT_TARGET_ID = stringPreferencesKey("draft_target_id")
        val DRAFT_TITLE = stringPreferencesKey("draft_title")
        val DRAFT_CONTENT = stringPreferencesKey("draft_content")
        val DRAFT_IS_REGULAR = booleanPreferencesKey("draft_is_regular")
    }

    val settingsFlow: Flow<EdgeNoteSettings> = context.dataStore.data.map { prefs ->
        EdgeNoteSettings(
            handleEnabled = prefs[Keys.HANDLE_ENABLED] ?: true,
            handleSide = runCatching { HandleSide.valueOf(prefs[Keys.HANDLE_SIDE] ?: "RIGHT") }.getOrDefault(HandleSide.RIGHT),
            handleYFraction = (prefs[Keys.HANDLE_Y_FRACTION] ?: 0.42f).coerceIn(0.08f, 0.85f),
            handleSize = runCatching { HandleSize.valueOf(prefs[Keys.HANDLE_SIZE] ?: "MEDIUM") }.getOrDefault(HandleSize.MEDIUM),
            handleOpacity = (prefs[Keys.HANDLE_OPACITY] ?: 0.85f).coerceIn(0.25f, 1.0f),
            handleColor = prefs[Keys.HANDLE_COLOR] ?: 0xFFA5B4FC,
            positionLocked = prefs[Keys.POSITION_LOCKED] ?: false,

            panelHeightPercent = prefs[Keys.PANEL_HEIGHT_PERCENT] ?: 45,
            autoFocus = prefs[Keys.AUTO_FOCUS] ?: true,
            autoKeyboard = prefs[Keys.AUTO_KEYBOARD] ?: true,
            autoSave = prefs[Keys.AUTO_SAVE] ?: true,
            outsideTapMinimize = prefs[Keys.OUTSIDE_TAP_MINIMIZE] ?: true,
            swipeDownMinimize = prefs[Keys.SWIPE_DOWN_MINIMIZE] ?: true,

            themeMode = runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: "DARK") }.getOrDefault(ThemeMode.DARK),
            accentColor = prefs[Keys.ACCENT_COLOR] ?: 0xFFA5B4FC,
            fontSizeScale = prefs[Keys.FONT_SIZE_SCALE] ?: 1.0f,
            compactCards = prefs[Keys.COMPACT_CARDS] ?: false,
            defaultView = runCatching { ViewMode.valueOf(prefs[Keys.DEFAULT_VIEW] ?: "LIST") }.getOrDefault(ViewMode.LIST),

            defaultNoteColor = prefs[Keys.DEFAULT_NOTE_COLOR] ?: 0L,
            defaultSort = runCatching { SortOption.valueOf(prefs[Keys.DEFAULT_SORT] ?: "RECENTLY_EDITED") }.getOrDefault(SortOption.RECENTLY_EDITED),
            confirmBeforeDelete = prefs[Keys.CONFIRM_BEFORE_DELETE] ?: true,
            autoSaveIntervalMs = prefs[Keys.AUTO_SAVE_INTERVAL_MS] ?: 650L,
            trashRetentionDays = prefs[Keys.TRASH_RETENTION_DAYS] ?: 30,
            ribbonPosition = runCatching { RibbonPosition.valueOf(prefs[Keys.RIBBON_POSITION] ?: "BOTTOM") }.getOrDefault(RibbonPosition.BOTTOM),

            draftTargetId = prefs[Keys.DRAFT_TARGET_ID] ?: "",
            draftTitle = prefs[Keys.DRAFT_TITLE] ?: "",
            draftContent = prefs[Keys.DRAFT_CONTENT] ?: "",
            draftIsRegularNote = prefs[Keys.DRAFT_IS_REGULAR] ?: false
        )
    }

    suspend fun updateHandleEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.HANDLE_ENABLED] = enabled }
    suspend fun updateHandleSide(side: HandleSide) = context.dataStore.edit { it[Keys.HANDLE_SIDE] = side.name }
    suspend fun updateHandleYFraction(fraction: Float) = context.dataStore.edit { it[Keys.HANDLE_Y_FRACTION] = fraction.coerceIn(0.08f, 0.85f) }
    suspend fun updateHandleSize(size: HandleSize) = context.dataStore.edit { it[Keys.HANDLE_SIZE] = size.name }
    suspend fun updateHandleOpacity(opacity: Float) = context.dataStore.edit { it[Keys.HANDLE_OPACITY] = opacity.coerceIn(0.25f, 1.0f) }
    suspend fun updateHandleColor(color: Long) = context.dataStore.edit { it[Keys.HANDLE_COLOR] = color }
    suspend fun updatePositionLocked(locked: Boolean) = context.dataStore.edit { it[Keys.POSITION_LOCKED] = locked }

    suspend fun updatePanelHeight(percent: Int) = context.dataStore.edit { it[Keys.PANEL_HEIGHT_PERCENT] = percent }
    suspend fun updateAutoFocus(enabled: Boolean) = context.dataStore.edit { it[Keys.AUTO_FOCUS] = enabled }
    suspend fun updateAutoKeyboard(enabled: Boolean) = context.dataStore.edit { it[Keys.AUTO_KEYBOARD] = enabled }
    suspend fun updateAutoSave(enabled: Boolean) = context.dataStore.edit { it[Keys.AUTO_SAVE] = enabled }
    suspend fun updateOutsideTapMinimize(enabled: Boolean) = context.dataStore.edit { it[Keys.OUTSIDE_TAP_MINIMIZE] = enabled }
    suspend fun updateSwipeDownMinimize(enabled: Boolean) = context.dataStore.edit { it[Keys.SWIPE_DOWN_MINIMIZE] = enabled }

    suspend fun updateThemeMode(mode: ThemeMode) = context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    suspend fun updateAccentColor(color: Long) = context.dataStore.edit { it[Keys.ACCENT_COLOR] = color }
    suspend fun updateFontSizeScale(scale: Float) = context.dataStore.edit { it[Keys.FONT_SIZE_SCALE] = scale }
    suspend fun updateCompactCards(compact: Boolean) = context.dataStore.edit { it[Keys.COMPACT_CARDS] = compact }
    suspend fun updateDefaultView(view: ViewMode) = context.dataStore.edit { it[Keys.DEFAULT_VIEW] = view.name }

    suspend fun updateDefaultNoteColor(color: Long) = context.dataStore.edit { it[Keys.DEFAULT_NOTE_COLOR] = color }
    suspend fun updateDefaultSort(sort: SortOption) = context.dataStore.edit { it[Keys.DEFAULT_SORT] = sort.name }
    suspend fun updateConfirmBeforeDelete(confirm: Boolean) = context.dataStore.edit { it[Keys.CONFIRM_BEFORE_DELETE] = confirm }
    suspend fun updateAutoSaveInterval(ms: Long) = context.dataStore.edit { it[Keys.AUTO_SAVE_INTERVAL_MS] = ms }
    suspend fun updateTrashRetentionDays(days: Int) = context.dataStore.edit { it[Keys.TRASH_RETENTION_DAYS] = days }
    suspend fun updateRibbonPosition(position: RibbonPosition) = context.dataStore.edit { it[Keys.RIBBON_POSITION] = position.name }

    suspend fun saveDraft(targetId: String, title: String, content: String, isRegularNote: Boolean) {
        context.dataStore.edit {
            it[Keys.DRAFT_TARGET_ID] = targetId
            it[Keys.DRAFT_TITLE] = title
            it[Keys.DRAFT_CONTENT] = content
            it[Keys.DRAFT_IS_REGULAR] = isRegularNote
        }
    }

    suspend fun clearDraft() {
        context.dataStore.edit {
            it[Keys.DRAFT_TARGET_ID] = ""
            it[Keys.DRAFT_TITLE] = ""
            it[Keys.DRAFT_CONTENT] = ""
            it[Keys.DRAFT_IS_REGULAR] = false
        }
    }
}
