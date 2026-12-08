package com.edgenote.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.edgenote.app.data.preferences.EdgeNoteSettings
import com.edgenote.app.ui.components.ConfirmDialog
import com.edgenote.app.ui.components.DateFormatUtils
import com.edgenote.app.ui.components.NoteColorPickerDialog
import com.edgenote.app.ui.theme.LocalEdgeNoteColors
import com.edgenote.app.ui.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun NoteEditorScreen(
    viewModel: MainViewModel,
    settings: EdgeNoteSettings,
    isQuickEntry: Boolean,
    initialId: String?,
    onBack: () -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeId by remember { mutableStateOf(initialId) }
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var isPinned by remember { mutableStateOf(false) }
    var noteColor by remember { mutableStateOf(settings.defaultNoteColor) }
    var createdAt by remember { mutableStateOf(System.currentTimeMillis()) }
    var updatedAt by remember { mutableStateOf(System.currentTimeMillis()) }
    var isLoaded by remember { mutableStateOf(false) }
    var saveStatus by remember { mutableStateOf("Ready") }

    var moreMenuOpen by remember { mutableStateOf(false) }
    var showColorDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val undoStack = remember { mutableStateListOf<String>() }
    val redoStack = remember { mutableStateListOf<String>() }

    LaunchedEffect(initialId, isQuickEntry) {
        if (!initialId.isNullOrBlank()) {
            if (isQuickEntry) {
                viewModel.repository.getQuickEntryById(initialId)?.let { entry ->
                    activeId = entry.id
                    title = entry.title
                    content = entry.content
                    isPinned = entry.isPinned
                    noteColor = entry.color
                    createdAt = entry.createdAt
                    updatedAt = entry.updatedAt
                }
            } else {
                viewModel.repository.getRegularNoteById(initialId)?.let { note ->
                    activeId = note.id
                    title = note.title
                    content = note.content
                    isPinned = note.isPinned
                    noteColor = note.color
                    createdAt = note.createdAt
                    updatedAt = note.updatedAt
                }
            }
        } else {
            title = "Untitled Note"
        }
        isLoaded = true
    }

    suspend fun persistNow() {
        if (!isLoaded) return
        if (activeId == null && content.isBlank() && (title.isBlank() || title == "Untitled Note")) return
        saveStatus = "Saving..."
        if (isQuickEntry) {
            val saved = viewModel.saveQuickEntry(activeId, title, content, isPinned, noteColor)
            activeId = saved.id
            createdAt = saved.createdAt
            updatedAt = saved.updatedAt
        } else {
            val saved = viewModel.saveRegularNote(activeId, title, content, isPinned, noteColor)
            activeId = saved.id
            createdAt = saved.createdAt
            updatedAt = saved.updatedAt
        }
        saveStatus = "Saved"
    }

    LaunchedEffect(title, content, isPinned, noteColor, isLoaded, settings.autoSave) {
        if (!isLoaded || !settings.autoSave) return@LaunchedEffect
        if (activeId == null && content.isBlank() && (title.isBlank() || title == "Untitled Note")) return@LaunchedEffect
        saveStatus = "Editing..."
        delay(settings.autoSaveIntervalMs)
        persistNow()
    }

    val bgColor = if (noteColor != 0L && colors.isDark) Color(noteColor).copy(alpha = 0.28f) else colors.mainBackground

    Scaffold(
        containerColor = bgColor,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.primarySurface)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        scope.launch {
                            persistNow()
                            onBack()
                        }
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.primaryText)
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isQuickEntry) "Daily Quick Entry" else "Note Editor",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.primaryText
                    )
                    Text(
                        text = saveStatus,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (saveStatus == "Saved") colors.success else colors.secondaryText
                    )
                }

                IconButton(
                    onClick = {
                        if (undoStack.isNotEmpty()) {
                            redoStack.add(content)
                            content = undoStack.removeAt(undoStack.lastIndex)
                        }
                    },
                    enabled = undoStack.isNotEmpty(),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Rounded.Undo,
                        contentDescription = "Undo",
                        tint = if (undoStack.isNotEmpty()) colors.primaryText else colors.secondaryText.copy(alpha = 0.4f)
                    )
                }

                IconButton(
                    onClick = { isPinned = !isPinned },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Rounded.PushPin,
                        contentDescription = if (isPinned) "Unpin" else "Pin",
                        tint = if (isPinned) colors.primaryAccent else colors.secondaryText
                    )
                }

                IconButton(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, title)
                            putExtra(Intent.EXTRA_TEXT, "$title\n\n$content")
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share note"))
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share", tint = colors.primaryText)
                }

                Box {
                    IconButton(onClick = { moreMenuOpen = true }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "More options", tint = colors.primaryText)
                    }
                    DropdownMenu(
                        expanded = moreMenuOpen,
                        onDismissRequest = { moreMenuOpen = false },
                        containerColor = colors.secondarySurface
                    ) {
                        DropdownMenuItem(
                            text = { Text("Copy All", color = colors.primaryText) },
                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, tint = colors.primaryText) },
                            onClick = {
                                moreMenuOpen = false
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("EdgeNote", content))
                                saveStatus = "Copied"
                            }
                        )
                        if (!isQuickEntry && activeId != null) {
                            DropdownMenuItem(
                                text = { Text("Duplicate", color = colors.primaryText) },
                                leadingIcon = { Icon(Icons.Rounded.FileCopy, null, tint = colors.primaryText) },
                                onClick = {
                                    moreMenuOpen = false
                                    activeId?.let { viewModel.duplicateRegularNote(it) }
                                    saveStatus = "Duplicated"
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Change Color", color = colors.primaryText) },
                            leadingIcon = { Icon(Icons.Rounded.Palette, null, tint = colors.primaryAccent) },
                            onClick = {
                                moreMenuOpen = false
                                showColorDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Save Now", color = colors.primaryText) },
                            leadingIcon = { Icon(Icons.Rounded.Save, null, tint = colors.success) },
                            onClick = {
                                moreMenuOpen = false
                                scope.launch { persistNow() }
                            }
                        )
                        if (activeId != null) {
                            DropdownMenuItem(
                                text = { Text(if (isQuickEntry) "Delete Entry" else "Move to Trash", color = colors.error) },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = colors.error) },
                                onClick = {
                                    moreMenuOpen = false
                                    if (settings.confirmBeforeDelete) showDeleteConfirm = true
                                    else {
                                        if (isQuickEntry) viewModel.deleteQuickEntry(activeId!!)
                                        else viewModel.moveRegularNoteToTrash(activeId!!)
                                        onBack()
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            BasicTextField(
                value = title,
                onValueChange = { title = it },
                textStyle = MaterialTheme.typography.headlineMedium.copy(
                    color = colors.primaryText,
                    fontWeight = FontWeight.SemiBold
                ),
                cursorBrush = SolidColor(colors.primaryAccent),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    if (title.isEmpty()) {
                        Text(
                            text = "Untitled Note",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.secondaryText
                        )
                    }
                    inner()
                }
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Created ${DateFormatUtils.formatFullDateTime(createdAt)} · Edited ${DateFormatUtils.formatFullDateTime(updatedAt)}",
                style = MaterialTheme.typography.labelMedium,
                color = colors.secondaryText
            )

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = colors.divider)
            Spacer(modifier = Modifier.height(16.dp))

            BasicTextField(
                value = content,
                onValueChange = { newText ->
                    if (newText != content) {
                        undoStack.add(content)
                        if (undoStack.size > 40) undoStack.removeAt(0)
                        redoStack.clear()
                    }
                    content = newText
                },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.primaryText),
                cursorBrush = SolidColor(colors.primaryAccent),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 320.dp),
                decorationBox = { inner ->
                    if (content.isEmpty()) {
                        Text(
                            text = "Start writing in Bangla or English...",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.secondaryText
                        )
                    }
                    inner()
                }
            )
        }
    }

    if (showColorDialog) {
        NoteColorPickerDialog(
            selectedColor = noteColor,
            onColorSelected = { noteColor = it },
            onDismiss = { showColorDialog = false }
        )
    }

    if (showDeleteConfirm && activeId != null) {
        ConfirmDialog(
            title = if (isQuickEntry) "Delete quick entry?" else "Move note to Trash?",
            message = if (isQuickEntry) "This entry will be removed from its daily document." else "This note will be moved to Trash.",
            confirmLabel = if (isQuickEntry) "Delete" else "Move to Trash",
            onConfirm = {
                if (isQuickEntry) viewModel.deleteQuickEntry(activeId!!)
                else viewModel.moveRegularNoteToTrash(activeId!!)
                showDeleteConfirm = false
                onBack()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}
