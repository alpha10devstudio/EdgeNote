@file:OptIn(ExperimentalMaterial3Api::class)

package com.edgenote.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.text.Layout
import android.util.TypedValue
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.automirrored.rounded.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.rounded.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.edgenote.app.data.preferences.EdgeNoteSettings
import com.edgenote.app.ui.components.ConfirmDialog
import com.edgenote.app.ui.components.DateFormatUtils
import com.edgenote.app.ui.components.NoteColorPickerDialog
import com.edgenote.app.ui.components.OpenTrashBinIcon
import com.edgenote.app.ui.editor.BlockHeading
import com.edgenote.app.ui.editor.InlineFormat
import com.edgenote.app.ui.editor.NoteExporter
import com.edgenote.app.ui.editor.RichEditController
import com.edgenote.app.ui.editor.RichEditText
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
    if (isQuickEntry) {
        QuickEntryEditorView(
            viewModel = viewModel,
            settings = settings,
            initialId = initialId,
            onBack = onBack
        )
    } else {
        NormalRichNoteEditorView(
            viewModel = viewModel,
            settings = settings,
            initialId = initialId,
            onBack = onBack
        )
    }
}

@Composable
private fun QuickEntryEditorView(
    viewModel: MainViewModel,
    settings: EdgeNoteSettings,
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
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(initialId) {
        if (!initialId.isNullOrBlank()) {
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
            title = "Untitled Note"
        }
        isLoaded = true
    }

    suspend fun persistNow() {
        if (!isLoaded) return
        if (activeId == null && content.isBlank() && (title.isBlank() || title == "Untitled Note")) return
        saveStatus = "Saving..."
        runCatching {
            val saved = viewModel.saveQuickEntry(activeId, title, content, isPinned, noteColor)
            activeId = saved.id
            createdAt = saved.createdAt
            updatedAt = saved.updatedAt
            saveStatus = "Saved"
        }.onFailure {
            saveStatus = "Save failed"
        }
    }

    LaunchedEffect(title, content, isPinned, noteColor, isLoaded, settings.autoSave) {
        if (!isLoaded || !settings.autoSave) return@LaunchedEffect
        if (activeId == null && content.isBlank() && (title.isBlank() || title == "Untitled Note")) return@LaunchedEffect
        saveStatus = "Editing..."
        delay(settings.autoSaveIntervalMs)
        persistNow()
    }

    Scaffold(
        containerColor = colors.mainBackground,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.primarySurface)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { scope.launch { persistNow(); onBack() } },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.primaryText)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Daily Quick Entry", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
                    Text(
                        saveStatus,
                        style = MaterialTheme.typography.labelMedium,
                        color = when (saveStatus) {
                            "Saved" -> colors.success
                            "Save failed" -> colors.error
                            else -> colors.secondaryText
                        }
                    )
                }
                IconButton(onClick = { isPinned = !isPinned }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Rounded.PushPin,
                        contentDescription = if (isPinned) "Unpin" else "Pin",
                        tint = if (isPinned) colors.primaryAccent else colors.secondaryText
                    )
                }
                if (activeId != null) {
                    IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = "Delete entry", tint = colors.error)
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
                textStyle = MaterialTheme.typography.headlineMedium.copy(color = colors.primaryText),
                cursorBrush = SolidColor(colors.primaryAccent),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    if (title.isEmpty()) Text("Untitled Note", style = MaterialTheme.typography.headlineMedium, color = colors.secondaryText)
                    inner()
                }
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "Created ${DateFormatUtils.formatFullDateTime(createdAt)} · Edited ${DateFormatUtils.formatFullDateTime(updatedAt)}",
                style = MaterialTheme.typography.labelMedium,
                color = colors.secondaryText
            )
            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = colors.divider)
            Spacer(modifier = Modifier.height(14.dp))
            BasicTextField(
                value = content,
                onValueChange = { content = it },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.primaryText),
                cursorBrush = SolidColor(colors.primaryAccent),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 320.dp),
                decorationBox = { inner ->
                    if (content.isEmpty()) Text("Write quick note...", style = MaterialTheme.typography.bodyLarge, color = colors.secondaryText)
                    inner()
                }
            )
        }
    }

    if (showDeleteConfirm && activeId != null) {
        ConfirmDialog(
            title = "Permanently Delete Entry?",
            message = "Are you sure you want to permanently delete this quick entry? This action cannot be undone.",
            confirmLabel = "Delete Permanently",
            onConfirm = {
                viewModel.deleteQuickEntry(activeId!!)
                showDeleteConfirm = false
                onBack()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
private fun NormalRichNoteEditorView(
    viewModel: MainViewModel,
    settings: EdgeNoteSettings,
    initialId: String?,
    onBack: () -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val richController = remember { RichEditController() }

    var activeId by remember { mutableStateOf(initialId) }
    var title by remember { mutableStateOf("") }
    var isTitleCommitted by remember { mutableStateOf(!initialId.isNullOrBlank()) }
    var plainContent by remember { mutableStateOf("") }
    var htmlContent by remember { mutableStateOf("") }
    var isPinned by remember { mutableStateOf(false) }
    var isFavorite by remember { mutableStateOf(false) }
    var noteColor by remember { mutableStateOf(settings.defaultNoteColor) }
    var createdAt by remember { mutableStateOf(System.currentTimeMillis()) }
    var updatedAt by remember { mutableStateOf(System.currentTimeMillis()) }
    var isLoaded by remember { mutableStateOf(false) }
    var saveStatus by remember { mutableStateOf("Ready") }

    // Dynamic formatting & overlay states
    var activeStyles by remember { mutableStateOf<Set<InlineFormat>>(emptySet()) }
    var showFullToolbarSheet by remember { mutableStateOf(false) }
    var activeToolCategory by remember { mutableIntStateOf(0) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showColorDialog by remember { mutableStateOf(false) }
    var showTrashConfirm by remember { mutableStateOf(false) }
    var showFindReplace by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var showTableDialog by remember { mutableStateOf(false) }
    var showTextColorPicker by remember { mutableStateOf(false) }
    var showHighlightPicker by remember { mutableStateOf(false) }
    var showFontSizePicker by remember { mutableStateOf(false) }

    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var matchIndex by remember { mutableIntStateOf(0) }

    val matches = remember(findQuery, plainContent) {
        richController.findMatchIndices(findQuery)
    }

    val wordCount = remember(plainContent) {
        val trimmed = plainContent.trim()
        if (trimmed.isEmpty()) 0 else trimmed.split(Regex("\\s+")).size
    }
    val charCount = plainContent.length

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { richController.insertImageFromUri(context, it) }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { richController.insertTextAtCursor("\n[Attachment: ${it.lastPathSegment ?: "file"}]\n") }
    }
    val exportPdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        uri?.let {
            val res = NoteExporter.exportPdf(context, it, title, plainContent)
            saveStatus = if (res.isSuccess) "PDF exported" else "Export failed"
        }
    }
    val exportTxtLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        uri?.let {
            val res = NoteExporter.exportTxt(context, it, title, plainContent)
            saveStatus = if (res.isSuccess) "TXT exported" else "Export failed"
        }
    }

    LaunchedEffect(initialId) {
        if (!initialId.isNullOrBlank()) {
            viewModel.repository.getRegularNoteById(initialId)?.let { note ->
                activeId = note.id
                title = note.title
                isTitleCommitted = true
                plainContent = note.content
                htmlContent = note.contentHtml
                isPinned = note.isPinned
                isFavorite = note.isFavorite
                noteColor = note.color
                createdAt = note.createdAt
                updatedAt = note.updatedAt
            }
        }
        isLoaded = true
    }

    suspend fun persistNow() {
        if (!isLoaded) return
        val livePlain = richController.currentPlain().ifEmpty { plainContent }
        val liveHtml = richController.currentHtml().ifEmpty { htmlContent }
        if (activeId == null && livePlain.isBlank() && title.isBlank()) return
        saveStatus = "Saving..."
        runCatching {
            val saved = viewModel.saveRegularNote(
                id = activeId,
                title = title,
                content = livePlain,
                contentHtml = liveHtml,
                isPinned = isPinned,
                isFavorite = isFavorite,
                color = noteColor
            )
            activeId = saved.id
            createdAt = saved.createdAt
            updatedAt = saved.updatedAt
            saveStatus = "Saved"
        }.onFailure {
            saveStatus = "Save failed"
        }
    }

    LaunchedEffect(title, plainContent, htmlContent, isPinned, isFavorite, noteColor, isLoaded, settings.autoSave) {
        if (!isLoaded || !settings.autoSave) return@LaunchedEffect
        if (activeId == null && plainContent.isBlank() && title.isBlank()) return@LaunchedEffect
        saveStatus = "Editing..."
        delay(settings.autoSaveIntervalMs)
        persistNow()
    }

    val bgColor = if (noteColor != 0L && colors.isDark) Color(noteColor).copy(alpha = 0.25f) else colors.mainBackground

    Scaffold(
        containerColor = bgColor,
        topBar = {
            Column(modifier = Modifier.background(colors.primarySurface)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { scope.launch { persistNow(); onBack() } },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.primaryText)
                    }

                    // Dynamic App Bar Title (tappable to rename once committed)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = isTitleCommitted || title.isNotBlank()) {
                                showRenameDialog = true
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (isTitleCommitted) title.ifBlank { "Untitled Note" } else "New Note",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isTitleCommitted) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Rename note", tint = colors.secondaryText, modifier = Modifier.size(14.dp))
                            }
                        }
                        Text(
                            text = "$wordCount words · $charCount chars · $saveStatus",
                            style = MaterialTheme.typography.labelMedium,
                            color = when (saveStatus) {
                                "Saved" -> colors.success
                                "Save failed" -> colors.error
                                else -> colors.secondaryText
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(onClick = { isFavorite = !isFavorite }, modifier = Modifier.size(44.dp)) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = if (isFavorite) "Remove favorite" else "Favorite",
                            tint = if (isFavorite) Color(0xFFFCD34D) else colors.secondaryText
                        )
                    }
                    IconButton(onClick = { isPinned = !isPinned }, modifier = Modifier.size(44.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = if (isPinned) "Unpin" else "Pin",
                            tint = if (isPinned) colors.primaryAccent else colors.secondaryText
                        )
                    }
                    IconButton(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, title.ifBlank { "Untitled Note" })
                                putExtra(Intent.EXTRA_TEXT, "${title.ifBlank { "Untitled Note" }}\n\n$plainContent")
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share note"))
                        },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share note", tint = colors.primaryText)
                    }

                    Box {
                        IconButton(onClick = { showMoreMenu = true }, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More options", tint = colors.primaryText)
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                            containerColor = colors.secondarySurface
                        ) {
                            DropdownMenuItem(
                                text = { Text("Rename Title", color = colors.primaryText) },
                                leadingIcon = { Icon(Icons.Rounded.Edit, null, tint = colors.primaryText) },
                                onClick = { showMoreMenu = false; showRenameDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Find & Replace", color = colors.primaryText) },
                                leadingIcon = { Icon(Icons.Rounded.FindReplace, null, tint = colors.primaryText) },
                                onClick = { showMoreMenu = false; showFindReplace = !showFindReplace }
                            )
                            DropdownMenuItem(
                                text = { Text("Change Color", color = colors.primaryText) },
                                leadingIcon = { Icon(Icons.Rounded.Palette, null, tint = colors.primaryAccent) },
                                onClick = { showMoreMenu = false; showColorDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Export as PDF", color = colors.primaryText) },
                                leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, null, tint = colors.primaryText) },
                                onClick = {
                                    showMoreMenu = false
                                    exportPdfLauncher.launch("${title.ifBlank { "EdgeNote" }}.pdf")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Export as TXT", color = colors.primaryText) },
                                leadingIcon = { Icon(Icons.Rounded.Description, null, tint = colors.primaryText) },
                                onClick = {
                                    showMoreMenu = false
                                    exportTxtLauncher.launch("${title.ifBlank { "EdgeNote" }}.txt")
                                }
                            )
                            if (activeId != null) {
                                DropdownMenuItem(
                                    text = { Text("Duplicate", color = colors.primaryText) },
                                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, tint = colors.primaryText) },
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.duplicateRegularNote(activeId!!)
                                        saveStatus = "Duplicated"
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Move to Trash", color = colors.error) },
                                    leadingIcon = { OpenTrashBinIcon(tint = colors.error, modifier = Modifier.size(20.dp)) },
                                    onClick = { showMoreMenu = false; showTrashConfirm = true }
                                )
                            }
                        }
                    }
                }

                // Internal Content Search + Find & Replace Bar
                AnimatedVisibility(visible = showFindReplace) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.secondarySurface)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = findQuery,
                                onValueChange = { findQuery = it; matchIndex = 0 },
                                placeholder = { Text("Find in note...") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (matches.isEmpty()) "0" else "${matchIndex + 1}/${matches.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.secondaryText
                            )
                            IconButton(
                                onClick = {
                                    if (matches.isNotEmpty()) {
                                        matchIndex = (matchIndex + 1) % matches.size
                                        richController.focusMatch(matches[matchIndex])
                                    }
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Next match", tint = colors.primaryText)
                            }
                            IconButton(onClick = { showFindReplace = false }, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close find", tint = colors.secondaryText)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = replaceQuery,
                                onValueChange = { replaceQuery = it },
                                placeholder = { Text("Replace with...") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    matches.getOrNull(matchIndex)?.let {
                                        richController.replaceOne(findQuery, replaceQuery, it)
                                    }
                                }
                            ) { Text("Replace", color = colors.primaryAccent) }
                            TextButton(
                                onClick = { richController.replaceAll(findQuery, replaceQuery) }
                            ) { Text("All", color = colors.primaryAccent) }
                        }
                    }
                }
            }
        },
        bottomBar = {
            // Compact Single-Row Horizontal Formatting Ribbon (keeps Writing Area spacious & works with keyboard)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .background(colors.primarySurface)
            ) {
                HorizontalDivider(color = colors.divider)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    RibbonToolBtn(Icons.Rounded.Undo, "Undo", enabled = richController.canUndo()) { richController.undo() }
                    RibbonToolBtn(Icons.Rounded.Redo, "Redo", enabled = richController.canRedo()) { richController.redo() }
                    RibbonToolBtn(Icons.Rounded.FormatBold, "Bold", selected = activeStyles.contains(InlineFormat.BOLD)) {
                        richController.toggleInlineFormat(InlineFormat.BOLD)
                    }
                    RibbonToolBtn(Icons.Rounded.FormatItalic, "Italic", selected = activeStyles.contains(InlineFormat.ITALIC)) {
                        richController.toggleInlineFormat(InlineFormat.ITALIC)
                    }
                    RibbonToolBtn(Icons.Rounded.FormatUnderlined, "Underline", selected = activeStyles.contains(InlineFormat.UNDERLINE)) {
                        richController.toggleInlineFormat(InlineFormat.UNDERLINE)
                    }
                    RibbonToolBtn(Icons.Rounded.FormatStrikethrough, "Strikethrough", selected = activeStyles.contains(InlineFormat.STRIKETHROUGH)) {
                        richController.toggleInlineFormat(InlineFormat.STRIKETHROUGH)
                    }
                    RibbonToolBtn(Icons.Rounded.Title, "Heading 1") { richController.applyHeading(BlockHeading.H1) }
                    RibbonToolBtn(Icons.AutoMirrored.Rounded.FormatListBulleted, "Bullet List") { richController.toggleBulletList() }
                    RibbonToolBtn(Icons.Rounded.CheckBox, "Checklist") { richController.insertOrToggleChecklist() }
                    RibbonToolBtn(Icons.Rounded.FormatColorText, "Text Color") { showTextColorPicker = true }
                    RibbonToolBtn(Icons.Rounded.Highlight, "Highlight") { showHighlightPicker = true }
                    RibbonToolBtn(Icons.Rounded.MoreHoriz, "All Formatting Tools", selected = showFullToolbarSheet) {
                        showFullToolbarSheet = !showFullToolbarSheet
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Dynamic Title System: Shows only for new note until Title is committed, then moves to App Bar!
            AnimatedVisibility(visible = !isTitleCommitted) {
                Column(modifier = Modifier.padding(bottom = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BasicTextField(
                            value = title,
                            onValueChange = { title = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.headlineMedium.copy(
                                color = colors.primaryText,
                                fontWeight = FontWeight.SemiBold
                            ),
                            cursorBrush = SolidColor(colors.primaryAccent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (title.isNotBlank()) {
                                        isTitleCommitted = true
                                    }
                                }
                            ),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                if (title.isEmpty()) {
                                    Text("Note title...", style = MaterialTheme.typography.headlineMedium, color = colors.secondaryText)
                                }
                                inner()
                            }
                        )
                        if (title.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    isTitleCommitted = true
                                    scope.launch { persistNow() }
                                },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = "Save title", tint = colors.success)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = colors.divider)
                }
            }

            if (isLoaded) {
                val textColorInt = colors.primaryText.toArgb()
                val hintColorInt = colors.secondaryText.toArgb()
                val fontSizeSp = 15f * settings.fontSizeScale

                AndroidView(
                    factory = { ctx ->
                        RichEditText(ctx).apply {
                            background = null
                            gravity = Gravity.TOP or Gravity.START
                            setTextColor(textColorInt)
                            setHintTextColor(hintColorInt)
                            hint = "Write your rich note in Bangla or English..."
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSizeSp)
                            inputType = EditorInfo.TYPE_CLASS_TEXT or
                                EditorInfo.TYPE_TEXT_FLAG_MULTI_LINE or
                                EditorInfo.TYPE_TEXT_FLAG_CAP_SENTENCES
                            setOnClickListener {
                                // Allow tapping a checklist line to toggle cleanly
                                richController.toggleChecklistOnCurrentLine()
                            }
                            onSelectionChangedListener = { selStart, selEnd ->
                                if (selStart != selEnd) {
                                    val editable = text
                                    val detected = mutableSetOf<InlineFormat>()
                                    if (editable != null) {
                                        val s = minOf(selStart, selEnd).coerceAtLeast(0)
                                        val e = maxOf(selStart, selEnd).coerceAtMost(editable.length)
                                        if (editable.getSpans(s, e, android.text.style.StyleSpan::class.java).any { it.style == android.graphics.Typeface.BOLD }) {
                                            detected += InlineFormat.BOLD
                                        }
                                        if (editable.getSpans(s, e, android.text.style.StyleSpan::class.java).any { it.style == android.graphics.Typeface.ITALIC }) {
                                            detected += InlineFormat.ITALIC
                                        }
                                        if (editable.getSpans(s, e, android.text.style.UnderlineSpan::class.java).isNotEmpty()) {
                                            detected += InlineFormat.UNDERLINE
                                        }
                                        if (editable.getSpans(s, e, android.text.style.StrikethroughSpan::class.java).isNotEmpty()) {
                                            detected += InlineFormat.STRIKETHROUGH
                                        }
                                    }
                                    activeStyles = detected
                                } else {
                                    activeStyles = richController.activeInlineStyles
                                }
                            }
                            richController.onContentChanged = { plain, html ->
                                plainContent = plain
                                htmlContent = html
                            }
                            richController.onSelectionChangedCallback = { activeStyles = it }
                            richController.attach(this, htmlContent, plainContent)
                        }
                    },
                    update = { edit ->
                        edit.setTextColor(textColorInt)
                        edit.setHintTextColor(hintColorInt)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
    }

    // Expandable 7-Category Formatting Sheet
    if (showFullToolbarSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFullToolbarSheet = false },
            containerColor = colors.primarySurface
        ) {
            val categories = listOf(
                "Text Style",
                "Headings",
                "Appearance",
                "Lists",
                "Alignment",
                "Insert",
                "Editing"
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEachIndexed { idx, label ->
                        FilterChip(
                            selected = activeToolCategory == idx,
                            onClick = { activeToolCategory = idx },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.floatingActionBar,
                                selectedLabelColor = colors.icon
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = colors.divider)
                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (activeToolCategory) {
                        0 -> { // Group 01: Text Style
                            ToolRowGrid(
                                items = listOf(
                                    Triple("Bold", Icons.Rounded.FormatBold) { richController.toggleInlineFormat(InlineFormat.BOLD) },
                                    Triple("Italic", Icons.Rounded.FormatItalic) { richController.toggleInlineFormat(InlineFormat.ITALIC) },
                                    Triple("Underline", Icons.Rounded.FormatUnderlined) { richController.toggleInlineFormat(InlineFormat.UNDERLINE) },
                                    Triple("Strike", Icons.Rounded.FormatStrikethrough) { richController.toggleInlineFormat(InlineFormat.STRIKETHROUGH) },
                                    Triple("Superscript", Icons.Rounded.Superscript) { richController.toggleInlineFormat(InlineFormat.SUPERSCRIPT) },
                                    Triple("Subscript", Icons.Rounded.Subscript) { richController.toggleInlineFormat(InlineFormat.SUBSCRIPT) }
                                )
                            )
                        }
                        1 -> { // Group 02: Headings & Paragraph
                            ToolRowGrid(
                                items = listOf(
                                    Triple("Title", Icons.Rounded.Title) { richController.applyHeading(BlockHeading.TITLE) },
                                    Triple("Heading 1", Icons.Rounded.FormatSize) { richController.applyHeading(BlockHeading.H1) },
                                    Triple("Heading 2", Icons.Rounded.FormatSize) { richController.applyHeading(BlockHeading.H2) },
                                    Triple("Heading 3", Icons.Rounded.FormatSize) { richController.applyHeading(BlockHeading.H3) },
                                    Triple("Heading 4", Icons.Rounded.FormatSize) { richController.applyHeading(BlockHeading.H4) },
                                    Triple("Normal", Icons.Rounded.Notes) { richController.applyHeading(BlockHeading.NORMAL) },
                                    Triple("Quote", Icons.Rounded.FormatQuote) { richController.applyHeading(BlockHeading.QUOTE) }
                                )
                            )
                        }
                        2 -> { // Group 03: Text Appearance
                            ToolRowGrid(
                                items = listOf(
                                    Triple("Text Color", Icons.Rounded.FormatColorText) { showFullToolbarSheet = false; showTextColorPicker = true },
                                    Triple("Highlight", Icons.Rounded.Highlight) { showFullToolbarSheet = false; showHighlightPicker = true },
                                    Triple("Font Size", Icons.Rounded.FormatSize) { showFullToolbarSheet = false; showFontSizePicker = true },
                                    Triple("Sans Font", Icons.Rounded.FontDownload) { richController.applyFontFamily("sans-serif") },
                                    Triple("Serif Font", Icons.Rounded.FontDownload) { richController.applyFontFamily("serif") },
                                    Triple("Mono Font", Icons.Rounded.Code) { richController.applyFontFamily("monospace") },
                                    Triple("Clear Format", Icons.Rounded.FormatClear) { richController.clearFormatting() }
                                )
                            )
                        }
                        3 -> { // Group 04: Lists
                            ToolRowGrid(
                                items = listOf(
                                    Triple("Bullet List", Icons.AutoMirrored.Rounded.FormatListBulleted) { richController.toggleBulletList() },
                                    Triple("Numbered", Icons.Rounded.FormatListNumbered) { richController.insertNumberedList() },
                                    Triple("Checklist", Icons.Rounded.CheckBox) { richController.insertOrToggleChecklist() },
                                    Triple("Nested List", Icons.Rounded.SubdirectoryArrowRight) { richController.insertNestedListItem() }
                                )
                            )
                        }
                        4 -> { // Group 05: Alignment & Spacing
                            ToolRowGrid(
                                items = listOf(
                                    Triple("Align Left", Icons.AutoMirrored.Rounded.FormatAlignLeft) { richController.applyAlignment(Layout.Alignment.ALIGN_NORMAL) },
                                    Triple("Center", Icons.Rounded.FormatAlignCenter) { richController.applyAlignment(Layout.Alignment.ALIGN_CENTER) },
                                    Triple("Align Right", Icons.AutoMirrored.Rounded.FormatAlignRight) { richController.applyAlignment(Layout.Alignment.ALIGN_OPPOSITE) },
                                    Triple("Justify", Icons.Rounded.FormatAlignJustify) { richController.applyAlignment(Layout.Alignment.ALIGN_NORMAL) },
                                    Triple("Indent +", Icons.AutoMirrored.Rounded.FormatIndentIncrease) { richController.changeIndent(true) },
                                    Triple("Indent -", Icons.AutoMirrored.Rounded.FormatIndentDecrease) { richController.changeIndent(false) },
                                    Triple("Line Space", Icons.Rounded.FormatLineSpacing) { richController.cycleLineSpacing() },
                                    Triple("Para Space", Icons.Rounded.VerticalAlignCenter) { richController.cycleParagraphSpacing() }
                                )
                            )
                        }
                        5 -> { // Group 06: Insert
                            ToolRowGrid(
                                items = listOf(
                                    Triple("Image", Icons.Rounded.Image) { showFullToolbarSheet = false; imagePicker.launch("image/*") },
                                    Triple("Hyperlink", Icons.Rounded.Link) { showFullToolbarSheet = false; showLinkDialog = true },
                                    Triple("Table", Icons.Rounded.TableChart) { showFullToolbarSheet = false; showTableDialog = true },
                                    Triple("Divider", Icons.Rounded.HorizontalRule) { richController.insertTextAtCursor("\n────────────\n") },
                                    Triple("Quote Block", Icons.Rounded.FormatQuote) { richController.applyHeading(BlockHeading.QUOTE) },
                                    Triple("Code Block", Icons.Rounded.Code) { richController.insertCodeBlock() },
                                    Triple("Attachment", Icons.Rounded.AttachFile) { showFullToolbarSheet = false; filePicker.launch(arrayOf("*/*")) },
                                    Triple("Date & Time", Icons.Rounded.Event) { richController.insertDateTime() }
                                )
                            )
                        }
                        else -> { // Group 07: Editing
                            ToolRowGrid(
                                items = listOf(
                                    Triple("Undo", Icons.Rounded.Undo) { richController.undo() },
                                    Triple("Redo", Icons.Rounded.Redo) { richController.redo() },
                                    Triple("Find/Replace", Icons.Rounded.FindReplace) { showFullToolbarSheet = false; showFindReplace = true },
                                    Triple("Select All", Icons.Rounded.SelectAll) { richController.selectAll() },
                                    Triple("Copy", Icons.Rounded.ContentCopy) { richController.copySelection(context) },
                                    Triple("Paste", Icons.Rounded.ContentPaste) { richController.pasteFromClipboard(context) }
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    // Rename Note Dialog (Dynamic Title System)
    if (showRenameDialog) {
        var draftTitle by remember(title) { mutableStateOf(title) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = colors.primarySurface,
            title = { Text("Rename Note", color = colors.primaryText) },
            text = {
                OutlinedTextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it },
                    singleLine = true,
                    label = { Text("Note Title") }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        title = draftTitle.trim().ifBlank { "Untitled Note" }
                        isTitleCommitted = true
                        activeId?.let { viewModel.renameRegularNote(it, title) }
                        showRenameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent, contentColor = colors.mainBackground)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel", color = colors.secondaryText) }
            }
        )
    }

    if (showTextColorPicker) {
        val colorPalette = listOf(
            "Default" to colors.primaryText.toArgb(),
            "Lavender" to 0xFFA5B4FC.toInt(),
            "Sky" to 0xFF7DD3FC.toInt(),
            "Mint" to 0xFF6EE7B7.toInt(),
            "Amber" to 0xFFFCD34D.toInt(),
            "Coral" to 0xFFEF5350.toInt()
        )
        AlertDialog(
            onDismissRequest = { showTextColorPicker = false },
            containerColor = colors.primarySurface,
            title = { Text("Text Color", color = colors.primaryText) },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    colorPalette.forEach { (label, cInt) ->
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(cInt))
                                .border(1.dp, colors.divider, CircleShape)
                                .clickable {
                                    richController.applyTextColor(cInt)
                                    showTextColorPicker = false
                                }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTextColorPicker = false }) { Text("Close") } }
        )
    }

    if (showHighlightPicker) {
        val hlPalette = listOf(
            "None" to null,
            "Indigo" to 0x554F46E5,
            "Amber" to 0x66F59E0B,
            "Mint" to 0x5510B981,
            "Rose" to 0x55EF4444
        )
        AlertDialog(
            onDismissRequest = { showHighlightPicker = false },
            containerColor = colors.primarySurface,
            title = { Text("Text Highlight", color = colors.primaryText) },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    hlPalette.forEach { (_, cInt) ->
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(cInt?.let { Color(it) } ?: colors.secondarySurface)
                                .border(1.dp, colors.divider, CircleShape)
                                .clickable {
                                    richController.applyHighlightColor(cInt)
                                    showHighlightPicker = false
                                }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showHighlightPicker = false }) { Text("Close") } }
        )
    }

    if (showFontSizePicker) {
        AlertDialog(
            onDismissRequest = { showFontSizePicker = false },
            containerColor = colors.primarySurface,
            title = { Text("Font Size", color = colors.primaryText) },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Small" to 0.85f, "Normal" to 1.0f, "Large" to 1.25f, "XL" to 1.5f).forEach { (lbl, scale) ->
                        OutlinedButton(onClick = { richController.applyFontSize(scale); showFontSizePicker = false }) {
                            Text(lbl, color = colors.primaryText)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFontSizePicker = false }) { Text("Close") } }
        )
    }

    if (showLinkDialog) {
        var linkText by remember { mutableStateOf("") }
        var linkUrl by remember { mutableStateOf("https://") }
        AlertDialog(
            onDismissRequest = { showLinkDialog = false },
            containerColor = colors.primarySurface,
            title = { Text("Insert Hyperlink", color = colors.primaryText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = linkText, onValueChange = { linkText = it }, label = { Text("Display text") }, singleLine = true)
                    OutlinedTextField(value = linkUrl, onValueChange = { linkUrl = it }, label = { Text("URL") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (linkUrl.isNotBlank()) richController.insertHyperlink(linkText, linkUrl)
                    showLinkDialog = false
                }) { Text("Insert") }
            },
            dismissButton = { TextButton(onClick = { showLinkDialog = false }) { Text("Cancel") } }
        )
    }

    if (showTableDialog) {
        var rows by remember { mutableIntStateOf(3) }
        var cols by remember { mutableIntStateOf(3) }
        AlertDialog(
            onDismissRequest = { showTableDialog = false },
            containerColor = colors.primarySurface,
            title = { Text("Insert Table", color = colors.primaryText) },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Rows: $rows", color = colors.primaryText)
                    TextButton(onClick = { rows = (rows % 6) + 2 }) { Text("Change") }
                    Text("Cols: $cols", color = colors.primaryText)
                    TextButton(onClick = { cols = (cols % 4) + 2 }) { Text("Change") }
                }
            },
            confirmButton = {
                Button(onClick = { richController.insertTable(rows, cols); showTableDialog = false }) { Text("Insert") }
            },
            dismissButton = { TextButton(onClick = { showTableDialog = false }) { Text("Cancel") } }
        )
    }

    if (showColorDialog) {
        NoteColorPickerDialog(
            selectedColor = noteColor,
            onColorSelected = { noteColor = it },
            onDismiss = { showColorDialog = false }
        )
    }

    if (showTrashConfirm && activeId != null) {
        ConfirmDialog(
            title = "Move Note to Trash?",
            message = "\"${title.ifBlank { "Untitled Note" }}\" will be moved to Trash. You can restore it later.",
            confirmLabel = "Move to Trash",
            onConfirm = {
                viewModel.moveRegularNoteToTrash(activeId!!)
                showTrashConfirm = false
                onBack()
            },
            onDismiss = { showTrashConfirm = false }
        )
    }
}

@Composable
private fun RibbonToolBtn(
    icon: ImageVector,
    label: String,
    selected: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) colors.floatingActionBar else Color.Transparent,
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = when {
                    !enabled -> colors.secondaryText.copy(alpha = 0.35f)
                    selected -> Color.White
                    else -> colors.primaryText
                },
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ToolRowGrid(
    items: List<Triple<String, ImageVector, () -> Unit>>
) {
    val colors = LocalEdgeNoteColors.current
    items.chunked(3).forEach { row ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            row.forEach { (label, icon, action) ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, colors.divider),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = action)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(icon, contentDescription = null, tint = colors.primaryAccent, modifier = Modifier.size(18.dp))
                        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            repeat(3 - row.size) {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}
