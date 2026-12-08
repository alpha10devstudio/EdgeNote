package com.edgenote.app.floating

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.edgenote.app.EdgeNoteApp
import com.edgenote.app.MainActivity
import com.edgenote.app.data.local.QuickNoteEntryEntity
import com.edgenote.app.data.local.RegularNoteEntity
import com.edgenote.app.data.preferences.EdgeNoteSettings
import com.edgenote.app.data.preferences.HandleSide
import com.edgenote.app.ui.theme.EdgeNoteTheme
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.roundToInt

private enum class OverlayMode {
    HANDLE_ONLY,
    ACTION_BAR,
    QUICK_PANEL,
    QUICK_LIST
}

class FloatingService : Service() {

    private lateinit var windowManager: WindowManager
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var activeView: ComposeView? = null
    private var activeParams: WindowManager.LayoutParams? = null

    private val app by lazy { application as EdgeNoteApp }
    private val currentSettings = MutableStateFlow(EdgeNoteSettings())
    private val overlayMode = MutableStateFlow(OverlayMode.HANDLE_ONLY)

    // Quick Panel editor state
    private val editingId = MutableStateFlow<String?>(null)
    private val editingIsRegular = MutableStateFlow(false)
    private val editingTitle = MutableStateFlow("")
    private val editingContent = MutableStateFlow("")
    private val editingPinned = MutableStateFlow(false)
    private val editingColor = MutableStateFlow(0L)
    private val saveIndicator = MutableStateFlow("")

    private val quickEntriesFlow by lazy { app.repository.observeAllQuickEntries() }
    private val regularNotesFlow by lazy { app.repository.observeActiveRegularNotes() }

    private var autoSaveJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        startForegroundNotification()

        lifecycleOwner = OverlayLifecycleOwner().apply { onCreate() }

