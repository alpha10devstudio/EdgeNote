@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.edgenote.app.ui.screens

import android.content.Context
import android.content.Intent
import android.text.method.ArrowKeyMovementMethod
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.viewinterop.AndroidView
import com.edgenote.app.data.preferences.EdgeNoteSettings
import com.edgenote.app.data.preferences.RibbonPosition
import com.edgenote.app.ui.components.ActiveToolPopup
import com.edgenote.app.ui.components.AlignmentToolPopup
import com.edgenote.app.ui.components.ConfirmDialog
import com.edgenote.app.ui.components.DateFormatUtils
import com.edgenote.app.ui.components.HeadingToolPopup
import com.edgenote.app.ui.components.HighlightColorToolPopup
import com.edgenote.app.ui.components.LineSpacingToolPopup
import com.edgenote.app.ui.components.ListToolPopup
import com.edgenote.app.ui.components.NoteColorPickerDialog
import com.edgenote.app.ui.components.OpenTrashBinIcon
import com.edgenote.app.ui.components.TextColorToolPopup
import com.edgenote.app.ui.editor.BlockHeading
import com.edgenote.app.ui.editor.EditorFormatState
import com.edgenote.app.ui.editor.ImageAlign
import com.edgenote.app.ui.editor.InlineFormat
import com.edgenote.app.ui.editor.ListStyleType
import com.edgenote.app.ui.editor.NoteBlock
import com.edgenote.app.ui.editor.NoteExporter
import com.edgenote.app.ui.editor.RichBlockDocument
import com.edgenote.app.ui.editor.RichEditController
import com.edgenote.app.ui.editor.RichEditText
import com.edgenote.app.ui.editor.TextAlignOption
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
    val scope = rememberCoroutineScope()

    var activeId by remember { mutableStateOf(initialId) }
    var title by remember { mutableStateOf("") }
    var contentField by remember { mutableStateOf(TextFieldValue("")) }
    var isPinned by remember { mutableStateOf(false) }
    var noteColor by remember { mutableStateOf(settings.defaultNoteColor) }
    var createdAt by remember { mutableStateOf(System.currentTimeMillis()) }
    var updatedAt by remember { mutableStateOf(System.currentTimeMillis()) }
    var isLoaded by remember { mutableStateOf(false) }
    var saveStatus by remember { mutableStateOf("Ready") }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    LaunchedEffect(initialId) {
        if (!initialId.isNullOrBlank()) {
            viewModel.repository.getQuickEntryById(initialId)?.let { entry ->
                activeId = entry.id
                title = entry.title
                contentField = TextFieldValue(entry.content)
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

    // Automatically keep active typing cursor scrolled cleanly into view above IME
    LaunchedEffect(contentField.selection, textLayoutResult) {
        val layout = textLayoutResult ?: return@LaunchedEffect
        val offset = contentField.selection.end.coerceIn(0, layout.layoutInput.text.length)
        val cursorRect = runCatching { layout.getCursorRect(offset) }.getOrNull() ?: return@LaunchedEffect
        val paddedRect = Rect(
            left = cursorRect.left,
            top = (cursorRect.top - 24f).coerceAtLeast(0f),
            right = cursorRect.right + 8f,
            bottom = cursorRect.bottom + 84f
        )
        bringIntoViewRequester.bringIntoView(paddedRect)
    }

    suspend fun persistNow() {
        if (!isLoaded) return
        val content = contentField.text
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

    LaunchedEffect(title, contentField.text, isPinned, noteColor, isLoaded, settings.autoSave) {
        if (!isLoaded || !settings.autoSave) return@LaunchedEffect
        val content = contentField.text
        if (activeId == null && content.isBlank() && (title.isBlank() || title == "Untitled Note")) return@LaunchedEffect
        saveStatus = "Editing..."
        delay(settings.autoSaveIntervalMs)
        persistNow()
    }

    Scaffold(
        containerColor = colors.mainBackground,
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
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
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 14.dp)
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
                value = contentField,
                onValueChange = { contentField = it },
                onTextLayout = { textLayoutResult = it },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.primaryText),
                cursorBrush = SolidColor(colors.primaryAccent),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 360.dp)
                    .bringIntoViewRequester(bringIntoViewRequester),
                decorationBox = { inner ->
                    if (contentField.text.isEmpty()) Text("Write quick note...", style = MaterialTheme.typography.bodyLarge, color = colors.secondaryText)
                    inner()
                }
            )
            // Bottom clearance ensures the very last line scrolls comfortably above IME / bottom edge
            Spacer(modifier = Modifier.height(110.dp))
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

    var activeId by remember { mutableStateOf(initialId) }
    var title by remember { mutableStateOf("") }
    var isTitleCommitted by remember { mutableStateOf(!initialId.isNullOrBlank()) }
    var blocks by remember { mutableStateOf<List<NoteBlock>>(listOf(NoteBlock.TextBlock())) }
    var focusedTextBlockId by remember { mutableStateOf<String?>(null) }
    var selectedTableBlockId by remember { mutableStateOf<String?>(null) }
    var selectedImageBlockId by remember { mutableStateOf<String?>(null) }

    val controllers = remember { mutableMapOf<String, RichEditController>() }
    val activeController: RichEditController? = remember(focusedTextBlockId, blocks) {
        val targetId = focusedTextBlockId
            ?: blocks.filterIsInstance<NoteBlock.TextBlock>().firstOrNull()?.id
        targetId?.let { controllers[it] }
    }

    var formatState by remember { mutableStateOf(EditorFormatState()) }
    var isPinned by remember { mutableStateOf(false) }
    var isFavorite by remember { mutableStateOf(false) }
    var noteColor by remember { mutableStateOf(settings.defaultNoteColor) }
    var isLoaded by remember { mutableStateOf(false) }
    var saveStatus by remember { mutableStateOf("Ready") }

    // Smart anchor popups & dialogs
    var activePopup by remember { mutableStateOf<ActiveToolPopup?>(null) }
    var anchorBoundsMap by remember { mutableStateOf<Map<String, IntRect>>(emptyMap()) }
    var showFullToolbarSheet by remember { mutableStateOf(false) }
    var activeToolCategory by remember { mutableIntStateOf(0) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showColorDialog by remember { mutableStateOf(false) }
    var showTrashConfirm by remember { mutableStateOf(false) }
    var showFindReplace by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var showTableDialog by remember { mutableStateOf(false) }

    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var matchIndex by remember { mutableIntStateOf(0) }

    val mainScrollState = rememberScrollState()
    val plainContent = remember(blocks) { RichBlockDocument.serializePlain(blocks) }
    val htmlContent = remember(blocks) { RichBlockDocument.serializeHtml(blocks) }

    val matches = remember(findQuery, plainContent, focusedTextBlockId) {
        activeController?.findMatchIndices(findQuery) ?: emptyList()
    }

    val wordCount = remember(plainContent) {
        val trimmed = plainContent.trim()
        if (trimmed.isEmpty()) 0 else trimmed.split(Regex("\\s+")).size
    }
    val charCount = plainContent.length

    fun updateAnchor(key: String, bounds: IntRect) {
        anchorBoundsMap = anchorBoundsMap + (key to bounds)
    }

    fun ensureController(blockId: String): RichEditController {
        return controllers.getOrPut(blockId) { RichEditController() }
    }

    fun insertTableBlock(rows: Int, cols: Int) {
        val header = List(cols) { idx -> "Col ${idx + 1}" }
        val body = List((rows - 1).coerceAtLeast(1)) { List(cols) { "" } }
        val newTable = NoteBlock.TableBlock(rows = listOf(header) + body)
        val idx = blocks.indexOfFirst { it.id == focusedTextBlockId }.takeIf { it >= 0 } ?: (blocks.lastIndex)
        val next = blocks.toMutableList()
        next.add(idx + 1, newTable)
        if (next.getOrNull(idx + 2) !is NoteBlock.TextBlock) {
            next.add(idx + 2, NoteBlock.TextBlock())
        }
        blocks = next
        selectedTableBlockId = newTable.id
        selectedImageBlockId = null
    }

    fun insertImageBlock(uriStr: String, aspectRatio: Float) {
        val newImg = NoteBlock.ImageBlock(
            uri = uriStr,
            widthFraction = 0.85f,
            aspectRatio = aspectRatio,
            alignment = ImageAlign.CENTER
        )
        val idx = blocks.indexOfFirst { it.id == focusedTextBlockId }.takeIf { it >= 0 } ?: (blocks.lastIndex)
        val next = blocks.toMutableList()
        next.add(idx + 1, newImg)
        if (next.getOrNull(idx + 2) !is NoteBlock.TextBlock) {
            next.add(idx + 2, NoteBlock.TextBlock())
        }
        blocks = next
        selectedImageBlockId = newImg.id
        selectedTableBlockId = null
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            val copied = RichBlockDocument.copyImageToAppStorage(context, it)
            if (copied != null) {
                insertImageBlock(copied.first, copied.second)
            }
        }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { activeController?.insertTextAtCursor("\n[Attachment: ${it.lastPathSegment ?: "file"}]\n") }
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
                blocks = RichBlockDocument.parse(note.contentHtml, note.content)
                focusedTextBlockId = blocks.filterIsInstance<NoteBlock.TextBlock>().firstOrNull()?.id
                isPinned = note.isPinned
                isFavorite = note.isFavorite
                noteColor = note.color
            }
        } else {
            val initialBlock = NoteBlock.TextBlock()
            blocks = listOf(initialBlock)
            focusedTextBlockId = initialBlock.id
        }
        isLoaded = true
    }

    suspend fun persistNow() {
        if (!isLoaded) return
        val syncedBlocks = blocks.map { b ->
            if (b is NoteBlock.TextBlock) {
                val ctrl = controllers[b.id]
                if (ctrl != null && ctrl.editText != null) {
                    b.copy(html = ctrl.currentHtml(), plain = ctrl.currentPlain())
                } else b
            } else b
        }
        val livePlain = RichBlockDocument.serializePlain(syncedBlocks)
        val liveHtml = RichBlockDocument.serializeHtml(syncedBlocks)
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
            saveStatus = "Saved"
        }.onFailure {
            saveStatus = "Save failed"
        }
    }

    LaunchedEffect(title, htmlContent, isPinned, isFavorite, noteColor, isLoaded, settings.autoSave) {
        if (!isLoaded || !settings.autoSave) return@LaunchedEffect
        if (activeId == null && plainContent.isBlank() && title.isBlank()) return@LaunchedEffect
        saveStatus = "Editing..."
        delay(settings.autoSaveIntervalMs)
        persistNow()
    }

    val bgColor = if (noteColor != 0L && colors.isDark) Color(noteColor).copy(alpha = 0.25f) else colors.mainBackground

    @Composable
    fun FormattingRibbonBar() {
        var totalDragY by remember { mutableFloatStateOf(0f) }
        Surface(
            color = colors.primarySurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                if (settings.ribbonPosition == RibbonPosition.BOTTOM) {
                    HorizontalDivider(color = colors.divider)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Dedicated Drag Handle to move Ribbon smoothly between TOP and BOTTOM
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .width(34.dp)
                            .height(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .pointerInput(settings.ribbonPosition) {
                                detectVerticalDragGestures(
                                    onDragStart = { totalDragY = 0f },
                                    onVerticalDrag = { change, dragAmount ->
                                        change.consume()
                                        totalDragY += dragAmount
                                        if (settings.ribbonPosition == RibbonPosition.BOTTOM && totalDragY < -52f) {
                                            viewModel.setRibbonPosition(RibbonPosition.TOP)
                                            totalDragY = 0f
                                        } else if (settings.ribbonPosition == RibbonPosition.TOP && totalDragY > 52f) {
                                            viewModel.setRibbonPosition(RibbonPosition.BOTTOM)
                                            totalDragY = 0f
                                        }
                                    }
                                )
                            }
                            .clickable {
                                val next = if (settings.ribbonPosition == RibbonPosition.BOTTOM) RibbonPosition.TOP else RibbonPosition.BOTTOM
                                viewModel.setRibbonPosition(next)
                            }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DragIndicator,
                            contentDescription = "Drag formatting ribbon between Top and Bottom",
                            tint = colors.secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        RibbonToolBtn(Icons.Rounded.Undo, "Undo", enabled = activeController?.canUndo() == true) {
                            activeController?.undo()
                        }
                        RibbonToolBtn(Icons.Rounded.Redo, "Redo", enabled = activeController?.canRedo() == true) {
                            activeController?.redo()
                        }
                        RibbonToolBtn(
                            icon = Icons.Rounded.FormatBold,
                            label = "Bold",
                            selected = formatState.activeInline.contains(InlineFormat.BOLD),
                            mixed = formatState.mixedInline.contains(InlineFormat.BOLD)
                        ) { activeController?.toggleInlineFormat(InlineFormat.BOLD) }

                        RibbonToolBtn(
                            icon = Icons.Rounded.FormatItalic,
                            label = "Italic",
                            selected = formatState.activeInline.contains(InlineFormat.ITALIC),
                            mixed = formatState.mixedInline.contains(InlineFormat.ITALIC)
                        ) { activeController?.toggleInlineFormat(InlineFormat.ITALIC) }

                        RibbonToolBtn(
                            icon = Icons.Rounded.FormatUnderlined,
                            label = "Underline",
                            selected = formatState.activeInline.contains(InlineFormat.UNDERLINE),
                            mixed = formatState.mixedInline.contains(InlineFormat.UNDERLINE)
                        ) { activeController?.toggleInlineFormat(InlineFormat.UNDERLINE) }

                        RibbonToolBtn(
                            icon = Icons.Rounded.FormatStrikethrough,
                            label = "Strikethrough",
                            selected = formatState.activeInline.contains(InlineFormat.STRIKETHROUGH),
                            mixed = formatState.mixedInline.contains(InlineFormat.STRIKETHROUGH)
                        ) { activeController?.toggleInlineFormat(InlineFormat.STRIKETHROUGH) }

                        RibbonToolBtn(
                            icon = Icons.Rounded.Title,
                            label = "Heading",
                            selected = formatState.activeHeading != BlockHeading.NORMAL,
                            modifier = Modifier.onGloballyPositioned { updateAnchor("HEADING", it.boundsInWindow().roundToIntRect()) }
                        ) { activePopup = ActiveToolPopup.HEADING }

                        RibbonToolBtn(
                            icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                            label = "Lists",
                            selected = formatState.activeListStyle != ListStyleType.NONE,
                            modifier = Modifier.onGloballyPositioned { updateAnchor("LISTS", it.boundsInWindow().roundToIntRect()) }
                        ) { activePopup = ActiveToolPopup.LISTS }

                        RibbonToolBtn(
                            icon = when (formatState.activeAlignment) {
                                TextAlignOption.CENTER -> Icons.Rounded.FormatAlignCenter
                                TextAlignOption.RIGHT -> Icons.AutoMirrored.Rounded.FormatAlignRight
                                TextAlignOption.JUSTIFY -> Icons.Rounded.FormatAlignJustify
                                TextAlignOption.LEFT -> Icons.AutoMirrored.Rounded.FormatAlignLeft
                            },
                            label = "Alignment",
                            selected = formatState.activeAlignment != TextAlignOption.LEFT,
                            modifier = Modifier.onGloballyPositioned { updateAnchor("ALIGNMENT", it.boundsInWindow().roundToIntRect()) }
                        ) { activePopup = ActiveToolPopup.ALIGNMENT }

                        RibbonToolBtn(
                            icon = Icons.Rounded.FormatColorText,
                            label = "Text Color",
                            selected = formatState.activeTextColor != null,
                            swatchTint = formatState.activeTextColor?.let { Color(it) },
                            modifier = Modifier.onGloballyPositioned { updateAnchor("TEXT_COLOR", it.boundsInWindow().roundToIntRect()) }
                        ) { activePopup = ActiveToolPopup.TEXT_COLOR }

                        RibbonToolBtn(
                            icon = Icons.Rounded.Highlight,
                            label = "Highlight",
                            selected = formatState.activeHighlightColor != null,
                            swatchTint = formatState.activeHighlightColor?.let { Color(it) },
                            modifier = Modifier.onGloballyPositioned { updateAnchor("HIGHLIGHT", it.boundsInWindow().roundToIntRect()) }
                        ) { activePopup = ActiveToolPopup.HIGHLIGHT }

                        RibbonToolBtn(
                            icon = Icons.Rounded.FormatLineSpacing,
                            label = "Line Spacing",
                            selected = formatState.lineSpacing != 1.5f,
                            modifier = Modifier.onGloballyPositioned { updateAnchor("LINE_SPACING", it.boundsInWindow().roundToIntRect()) }
                        ) { activePopup = ActiveToolPopup.LINE_SPACING }

                        RibbonToolBtn(Icons.Rounded.TableChart, "Insert Table") {
                            showTableDialog = true
                        }
                        RibbonToolBtn(Icons.Rounded.Image, "Insert Image") {
                            imagePicker.launch("image/*")
                        }
                        RibbonToolBtn(Icons.Rounded.FormatClear, "Clear Formatting") {
                            activeController?.clearFormatting()
                        }
                        RibbonToolBtn(Icons.Rounded.MoreHoriz, "All Formatting Tools", selected = showFullToolbarSheet) {
                            showFullToolbarSheet = !showFullToolbarSheet
                        }
                    }
                }
                if (settings.ribbonPosition == RibbonPosition.TOP) {
                    HorizontalDivider(color = colors.divider)
                }
            }
        }
    }

    Scaffold(
        containerColor = bgColor,
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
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
                                text = {
                                    Text(
                                        if (settings.ribbonPosition == RibbonPosition.BOTTOM) "Move Ribbon to Top" else "Move Ribbon to Bottom",
                                        color = colors.primaryText
                                    )
                                },
                                leadingIcon = { Icon(Icons.Rounded.SwapVert, null, tint = colors.primaryAccent) },
                                onClick = {
                                    showMoreMenu = false
                                    viewModel.setRibbonPosition(
                                        if (settings.ribbonPosition == RibbonPosition.BOTTOM) RibbonPosition.TOP else RibbonPosition.BOTTOM
                                    )
                                }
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
                                        activeController?.focusMatch(matches[matchIndex])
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
                                        activeController?.replaceOne(findQuery, replaceQuery, it)
                                    }
                                }
                            ) { Text("Replace", color = colors.primaryAccent) }
                            TextButton(
                                onClick = { activeController?.replaceAll(findQuery, replaceQuery) }
                            ) { Text("All", color = colors.primaryAccent) }
                        }
                    }
                }

                if (settings.ribbonPosition == RibbonPosition.TOP) {
                    FormattingRibbonBar()
                }
            }
        },
        bottomBar = {
            if (settings.ribbonPosition == RibbonPosition.BOTTOM) {
                FormattingRibbonBar()
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(mainScrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AnimatedVisibility(visible = !isTitleCommitted) {
                Column(modifier = Modifier.padding(bottom = 4.dp)) {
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

                blocks.forEachIndexed { blockIdx, block ->
                    when (block) {
                        is NoteBlock.TextBlock -> {
                            key(block.id) {
                                val controller = remember(block.id) { ensureController(block.id) }
                                AndroidView(
                                    factory = { ctx ->
                                        RichEditText(ctx).apply {
                                            background = null
                                            gravity = Gravity.TOP or Gravity.START
                                            isVerticalScrollBarEnabled = false
                                            overScrollMode = View.OVER_SCROLL_NEVER
                                            movementMethod = ArrowKeyMovementMethod.getInstance()
                                            setTextColor(textColorInt)
                                            setHintTextColor(hintColorInt)
                                            hint = if (blockIdx == 0) "Write your rich note in Bangla or English..." else "Continue writing..."
                                            setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSizeSp)
                                            inputType = EditorInfo.TYPE_CLASS_TEXT or
                                                EditorInfo.TYPE_TEXT_FLAG_MULTI_LINE or
                                                EditorInfo.TYPE_TEXT_FLAG_CAP_SENTENCES
                                            setOnFocusChangeListener { _, hasFocus ->
                                                if (hasFocus) {
                                                    focusedTextBlockId = block.id
                                                    selectedTableBlockId = null
                                                    selectedImageBlockId = null
                                                    controller.refreshFormatState()
                                                }
                                            }
                                            setOnClickListener {
                                                focusedTextBlockId = block.id
                                                selectedTableBlockId = null
                                                selectedImageBlockId = null
                                                controller.toggleChecklistOnCurrentLine()
                                            }
                                            controller.onContentChanged = { plain, html ->
                                                blocks = blocks.map { existing ->
                                                    if (existing.id == block.id && existing is NoteBlock.TextBlock) {
                                                        existing.copy(html = html, plain = plain)
                                                    } else existing
                                                }
                                            }
                                            controller.onFormatStateChanged = { st ->
                                                if (focusedTextBlockId == null || focusedTextBlockId == block.id) {
                                                    formatState = st
                                                }
                                            }
                                            controller.attach(this, block.html, block.plain)
                                        }
                                    },
                                    update = { edit ->
                                        edit.setTextColor(textColorInt)
                                        edit.setHintTextColor(hintColorInt)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = if (blocks.size == 1) 280.dp else 44.dp)
                                )
                            }
                        }

                        is NoteBlock.TableBlock -> {
                            key(block.id) {
                                InteractiveGridTableBlock(
                                    table = block,
                                    isSelected = selectedTableBlockId == block.id,
                                    onSelect = {
                                        selectedTableBlockId = block.id
                                        selectedImageBlockId = null
                                    },
                                    onUpdateRows = { nextRows ->
                                        blocks = blocks.map {
                                            if (it.id == block.id && it is NoteBlock.TableBlock) it.copy(rows = nextRows) else it
                                        }
                                    },
                                    onDelete = {
                                        blocks = blocks.filterNot { it.id == block.id }
                                        selectedTableBlockId = null
                                    }
                                )
                            }
                        }

                        is NoteBlock.ImageBlock -> {
                            key(block.id) {
                                InteractiveResizableImageBlock(
                                    image = block,
                                    isSelected = selectedImageBlockId == block.id,
                                    onSelect = {
                                        selectedImageBlockId = block.id
                                        selectedTableBlockId = null
                                    },
                                    onUpdate = { updated ->
                                        blocks = blocks.map {
                                            if (it.id == block.id) updated else it
                                        }
                                    },
                                    onDelete = {
                                        blocks = blocks.filterNot { it.id == block.id }
                                        selectedImageBlockId = null
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(110.dp))
        }
    }

    // --- Smart Compact Anchor Popups ---
    val preferAbove = settings.ribbonPosition == RibbonPosition.BOTTOM
    val fallbackAnchor = IntRect(40, 400, 120, 460)

    when (activePopup) {
        ActiveToolPopup.LISTS -> ListToolPopup(
            anchorBounds = anchorBoundsMap["LISTS"] ?: fallbackAnchor,
            preferAbove = preferAbove,
            activeList = formatState.activeListStyle,
            onSelect = { activeController?.applyListStyle(it) },
            onDismiss = { activePopup = null }
        )
        ActiveToolPopup.ALIGNMENT -> AlignmentToolPopup(
            anchorBounds = anchorBoundsMap["ALIGNMENT"] ?: fallbackAnchor,
            preferAbove = preferAbove,
            activeAlign = formatState.activeAlignment,
            onSelect = { activeController?.applyAlignment(it) },
            onDismiss = { activePopup = null }
        )
        ActiveToolPopup.HEADING -> HeadingToolPopup(
            anchorBounds = anchorBoundsMap["HEADING"] ?: fallbackAnchor,
            preferAbove = preferAbove,
            activeHeading = formatState.activeHeading,
            onSelect = { activeController?.applyHeading(it) },
            onDismiss = { activePopup = null }
        )
        ActiveToolPopup.TEXT_COLOR -> TextColorToolPopup(
            anchorBounds = anchorBoundsMap["TEXT_COLOR"] ?: fallbackAnchor,
            preferAbove = preferAbove,
            activeColor = formatState.activeTextColor,
            onSelect = { activeController?.applyTextColor(it) },
            onDismiss = { activePopup = null }
        )
        ActiveToolPopup.HIGHLIGHT -> HighlightColorToolPopup(
            anchorBounds = anchorBoundsMap["HIGHLIGHT"] ?: fallbackAnchor,
            preferAbove = preferAbove,
            activeHighlight = formatState.activeHighlightColor,
            onSelect = { activeController?.applyHighlightSwatch(it) },
            onDismiss = { activePopup = null }
        )
        ActiveToolPopup.LINE_SPACING -> LineSpacingToolPopup(
            anchorBounds = anchorBoundsMap["LINE_SPACING"] ?: fallbackAnchor,
            preferAbove = preferAbove,
            currentSpacing = formatState.lineSpacing,
            onSelect = { activeController?.setLineSpacing(it) },
            onDismiss = { activePopup = null }
        )
        null -> Unit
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
                                selectedLabelColor = Color.White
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
                        0 -> {
                            ToolRowGrid(
                                items = listOf(
                                    ToolTileData("Bold", Icons.Rounded.FormatBold, formatState.activeInline.contains(InlineFormat.BOLD)) {
                                        activeController?.toggleInlineFormat(InlineFormat.BOLD)
                                    },
                                    ToolTileData("Italic", Icons.Rounded.FormatItalic, formatState.activeInline.contains(InlineFormat.ITALIC)) {
                                        activeController?.toggleInlineFormat(InlineFormat.ITALIC)
                                    },
                                    ToolTileData("Underline", Icons.Rounded.FormatUnderlined, formatState.activeInline.contains(InlineFormat.UNDERLINE)) {
                                        activeController?.toggleInlineFormat(InlineFormat.UNDERLINE)
                                    },
                                    ToolTileData("Strike", Icons.Rounded.FormatStrikethrough, formatState.activeInline.contains(InlineFormat.STRIKETHROUGH)) {
                                        activeController?.toggleInlineFormat(InlineFormat.STRIKETHROUGH)
                                    },
                                    ToolTileData("Superscript", Icons.Rounded.Superscript, formatState.activeInline.contains(InlineFormat.SUPERSCRIPT)) {
                                        activeController?.toggleInlineFormat(InlineFormat.SUPERSCRIPT)
                                    },
                                    ToolTileData("Subscript", Icons.Rounded.Subscript, formatState.activeInline.contains(InlineFormat.SUBSCRIPT)) {
                                        activeController?.toggleInlineFormat(InlineFormat.SUBSCRIPT)
                                    }
                                )
                            )
                        }
                        1 -> {
                            ToolRowGrid(
                                items = listOf(
                                    ToolTileData("Title", Icons.Rounded.Title, formatState.activeHeading == BlockHeading.TITLE) { activeController?.applyHeading(BlockHeading.TITLE) },
                                    ToolTileData("Heading 1", Icons.Rounded.FormatSize, formatState.activeHeading == BlockHeading.H1) { activeController?.applyHeading(BlockHeading.H1) },
                                    ToolTileData("Heading 2", Icons.Rounded.FormatSize, formatState.activeHeading == BlockHeading.H2) { activeController?.applyHeading(BlockHeading.H2) },
                                    ToolTileData("Heading 3", Icons.Rounded.FormatSize, formatState.activeHeading == BlockHeading.H3) { activeController?.applyHeading(BlockHeading.H3) },
                                    ToolTileData("Heading 4", Icons.Rounded.FormatSize, formatState.activeHeading == BlockHeading.H4) { activeController?.applyHeading(BlockHeading.H4) },
                                    ToolTileData("Normal", Icons.Rounded.Notes, formatState.activeHeading == BlockHeading.NORMAL) { activeController?.applyHeading(BlockHeading.NORMAL) },
                                    ToolTileData("Quote", Icons.Rounded.FormatQuote, formatState.activeHeading == BlockHeading.QUOTE) { activeController?.applyHeading(BlockHeading.QUOTE) }
                                )
                            )
                        }
                        2 -> {
                            ToolRowGrid(
                                items = listOf(
                                    ToolTileData("Text Color", Icons.Rounded.FormatColorText, formatState.activeTextColor != null) {
                                        showFullToolbarSheet = false; activePopup = ActiveToolPopup.TEXT_COLOR
                                    },
                                    ToolTileData("Highlight", Icons.Rounded.Highlight, formatState.activeHighlightColor != null) {
                                        showFullToolbarSheet = false; activePopup = ActiveToolPopup.HIGHLIGHT
                                    },
                                    ToolTileData("Sans Font", Icons.Rounded.FontDownload, false) { activeController?.applyFontFamily("sans-serif") },
                                    ToolTileData("Serif Font", Icons.Rounded.FontDownload, false) { activeController?.applyFontFamily("serif") },
                                    ToolTileData("Mono Font", Icons.Rounded.Code, false) { activeController?.applyFontFamily("monospace") },
                                    ToolTileData("Clear Format", Icons.Rounded.FormatClear, false) { activeController?.clearFormatting() }
                                )
                            )
                        }
                        3 -> {
                            ToolRowGrid(
                                items = listOf(
                                    ToolTileData("Disc Bullet", Icons.AutoMirrored.Rounded.FormatListBulleted, formatState.activeListStyle == ListStyleType.DISC) { activeController?.applyListStyle(ListStyleType.DISC) },
                                    ToolTileData("Circle", Icons.Rounded.RadioButtonUnchecked, formatState.activeListStyle == ListStyleType.CIRCLE) { activeController?.applyListStyle(ListStyleType.CIRCLE) },
                                    ToolTileData("Square", Icons.Rounded.CheckBoxOutlineBlank, formatState.activeListStyle == ListStyleType.SQUARE) { activeController?.applyListStyle(ListStyleType.SQUARE) },
                                    ToolTileData("Numbered", Icons.Rounded.FormatListNumbered, formatState.activeListStyle == ListStyleType.NUMBERED) { activeController?.applyListStyle(ListStyleType.NUMBERED) },
                                    ToolTileData("Alpha a,b,c", Icons.Rounded.SortByAlpha, formatState.activeListStyle == ListStyleType.ALPHA) { activeController?.applyListStyle(ListStyleType.ALPHA) },
                                    ToolTileData("Roman i,ii", Icons.Rounded.FormatListNumbered, formatState.activeListStyle == ListStyleType.ROMAN) { activeController?.applyListStyle(ListStyleType.ROMAN) },
                                    ToolTileData("Checklist", Icons.Rounded.CheckBox, formatState.activeListStyle == ListStyleType.CHECKLIST) { activeController?.applyListStyle(ListStyleType.CHECKLIST) },
                                    ToolTileData("Nested", Icons.Rounded.SubdirectoryArrowRight, formatState.activeListStyle == ListStyleType.NESTED) { activeController?.applyListStyle(ListStyleType.NESTED) }
                                )
                            )
                        }
                        4 -> {
                            ToolRowGrid(
                                items = listOf(
                                    ToolTileData("Align Left", Icons.AutoMirrored.Rounded.FormatAlignLeft, formatState.activeAlignment == TextAlignOption.LEFT) { activeController?.applyAlignment(TextAlignOption.LEFT) },
                                    ToolTileData("Center", Icons.Rounded.FormatAlignCenter, formatState.activeAlignment == TextAlignOption.CENTER) { activeController?.applyAlignment(TextAlignOption.CENTER) },
                                    ToolTileData("Align Right", Icons.AutoMirrored.Rounded.FormatAlignRight, formatState.activeAlignment == TextAlignOption.RIGHT) { activeController?.applyAlignment(TextAlignOption.RIGHT) },
                                    ToolTileData("Justify", Icons.Rounded.FormatAlignJustify, formatState.activeAlignment == TextAlignOption.JUSTIFY) { activeController?.applyAlignment(TextAlignOption.JUSTIFY) },
                                    ToolTileData("Indent +", Icons.AutoMirrored.Rounded.FormatIndentIncrease, false) { activeController?.changeIndent(true) },
                                    ToolTileData("Indent -", Icons.AutoMirrored.Rounded.FormatIndentDecrease, false) { activeController?.changeIndent(false) },
                                    ToolTileData("Line Space", Icons.Rounded.FormatLineSpacing, false) { showFullToolbarSheet = false; activePopup = ActiveToolPopup.LINE_SPACING }
                                )
                            )
                        }
                        5 -> {
                            ToolRowGrid(
                                items = listOf(
                                    ToolTileData("Image", Icons.Rounded.Image, false) { showFullToolbarSheet = false; imagePicker.launch("image/*") },
                                    ToolTileData("Hyperlink", Icons.Rounded.Link, false) { showFullToolbarSheet = false; showLinkDialog = true },
                                    ToolTileData("Table", Icons.Rounded.TableChart, false) { showFullToolbarSheet = false; showTableDialog = true },
                                    ToolTileData("Divider", Icons.Rounded.HorizontalRule, false) { activeController?.insertTextAtCursor("\n────────────\n") },
                                    ToolTileData("Quote Block", Icons.Rounded.FormatQuote, false) { activeController?.applyHeading(BlockHeading.QUOTE) },
                                    ToolTileData("Code Block", Icons.Rounded.Code, false) { activeController?.insertCodeBlock() },
                                    ToolTileData("Attachment", Icons.Rounded.AttachFile, false) { showFullToolbarSheet = false; filePicker.launch(arrayOf("*/*")) },
                                    ToolTileData("Date & Time", Icons.Rounded.Event, false) { activeController?.insertDateTime() }
                                )
                            )
                        }
                        else -> {
                            ToolRowGrid(
                                items = listOf(
                                    ToolTileData("Undo", Icons.Rounded.Undo, false) { activeController?.undo() },
                                    ToolTileData("Redo", Icons.Rounded.Redo, false) { activeController?.redo() },
                                    ToolTileData("Find/Replace", Icons.Rounded.FindReplace, false) { showFullToolbarSheet = false; showFindReplace = true },
                                    ToolTileData("Select All", Icons.Rounded.SelectAll, false) { activeController?.selectAll() },
                                    ToolTileData("Copy", Icons.Rounded.ContentCopy, false) { activeController?.copySelection(context) },
                                    ToolTileData("Paste", Icons.Rounded.ContentPaste, false) { activeController?.pasteFromClipboard(context) }
                                )
                            )
                        }
                    }
                }
            }
        }
    }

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
                    if (linkUrl.isNotBlank()) activeController?.insertHyperlink(linkText, linkUrl)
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
            title = { Text("Insert Grid Table", color = colors.primaryText) },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Rows: $rows", color = colors.primaryText)
                    TextButton(onClick = { rows = (rows % 6) + 2 }) { Text("Change") }
                    Text("Cols: $cols", color = colors.primaryText)
                    TextButton(onClick = { cols = (cols % 5) + 2 }) { Text("Change") }
                }
            },
            confirmButton = {
                Button(onClick = { insertTableBlock(rows, cols); showTableDialog = false }) { Text("Insert") }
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
private fun InteractiveGridTableBlock(
    table: NoteBlock.TableBlock,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onUpdateRows: (List<List<String>>) -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    val borderColor = if (isSelected) colors.primaryAccent else colors.divider

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .background(colors.primarySurface.copy(alpha = 0.7f))
            .clickable { onSelect() }
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (isSelected) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TableActionChip("+ Row") {
                    val colCount = table.rows.firstOrNull()?.size ?: 2
                    onUpdateRows(table.rows + listOf(List(colCount) { "" }))
                }
                TableActionChip("- Row", enabled = table.rows.size > 1) {
                    if (table.rows.size > 1) onUpdateRows(table.rows.dropLast(1))
                }
                TableActionChip("+ Col") {
                    onUpdateRows(table.rows.mapIndexed { rIdx, row ->
                        row + if (rIdx == 0) "Col ${row.size + 1}" else ""
                    })
                }
                TableActionChip("- Col", enabled = (table.rows.firstOrNull()?.size ?: 0) > 1) {
                    if ((table.rows.firstOrNull()?.size ?: 0) > 1) {
                        onUpdateRows(table.rows.map { it.dropLast(1) })
                    }
                }
                TableActionChip("Remove", isDestructive = true, onClick = onDelete)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .border(1.dp, colors.divider)
        ) {
            table.rows.forEachIndexed { rIdx, row ->
                Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                    row.forEachIndexed { cIdx, cellText ->
                        val isHeader = rIdx == 0
                        Box(
                            modifier = Modifier
                                .width(116.dp)
                                .fillMaxHeight()
                                .background(if (isHeader) colors.secondarySurface else Color.Transparent)
                                .border(0.5.dp, colors.divider)
                                .padding(horizontal = 8.dp, vertical = 7.dp)
                        ) {
                            BasicTextField(
                                value = cellText,
                                onValueChange = { updated ->
                                    val next = table.rows.mapIndexed { ri, r ->
                                        if (ri == rIdx) r.mapIndexed { ci, c -> if (ci == cIdx) updated else c }
                                        else r
                                    }
                                    onUpdateRows(next)
                                },
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = colors.primaryText,
                                    fontWeight = if (isHeader) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                cursorBrush = SolidColor(colors.primaryAccent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { if (it.isFocused) onSelect() },
                                decorationBox = { inner ->
                                    if (cellText.isEmpty()) {
                                        Text(
                                            if (isHeader) "Header" else "Cell",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.secondaryText.copy(alpha = 0.6f)
                                        )
                                    }
                                    inner()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TableActionChip(
    label: String,
    enabled: Boolean = true,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = colors.secondarySurface,
        border = BorderStroke(1.dp, if (isDestructive) colors.error.copy(alpha = 0.5f) else colors.divider),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = when {
                !enabled -> colors.secondaryText.copy(alpha = 0.4f)
                isDestructive -> colors.error
                else -> colors.primaryAccent
            },
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun InteractiveResizableImageBlock(
    image: NoteBlock.ImageBlock,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onUpdate: (NoteBlock.ImageBlock) -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val bitmap = remember(image.uri) { RichBlockDocument.loadBitmap(context, image.uri) }
    var containerWidthPx by remember { mutableIntStateOf(800) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { containerWidthPx = it.size.width.coerceAtLeast(240) },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (isSelected) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.secondarySurface)
                    .border(1.dp, colors.divider, RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "${(image.widthFraction * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.primaryAccent
                )
                Spacer(Modifier.weight(1f))
                ImageAlign.entries.forEach { align ->
                    val icon = when (align) {
                        ImageAlign.LEFT -> Icons.AutoMirrored.Rounded.FormatAlignLeft
                        ImageAlign.CENTER -> Icons.Rounded.FormatAlignCenter
                        ImageAlign.RIGHT -> Icons.AutoMirrored.Rounded.FormatAlignRight
                    }
                    IconButton(
                        onClick = { onUpdate(image.copy(alignment = align)) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            icon,
                            contentDescription = align.name,
                            tint = if (image.alignment == align) colors.primaryAccent else colors.secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove image", tint = colors.error, modifier = Modifier.size(18.dp))
                }
            }
        }

        val boxAlignment = when (image.alignment) {
            ImageAlign.LEFT -> Alignment.CenterStart
            ImageAlign.CENTER -> Alignment.Center
            ImageAlign.RIGHT -> Alignment.CenterEnd
        }

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = boxAlignment) {
            val widthDp = with(density) { (containerWidthPx * image.widthFraction).toDp() }
            Box(
                modifier = Modifier
                    .width(widthDp)
                    .aspectRatio(image.aspectRatio)
                    .clip(RoundedCornerShape(12.dp))
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) colors.primaryAccent else colors.divider,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable { onSelect() }
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Inserted image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize().background(colors.secondarySurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.BrokenImage, contentDescription = null, tint = colors.secondaryText)
                    }
                }

                // 4 Touch-Friendly Corner Resize Handles (Proportional Aspect-Ratio Locked)
                if (isSelected) {
                    val handleAlignments = listOf(
                        Alignment.TopStart to -1f,
                        Alignment.TopEnd to 1f,
                        Alignment.BottomStart to -1f,
                        Alignment.BottomEnd to 1f
                    )
                    handleAlignments.forEach { (align, dirX) ->
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .align(align)
                                .size(38.dp)
                                .pointerInput(image.id, containerWidthPx) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        val deltaFraction = (dragAmount.x * dirX) / containerWidthPx.toFloat()
                                        val nextFraction = (image.widthFraction + deltaFraction).coerceIn(0.30f, 1.0f)
                                        onUpdate(image.copy(widthFraction = nextFraction))
                                    }
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(colors.primaryAccent)
                                    .border(2.dp, colors.mainBackground, CircleShape)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RibbonToolBtn(
    icon: ImageVector,
    label: String,
    selected: Boolean = false,
    mixed: Boolean = false,
    enabled: Boolean = true,
    swatchTint: Color? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = when {
            selected -> colors.floatingActionBar
            mixed -> colors.floatingActionBar.copy(alpha = 0.45f)
            else -> Color.Transparent
        },
        modifier = modifier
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
                    swatchTint != null -> swatchTint
                    selected -> Color.White
                    else -> colors.primaryText
                },
                modifier = Modifier.size(20.dp)
            )
            if (mixed && !selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(colors.primaryAccent)
                )
            }
        }
    }
}

private data class ToolTileData(
    val label: String,
    val icon: ImageVector,
    val active: Boolean,
    val onClick: () -> Unit
)

@Composable
private fun ToolRowGrid(items: List<ToolTileData>) {
    val colors = LocalEdgeNoteColors.current
    items.chunked(3).forEach { row ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            row.forEach { item ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (item.active) colors.floatingActionBar else colors.secondarySurface,
                    border = BorderStroke(1.dp, if (item.active) colors.primaryAccent else colors.divider),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = item.onClick)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            item.icon,
                            contentDescription = null,
                            tint = if (item.active) Color.White else colors.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            item.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (item.active) Color.White else colors.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            repeat(3 - row.size) {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}
