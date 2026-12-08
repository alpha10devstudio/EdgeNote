package com.edgenote.app.floating

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.edgenote.app.data.local.QuickNoteEntryEntity
import com.edgenote.app.data.local.RegularNoteEntity
import com.edgenote.app.data.preferences.EdgeNoteSettings
import com.edgenote.app.data.preferences.HandleSide
import com.edgenote.app.data.preferences.HandleSize
import com.edgenote.app.ui.components.DateFormatUtils
import com.edgenote.app.ui.components.NOTE_COLOR_OPTIONS
import com.edgenote.app.ui.theme.LocalEdgeNoteColors
import kotlin.math.abs

@Composable
fun EdgeHandleContent(
    settings: EdgeNoteSettings,
    onSingleTap: () -> Unit,
    onSwipeInward: () -> Unit,
    onLongPress: () -> Unit,
    onVerticalDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var isActive by remember { mutableStateOf(false) }

    val baseHeight = when (settings.handleSize) {
        HandleSize.SMALL -> 48.dp
        HandleSize.MEDIUM -> 56.dp
        HandleSize.LARGE -> 68.dp
    }
    val width by animateDpAsState(
        targetValue = if (isActive) 14.dp else 6.dp,
        animationSpec = tween(160),
        label = "handleWidth"
    )
    val height by animateDpAsState(
        targetValue = if (isActive) baseHeight + 14.dp else baseHeight,
        animationSpec = tween(160),
        label = "handleHeight"
    )

    val handleColor = Color(settings.handleColor)

    Box(
        modifier = Modifier
            .width(24.dp)
            .height(92.dp)
            .pointerInput(settings.handleSide, settings.positionLocked) {
                detectTapGestures(
                    onPress = {
                        isActive = true
                        tryAwaitRelease()
                        isActive = false
                    },
                    onTap = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSingleTap()
                    },
                    onLongPress = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress()
                    }
                )
            }
            .pointerInput(settings.handleSide, settings.positionLocked) {
                var triggeredSwipe = false
                var totalDx = 0f
                var totalDy = 0f
                detectDragGestures(
                    onDragStart = {
                        isActive = true
                        triggeredSwipe = false
                        totalDx = 0f
                        totalDy = 0f
                    },
                    onDragEnd = {
                        isActive = false
                        if (!triggeredSwipe && !settings.positionLocked) {
                            onDragEnd()
                        }
                    },
                    onDragCancel = {
                        isActive = false
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        totalDx += dragAmount.x
                        totalDy += dragAmount.y
                        val inward = if (settings.handleSide == HandleSide.RIGHT) -totalDx else totalDx
                        if (!triggeredSwipe && inward > 32f && abs(totalDx) > abs(totalDy)) {
                            triggeredSwipe = true
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSwipeInward()
                        } else if (!triggeredSwipe && !settings.positionLocked && abs(totalDy) > 6f) {
                            onVerticalDragDelta(dragAmount.y)
                        }
                    }
                )
            },
        contentAlignment = if (settings.handleSide == HandleSide.RIGHT) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 2.dp)
                .width(width)
                .height(height)
                .alpha(if (isActive) 1f else settings.handleOpacity)
                .clip(RoundedCornerShape(50))
                .background(handleColor)
        )
    }
}

@Composable
fun QuickActionBarContent(
    handleSide: HandleSide,
    onNewNote: () -> Unit,
    onAllNotes: () -> Unit,
    onPasteAndSave: () -> Unit,
    onSwitchSide: () -> Unit,
    onHide: () -> Unit,
    onDismiss: () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = if (handleSide == HandleSide.RIGHT) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(170)) + scaleIn(
                tween(180),
                initialScale = 0.85f,
                transformOrigin = TransformOrigin(
                    pivotFractionX = if (handleSide == HandleSide.RIGHT) 1f else 0f,
                    pivotFractionY = 0.5f
                )
            ),
            exit = fadeOut(tween(150)) + scaleOut(tween(150))
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xFF27365F),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuickBarIconButton(Icons.Rounded.EditNote, "New Note", onNewNote)
                    QuickBarIconButton(Icons.Rounded.MenuBook, "All Notes", onAllNotes)
                    QuickBarIconButton(Icons.Rounded.ContentPaste, "Paste and Save", onPasteAndSave)
                    QuickBarIconButton(Icons.Rounded.SwapHoriz, "Switch Side", onSwitchSide)
                    QuickBarIconButton(Icons.Rounded.VisibilityOff, "Hide Handle", onHide)
                }
            }
        }
    }
}