        serviceScope.launch {
            app.settingsDataStore.settingsFlow.collect { settings ->
                currentSettings.value = settings
                if (!settings.handleEnabled) {
                    removeOverlayView()
                    stopSelf()
                } else {
                    if (activeView == null) {
                        attachOverlayForMode(overlayMode.value, settings)
                    } else if (overlayMode.value == OverlayMode.HANDLE_ONLY) {
                        updateHandleLayoutParams(settings)
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        serviceScope.launch { flushPendingSave() }
        removeOverlayView()
        lifecycleOwner?.onDestroy()
        lifecycleOwner = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundNotification() {
        val channelId = "edgenote_floating_channel_v2"
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // Remove legacy channel whose badge flag defaulted to true
            runCatching { nm.deleteNotificationChannel("edgenote_floating_channel") }
            val channel = NotificationChannel(
                channelId,
                "EdgeNote Floating Handle",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Keeps the EdgeNote floating edge handle ready over other apps"
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
                setSound(null, null)
            }
            nm.createNotificationChannel(channel)
        }

        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("EdgeNote")
            .setContentText("Floating Edge Handle is active")
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setNumber(0)
            .setBadgeIconType(NotificationCompat.BADGE_ICON_NONE)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(1001, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1001, notification)
        }
    }

    private fun overlayWindowType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    private fun switchMode(mode: OverlayMode) {
        overlayMode.value = mode
        attachOverlayForMode(mode, currentSettings.value)
    }

    private fun removeOverlayView() {
        activeView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        activeView = null
        activeParams = null
    }

    private fun updateHandleLayoutParams(settings: EdgeNoteSettings) {
        val view = activeView ?: return
        val params = activeParams ?: return
        val displayMetrics = resources.displayMetrics
        params.gravity = (if (settings.handleSide == HandleSide.RIGHT) Gravity.END else Gravity.START) or Gravity.TOP
        params.y = (displayMetrics.heightPixels * settings.handleYFraction).roundToInt()
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun attachOverlayForMode(mode: OverlayMode, settings: EdgeNoteSettings) {
        removeOverlayView()
        val owner = lifecycleOwner ?: return
        val displayMetrics = resources.displayMetrics

        val params = when (mode) {
            OverlayMode.HANDLE_ONLY -> WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = (if (settings.handleSide == HandleSide.RIGHT) Gravity.END else Gravity.START) or Gravity.TOP
                x = 0
                y = (displayMetrics.heightPixels * settings.handleYFraction).roundToInt()
            }

            OverlayMode.ACTION_BAR -> WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                overlayWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
            }

            OverlayMode.QUICK_PANEL, OverlayMode.QUICK_LIST -> WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                overlayWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
            }
        }

        val composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                val liveSettings by currentSettings.collectAsState()
                val currentMode by overlayMode.collectAsState()
                val entries by quickEntriesFlow.collectAsState(initial = emptyList())
                val regulars by regularNotesFlow.collectAsState(initial = emptyList())

                EdgeNoteTheme(
                    themeMode = liveSettings.themeMode.name,
                    accentHex = liveSettings.accentColor,
                    fontScale = liveSettings.fontSizeScale
                ) {
                    when (currentMode) {
                        OverlayMode.HANDLE_ONLY -> EdgeHandleContent(
                            settings = liveSettings,
                            onSingleTap = { openQuickPanelFreshOrDraft(liveSettings) },
                            onSwipeInward = { openQuickPanelFreshOrDraft(liveSettings) },
                            onLongPress = { switchMode(OverlayMode.ACTION_BAR) },
                            onVerticalDragDelta = { dy ->
                                activeParams?.let { p ->
                                    val maxH = (resources.displayMetrics.heightPixels * 0.85f).roundToInt()
                                    val minH = (resources.displayMetrics.heightPixels * 0.08f).roundToInt()
                                    p.y = (p.y + dy.roundToInt()).coerceIn(minH, maxH)
                                    runCatching { windowManager.updateViewLayout(this, p) }
                                }
                            },
                            onDragEnd = {
                                activeParams?.let { p ->
                                    val fraction = p.y.toFloat() / resources.displayMetrics.heightPixels.toFloat()
                                    serviceScope.launch { app.settingsDataStore.updateHandleYFraction(fraction) }
                                }
                            }
                        )

                        OverlayMode.ACTION_BAR -> QuickActionBarContent(
                            handleSide = liveSettings.handleSide,
                            onNewNote = { openQuickPanelBlank() },
                            onAllNotes = { switchMode(OverlayMode.QUICK_LIST) },
                            onPasteAndSave = { handlePasteAndSave() },
                            onSwitchSide = {
                                val nextSide = if (liveSettings.handleSide == HandleSide.RIGHT) HandleSide.LEFT else HandleSide.RIGHT
                                serviceScope.launch {
                                    app.settingsDataStore.updateHandleSide(nextSide)
                                    switchMode(OverlayMode.HANDLE_ONLY)
                                }
                            },
                            onHide = {
                                serviceScope.launch {
                                    app.settingsDataStore.updateHandleEnabled(false)
                                }
                            },
                            onDismiss = { switchMode(OverlayMode.HANDLE_ONLY) }
                        )

                        OverlayMode.QUICK_PANEL -> {
                            val tId by editingId.collectAsState()
                            val isReg by editingIsRegular.collectAsState()
                            val title by editingTitle.collectAsState()
                            val content by editingContent.collectAsState()
                            val pinned by editingPinned.collectAsState()
                            val color by editingColor.collectAsState()
                            val status by saveIndicator.collectAsState()

                            QuickNotePanelContent(
                                settings = liveSettings,
                                targetId = tId,
                                isRegularNote = isReg,
                                initialTitle = title,
                                initialContent = content,
                                initialPinned = pinned,
                                initialColor = color,
                                saveIndicator = status,
                                onTitleChange = {
                                    editingTitle.value = it
                                    scheduleAutoSave()
                                },
                                onContentChange = {
                                    editingContent.value = it
                                    scheduleAutoSave()
                                },
                                onTogglePin = {
                                    editingPinned.value = !editingPinned.value
                                    scheduleAutoSave()
                                },
                                onColorChange = {
                                    editingColor.value = it
                                    scheduleAutoSave()
                                },
                                onCopyAll = {
                                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("EdgeNote", editingContent.value))
                                    saveIndicator.value = "Copied"
                                },
                                onSaveNow = {
                                    serviceScope.launch { flushPendingSave(explicit = true) }
                                },
                                onOpenAllNotes = {
                                    serviceScope.launch {
                                        flushPendingSave()
                                        switchMode(OverlayMode.QUICK_LIST)
                                    }
                                },
                                onMinimize = {
                                    serviceScope.launch {
                                        flushPendingSave()
                                        switchMode(OverlayMode.HANDLE_ONLY)
                                    }
                                },
                                onClose = {
                                    serviceScope.launch {
                                        flushPendingSave()
                                        app.settingsDataStore.clearDraft()
                                        resetEditorState()
                                        switchMode(OverlayMode.HANDLE_ONLY)
                                    }
                                }
                            )
                        }

                        OverlayMode.QUICK_LIST -> QuickNotesListContent(
                            quickEntries = entries,
                            regularNotes = regulars,
                            onNewQuickNote = { openQuickPanelBlank() },
                            onSelectQuickEntry = { entry -> openQuickEntryInPanel(entry) },
                            onSelectRegularNote = { note -> openRegularNoteInPanel(note) },
                            onClose = { switchMode(OverlayMode.HANDLE_ONLY) }
                        )
                    }
                }
            }
        }

        activeView = composeView
        activeParams = params
        runCatching { windowManager.addView(composeView, params) }
    }

    private fun openQuickPanelBlank() {
        resetEditorState()
        editingColor.value = currentSettings.value.defaultNoteColor
        switchMode(OverlayMode.QUICK_PANEL)
    }

    private fun openQuickPanelFreshOrDraft(settings: EdgeNoteSettings) {
        if (settings.draftContent.isNotBlank() || (settings.draftTitle.isNotBlank() && settings.draftTitle != "Untitled Note")) {
            editingId.value = settings.draftTargetId.takeIf { it.isNotBlank() }
            editingIsRegular.value = settings.draftIsRegularNote
            editingTitle.value = settings.draftTitle
            editingContent.value = settings.draftContent
            editingColor.value = settings.defaultNoteColor
            saveIndicator.value = "Draft restored"
        } else {
            resetEditorState()
            editingColor.value = settings.defaultNoteColor
        }
        switchMode(OverlayMode.QUICK_PANEL)
    }

    private fun openQuickEntryInPanel(entry: QuickNoteEntryEntity) {
        editingId.value = entry.id
        editingIsRegular.value = false
        editingTitle.value = entry.title
        editingContent.value = entry.content
        editingPinned.value = entry.isPinned
        editingColor.value = entry.color
        saveIndicator.value = ""
        switchMode(OverlayMode.QUICK_PANEL)
    }

    private fun openRegularNoteInPanel(note: RegularNoteEntity) {
        editingId.value = note.id
        editingIsRegular.value = true
        editingTitle.value = note.title
        editingContent.value = note.content
        editingPinned.value = note.isPinned
        editingColor.value = note.color
        saveIndicator.value = ""
        switchMode(OverlayMode.QUICK_PANEL)
    }

    private fun resetEditorState() {
        editingId.value = null
        editingIsRegular.value = false
        editingTitle.value = ""
        editingContent.value = ""
        editingPinned.value = false
        editingColor.value = 0L
        saveIndicator.value = ""
    }

    private fun scheduleAutoSave() {
        serviceScope.launch {
            app.settingsDataStore.saveDraft(
                targetId = editingId.value ?: "",
                title = editingTitle.value,
                content = editingContent.value,
                isRegularNote = editingIsRegular.value
            )
        }
        if (!currentSettings.value.autoSave) return
        autoSaveJob?.cancel()
        saveIndicator.value = "Editing..."
        autoSaveJob = serviceScope.launch {
            delay(currentSettings.value.autoSaveIntervalMs)
            flushPendingSave()
        }
    }

    private suspend fun flushPendingSave(explicit: Boolean = false) {
        autoSaveJob?.cancel()
        val content = editingContent.value
        val title = editingTitle.value
        val id = editingId.value
        if (id == null && content.isBlank() && title.isBlank()) return

        saveIndicator.value = "Saving..."
        if (editingIsRegular.value) {
            val existing = id?.let { app.repository.getRegularNoteById(it) }
            val saved = app.repository.saveRegularNote(
                id = id,
                title = title,
                content = content,
                contentHtml = existing?.contentHtml ?: "",
                isPinned = editingPinned.value,
                isFavorite = existing?.isFavorite ?: false,
                color = editingColor.value
            )
            editingId.value = saved.id
        } else {
            val saved = app.repository.saveQuickEntry(id, title, content, editingPinned.value, editingColor.value)
            editingId.value = saved.id
        }
        app.settingsDataStore.saveDraft(
            targetId = editingId.value ?: "",
            title = editingTitle.value,
            content = editingContent.value,
            isRegularNote = editingIsRegular.value
        )
        saveIndicator.value = if (explicit) "Saved" else "Saved"
    }

    private fun handlePasteAndSave() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip
        val text = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()?.trim()

        if (text.isNullOrBlank()) {
            Toast.makeText(this, "Clipboard is empty", Toast.LENGTH_SHORT).show()
            switchMode(OverlayMode.HANDLE_ONLY)
            return
        }

        serviceScope.launch {
            app.repository.saveQuickEntry(
                entryId = null,
                title = "Clipboard Note",
                content = text,
                isPinned = false,
                color = currentSettings.value.defaultNoteColor
            )
            Toast.makeText(this@FloatingService, "Saved clipboard note to Today", Toast.LENGTH_SHORT).show()
            switchMode(OverlayMode.HANDLE_ONLY)
        }
    }
}