@Composable
private fun QuickBarIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(48.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
fun QuickNotePanelContent(
    settings: EdgeNoteSettings,
    targetId: String?,
    isRegularNote: Boolean,
    initialTitle: String,
    initialContent: String,
    initialPinned: Boolean,
    initialColor: Long,
    saveIndicator: String,
    onTitleChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onTogglePin: () -> Unit,
    onColorChange: (Long) -> Unit,
    onCopyAll: () -> Unit,
    onSaveNow: () -> Unit,
    onOpenAllNotes: () -> Unit,
    onMinimize: () -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    val configuration = LocalConfiguration.current
    val panelHeightDp = (configuration.screenHeightDp * (settings.panelHeightPercent / 100f)).dp
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    val undoStack = remember { mutableStateListOf<String>() }
    val redoStack = remember { mutableStateListOf<String>() }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showColorRow by remember { mutableStateOf(false) }
    var dragDownOffset by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(settings.autoFocus, settings.autoKeyboard) {
        if (settings.autoFocus) {
            focusRequester.requestFocus()
        }
        if (settings.autoKeyboard) {
            keyboardController?.show()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { if (settings.outsideTapMinimize) onMinimize() }
            )
    ) {
        val panelBg = if (initialColor != 0L && colors.isDark) Color(initialColor) else colors.primarySurface

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(panelHeightDp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 10.dp, vertical = 10.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(20.dp),
            color = panelBg,
            border = BorderStroke(1.dp, colors.divider),
            shadowElevation = 10.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header (supports swipe down to minimize)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(settings.swipeDownMinimize) {
                            if (!settings.swipeDownMinimize) return@pointerInput
                            detectVerticalDragGestures(
                                onDragStart = { dragDownOffset = 0f },
                                onVerticalDrag = { _, dragAmount ->
                                    dragDownOffset += dragAmount
                                    if (dragDownOffset > 64f) {
                                        onMinimize()
                                    }
                                }
                            )
                        }
                        .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditNote,
                        contentDescription = null,
                        tint = colors.primaryAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isRegularNote) "Edit Note" else "Quick Note",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryText
                        )
                        Text(
                            text = if (saveIndicator.isNotBlank()) saveIndicator else if (isRegularNote) "Regular Note" else "Daily Quick Note · Today",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (saveIndicator == "Saved") colors.success else colors.secondaryText
                        )
                    }

                    IconButton(onClick = onOpenAllNotes, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.MenuBook, contentDescription = "All Notes", tint = colors.primaryText)
                    }
                    IconButton(onClick = onMinimize, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Minimize", tint = colors.primaryText)
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.primaryText)
                    }
                }

                HorizontalDivider(color = colors.divider)

                // Title Input
                BasicTextField(
                    value = initialTitle,
                    onValueChange = onTitleChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(
                        color = colors.primaryText,
                        fontWeight = FontWeight.SemiBold
                    ),
                    cursorBrush = SolidColor(colors.primaryAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    decorationBox = { inner ->
                        if (initialTitle.isEmpty()) {
                            Text("Untitled Note", style = MaterialTheme.typography.titleMedium, color = colors.secondaryText)
                        }
                        inner()
                    }
                )

                HorizontalDivider(color = colors.divider.copy(alpha = 0.5f))

                // Main Multiline Text Editor
                val panelScrollState = rememberScrollState()
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(panelScrollState)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    BasicTextField(
                        value = initialContent,
                        onValueChange = { updated ->
                            if (updated != initialContent) {
                                undoStack.add(initialContent)
                                if (undoStack.size > 40) undoStack.removeAt(0)
                                redoStack.clear()
                            }
                            onContentChange(updated)
                        },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.primaryText),
                        cursorBrush = SolidColor(colors.primaryAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 140.dp)
                            .focusRequester(focusRequester),
                        decorationBox = { inner ->
                            if (initialContent.isEmpty()) {
                                Text(
                                    "Write quick note (Bangla / English)...",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.secondaryText
                                )
                            }
                            inner()
                        }
                    )
                }

                if (showColorRow) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.secondarySurface)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NOTE_COLOR_OPTIONS.forEach { (_, hex) ->
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(if (hex == 0L) colors.primarySurface else Color(hex))
                                    .border(
                                        width = if (initialColor == hex) 2.dp else 1.dp,
                                        color = if (initialColor == hex) colors.primaryAccent else colors.divider,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        onColorChange(hex)
                                        showColorRow = false
                                    }
                            )
                        }
                    }
                }

                HorizontalDivider(color = colors.divider)

                // Character count + 7 Editor Actions (Undo, Redo, Clear, Copy, Pin, Color, Save)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = {
                            if (undoStack.isNotEmpty()) {
                                redoStack.add(initialContent)
                                onContentChange(undoStack.removeAt(undoStack.lastIndex))
                            }
                        },
                        enabled = undoStack.isNotEmpty(),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Undo,
                            contentDescription = "Undo",
                            tint = if (undoStack.isNotEmpty()) colors.primaryText else colors.secondaryText.copy(alpha = 0.4f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            if (redoStack.isNotEmpty()) {
                                undoStack.add(initialContent)
                                onContentChange(redoStack.removeAt(redoStack.lastIndex))
                            }
                        },
                        enabled = redoStack.isNotEmpty(),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Redo,
                            contentDescription = "Redo",
                            tint = if (redoStack.isNotEmpty()) colors.primaryText else colors.secondaryText.copy(alpha = 0.4f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear", tint = colors.secondaryText, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = onCopyAll,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = colors.primaryText, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = onTogglePin,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = "Pin",
                            tint = if (initialPinned) colors.primaryAccent else colors.secondaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { showColorRow = !showColorRow },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(Icons.Rounded.Palette, contentDescription = "Color", tint = colors.primaryText, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = onSaveNow,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = "Save", tint = colors.success, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        if (showClearConfirm) {
            AlertDialog(
                onDismissRequest = { showClearConfirm = false },
                containerColor = colors.secondarySurface,
                title = { Text("Clear current text?", color = colors.primaryText) },
                text = { Text("This only clears the active editor box.", color = colors.secondaryText) },
                confirmButton = {
                    Button(
                        onClick = {
                            undoStack.add(initialContent)
                            onContentChange("")
                            showClearConfirm = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.error)
                    ) { Text("Clear") }
                },
                dismissButton = {
                    TextButton(onClick = { showClearConfirm = false }) {
                        Text("Cancel", color = colors.secondaryText)
                    }
                }
            )
        }
    }
}

@Composable
fun QuickNotesListContent(
    quickEntries: List<QuickNoteEntryEntity>,
    regularNotes: List<RegularNoteEntity>,
    onNewQuickNote: () -> Unit,
    onSelectQuickEntry: (QuickNoteEntryEntity) -> Unit,
    onSelectRegularNote: (RegularNoteEntity) -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    val configuration = LocalConfiguration.current
    val panelHeightDp = (configuration.screenHeightDp * 0.62f).dp
    var query by remember { mutableStateOf("") }

    val q = query.trim().lowercase()
    val filteredEntries = remember(quickEntries, q) {
        quickEntries.filter { q.isEmpty() || it.title.lowercase().contains(q) || it.content.lowercase().contains(q) }
    }
    val filteredRegular = remember(regularNotes, q) {
        regularNotes.filter { q.isEmpty() || it.title.lowercase().contains(q) || it.content.lowercase().contains(q) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose
            )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(panelHeightDp)
                .align(Alignment.TopCenter)
                .padding(10.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(20.dp),
            color = colors.primarySurface,
            border = BorderStroke(1.dp, colors.divider),
            shadowElevation = 10.dp
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = colors.primaryAccent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Quick Notes List", style = MaterialTheme.typography.titleMedium, color = colors.primaryText, modifier = Modifier.weight(1f))
                    TextButton(onClick = onNewQuickNote) {
                        Icon(Icons.Rounded.Add, null, tint = colors.primaryAccent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New", color = colors.primaryAccent)
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.primaryText)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, colors.divider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Search, null, tint = colors.secondaryText, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText),
                            cursorBrush = SolidColor(colors.primaryAccent),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                if (query.isEmpty()) Text("Search notes...", color = colors.secondaryText, style = MaterialTheme.typography.bodyMedium)
                                inner()
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (filteredEntries.isNotEmpty()) {
                        item {
                            Text("Daily Quick Entries", style = MaterialTheme.typography.labelMedium, color = colors.primaryAccent)
                        }
                        items(filteredEntries, key = { "q_${it.id}" }) { entry ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.secondarySurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectQuickEntry(entry) }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = entry.title.ifBlank { "Quick Entry" },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (entry.content.isNotBlank()) {
                                        Text(
                                            text = entry.content,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.secondaryText,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = DateFormatUtils.formatShortDateTime(entry.updatedAt),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.secondaryText
                                    )
                                }
                            }
                        }
                    }

                    if (filteredRegular.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("My Notes", style = MaterialTheme.typography.labelMedium, color = colors.primaryAccent)
                        }
                        items(filteredRegular, key = { "r_${it.id}" }) { note ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.secondarySurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectRegularNote(note) }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = note.title.ifBlank { "Untitled Note" },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = colors.primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (note.isPinned) {
                                            Icon(Icons.Rounded.PushPin, null, tint = colors.primaryAccent, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                    if (note.content.isNotBlank()) {
                                        Text(
                                            text = note.content,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.secondaryText,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = DateFormatUtils.formatShortDateTime(note.updatedAt),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.secondaryText
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
