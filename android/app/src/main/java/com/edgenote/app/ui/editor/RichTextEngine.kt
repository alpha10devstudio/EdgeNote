package com.edgenote.app.ui.editor

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.text.Editable
import android.text.Layout
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextWatcher
import android.text.style.AlignmentSpan
import android.text.style.BackgroundColorSpan
import android.text.style.BulletSpan
import android.text.style.ForegroundColorSpan
import android.text.style.ImageSpan
import android.text.style.LeadingMarginSpan
import android.text.style.QuoteSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.SubscriptSpan
import android.text.style.SuperscriptSpan
import android.text.style.TypefaceSpan
import android.text.style.URLSpan
import android.text.style.UnderlineSpan
import android.widget.EditText
import androidx.core.text.HtmlCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class InlineFormat {
    BOLD,
    ITALIC,
    UNDERLINE,
    STRIKETHROUGH,
    SUPERSCRIPT,
    SUBSCRIPT
}

enum class BlockHeading {
    TITLE, H1, H2, H3, H4, NORMAL, QUOTE
}

data class RichSnapshot(
    val html: String,
    val cursor: Int
)

class RichEditText(context: Context) : EditText(context) {
    var onSelectionChangedListener: ((selStart: Int, selEnd: Int) -> Unit)? = null

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        onSelectionChangedListener?.invoke(selStart, selEnd)
    }
}

class RichEditController {
    var editText: EditText? = null
    var activeInlineStyles: Set<InlineFormat> = emptySet()
    var activeTextColor: Int? = null
    var activeHighlightColor: Int? = null
    var activeFontSizeScale: Float? = null
    var activeFontFamily: String? = null
    var lineSpacingMultiplier: Float = 1.25f
    var paragraphSpacingPx: Int = 12

    private val undoStack = mutableListOf<RichSnapshot>()
    private val redoStack = mutableListOf<RichSnapshot>()
    private var suppressWatcher = false

    var onContentChanged: ((plain: String, html: String) -> Unit)? = null
    var onSelectionChangedCallback: ((Set<InlineFormat>) -> Unit)? = null

    fun attach(view: EditText, initialHtml: String, initialPlain: String) {
        editText = view
        suppressWatcher = true
        val spanned = if (initialHtml.isNotBlank()) {
            HtmlCompat.fromHtml(initialHtml, HtmlCompat.FROM_HTML_MODE_COMPACT)
        } else {
            SpannableStringBuilder(initialPlain)
        }
        view.setText(spanned)
        view.setLineSpacing(paragraphSpacingPx.toFloat(), lineSpacingMultiplier)
        suppressWatcher = false

        view.addTextChangedListener(object : TextWatcher {
            private var insertStart = 0
            private var insertCount = 0

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                if (!suppressWatcher && s != null) {
                    pushUndoSnapshot(s, view.selectionStart.coerceAtLeast(0))
                }
            }

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                insertStart = start
                insertCount = count
            }

            override fun afterTextChanged(s: Editable?) {
                if (suppressWatcher || s == null) return
                if (insertCount > 0 && insertStart + insertCount <= s.length) {
                    applyPendingStylesToRange(s, insertStart, insertStart + insertCount)
                }
                emitChange(s)
            }
        })
    }

    private fun pushUndoSnapshot(seq: CharSequence, cursor: Int) {
        val html = if (seq is android.text.Spanned) {
            HtmlCompat.toHtml(seq, HtmlCompat.TO_HTML_PARAGRAPH_LINES_CONSECUTIVE)
        } else {
            seq.toString()
        }
        if (undoStack.lastOrNull()?.html == html) return
        undoStack.add(RichSnapshot(html, cursor))
        if (undoStack.size > 50) undoStack.removeAt(0)
        redoStack.clear()
    }

    fun canUndo(): Boolean = undoStack.isNotEmpty()
    fun canRedo(): Boolean = redoStack.isNotEmpty()

    fun undo() {
        val view = editText ?: return
        val prev = undoStack.removeLastOrNull() ?: return
        val currentHtml = HtmlCompat.toHtml(view.text, HtmlCompat.TO_HTML_PARAGRAPH_LINES_CONSECUTIVE)
        redoStack.add(RichSnapshot(currentHtml, view.selectionStart.coerceAtLeast(0)))
        restoreSnapshot(view, prev)
    }

    fun redo() {
        val view = editText ?: return
        val next = redoStack.removeLastOrNull() ?: return
        val currentHtml = HtmlCompat.toHtml(view.text, HtmlCompat.TO_HTML_PARAGRAPH_LINES_CONSECUTIVE)
        undoStack.add(RichSnapshot(currentHtml, view.selectionStart.coerceAtLeast(0)))
        restoreSnapshot(view, next)
    }

    private fun restoreSnapshot(view: EditText, snap: RichSnapshot) {
        suppressWatcher = true
        val spanned = HtmlCompat.fromHtml(snap.html, HtmlCompat.FROM_HTML_MODE_COMPACT)
        view.setText(spanned)
        view.setSelection(snap.cursor.coerceIn(0, view.text.length))
        suppressWatcher = false
        emitChange(view.text)
    }

    private fun applyPendingStylesToRange(editable: Editable, start: Int, end: Int) {
        suppressWatcher = true
        activeInlineStyles.forEach { style ->
            when (style) {
                InlineFormat.BOLD -> editable.setSpan(StyleSpan(Typeface.BOLD), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                InlineFormat.ITALIC -> editable.setSpan(StyleSpan(Typeface.ITALIC), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                InlineFormat.UNDERLINE -> editable.setSpan(UnderlineSpan(), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                InlineFormat.STRIKETHROUGH -> editable.setSpan(StrikethroughSpan(), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                InlineFormat.SUPERSCRIPT -> editable.setSpan(SuperscriptSpan(), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                InlineFormat.SUBSCRIPT -> editable.setSpan(SubscriptSpan(), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        activeTextColor?.let {
            editable.setSpan(ForegroundColorSpan(it), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        activeHighlightColor?.let {
            editable.setSpan(BackgroundColorSpan(it), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        activeFontSizeScale?.let {
            editable.setSpan(RelativeSizeSpan(it), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        activeFontFamily?.let {
            editable.setSpan(TypefaceSpan(it), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        suppressWatcher = false
    }

    fun toggleInlineFormat(format: InlineFormat) {
        val view = editText ?: return
        val editable = view.text ?: return
        val start = view.selectionStart.coerceAtLeast(0)
        val end = view.selectionEnd.coerceAtLeast(0)

        if (start == end) {
            activeInlineStyles = if (activeInlineStyles.contains(format)) {
                activeInlineStyles - format
            } else {
                activeInlineStyles + format
            }
            onSelectionChangedCallback?.invoke(activeInlineStyles)
            return
        }

        val min = minOf(start, end)
        val max = maxOf(start, end)
        pushUndoSnapshot(editable, start)
        suppressWatcher = true

        when (format) {
            InlineFormat.BOLD -> toggleStyleSpan(editable, min, max, Typeface.BOLD)
            InlineFormat.ITALIC -> toggleStyleSpan(editable, min, max, Typeface.ITALIC)
            InlineFormat.UNDERLINE -> toggleClassSpan(editable, min, max, UnderlineSpan::class.java) { UnderlineSpan() }
            InlineFormat.STRIKETHROUGH -> toggleClassSpan(editable, min, max, StrikethroughSpan::class.java) { StrikethroughSpan() }
            InlineFormat.SUPERSCRIPT -> toggleClassSpan(editable, min, max, SuperscriptSpan::class.java) { SuperscriptSpan() }
            InlineFormat.SUBSCRIPT -> toggleClassSpan(editable, min, max, SubscriptSpan::class.java) { SubscriptSpan() }
        }

        view.setSelection(min, max)
        suppressWatcher = false
        emitChange(editable)
    }

    private fun toggleStyleSpan(editable: Editable, start: Int, end: Int, style: Int) {
        val existing = editable.getSpans(start, end, StyleSpan::class.java).filter { it.style == style }
        if (existing.isNotEmpty()) {
            existing.forEach { editable.removeSpan(it) }
        } else {
            editable.setSpan(StyleSpan(style), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun <T> toggleClassSpan(editable: Editable, start: Int, end: Int, clazz: Class<T>, factory: () -> T) {
        val existing = editable.getSpans(start, end, clazz)
        if (existing.isNotEmpty()) {
            existing.forEach { editable.removeSpan(it) }
        } else {
            editable.setSpan(factory(), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    fun applyHeading(heading: BlockHeading) {
        val view = editText ?: return
        val editable = view.text ?: return
        val (lineStart, lineEnd) = currentLineBounds(editable, view.selectionStart, view.selectionEnd)
        pushUndoSnapshot(editable, view.selectionStart)
        suppressWatcher = true

        editable.getSpans(lineStart, lineEnd, RelativeSizeSpan::class.java).forEach { editable.removeSpan(it) }
        editable.getSpans(lineStart, lineEnd, QuoteSpan::class.java).forEach { editable.removeSpan(it) }

        when (heading) {
            BlockHeading.TITLE -> {
                editable.setSpan(RelativeSizeSpan(1.55f), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                editable.setSpan(StyleSpan(Typeface.BOLD), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            BlockHeading.H1 -> {
                editable.setSpan(RelativeSizeSpan(1.40f), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                editable.setSpan(StyleSpan(Typeface.BOLD), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            BlockHeading.H2 -> {
                editable.setSpan(RelativeSizeSpan(1.25f), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                editable.setSpan(StyleSpan(Typeface.BOLD), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            BlockHeading.H3 -> {
                editable.setSpan(RelativeSizeSpan(1.15f), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                editable.setSpan(StyleSpan(Typeface.BOLD), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            BlockHeading.H4 -> {
                editable.setSpan(RelativeSizeSpan(1.06f), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                editable.setSpan(StyleSpan(Typeface.BOLD), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            BlockHeading.NORMAL -> {
                editable.getSpans(lineStart, lineEnd, StyleSpan::class.java).forEach { editable.removeSpan(it) }
            }
            BlockHeading.QUOTE -> {
                editable.setSpan(QuoteSpan(0xFFA5B4FC.toInt()), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                editable.setSpan(StyleSpan(Typeface.ITALIC), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        suppressWatcher = false
        emitChange(editable)
    }

    fun applyTextColor(colorInt: Int) {
        val view = editText ?: return
        val editable = view.text ?: return
        val start = view.selectionStart.coerceAtLeast(0)
        val end = view.selectionEnd.coerceAtLeast(0)
        if (start == end) {
            activeTextColor = colorInt
            return
        }
        pushUndoSnapshot(editable, start)
        suppressWatcher = true
        editable.setSpan(ForegroundColorSpan(colorInt), minOf(start, end), maxOf(start, end), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        suppressWatcher = false
        emitChange(editable)
    }

    fun applyHighlightColor(colorInt: Int?) {
        val view = editText ?: return
        val editable = view.text ?: return
        val start = view.selectionStart.coerceAtLeast(0)
        val end = view.selectionEnd.coerceAtLeast(0)
        if (start == end) {
            activeHighlightColor = colorInt
            return
        }
        pushUndoSnapshot(editable, start)
        suppressWatcher = true
        val min = minOf(start, end)
        val max = maxOf(start, end)
        editable.getSpans(min, max, BackgroundColorSpan::class.java).forEach { editable.removeSpan(it) }
        if (colorInt != null) {
            editable.setSpan(BackgroundColorSpan(colorInt), min, max, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        suppressWatcher = false
        emitChange(editable)
    }

    fun applyFontSize(scale: Float) {
        val view = editText ?: return
        val editable = view.text ?: return
        val start = view.selectionStart.coerceAtLeast(0)
        val end = view.selectionEnd.coerceAtLeast(0)
        if (start == end) {
            activeFontSizeScale = scale
            return
        }
        pushUndoSnapshot(editable, start)
        suppressWatcher = true
        val min = minOf(start, end)
        val max = maxOf(start, end)
        editable.getSpans(min, max, RelativeSizeSpan::class.java).forEach { editable.removeSpan(it) }
        editable.setSpan(RelativeSizeSpan(scale), min, max, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        suppressWatcher = false
        emitChange(editable)
    }

    fun applyFontFamily(family: String) {
        val view = editText ?: return
        val editable = view.text ?: return
        val start = view.selectionStart.coerceAtLeast(0)
        val end = view.selectionEnd.coerceAtLeast(0)
        if (start == end) {
            activeFontFamily = family
            return
        }
        pushUndoSnapshot(editable, start)
        suppressWatcher = true
        val min = minOf(start, end)
        val max = maxOf(start, end)
        editable.getSpans(min, max, TypefaceSpan::class.java).forEach { editable.removeSpan(it) }
        editable.setSpan(TypefaceSpan(family), min, max, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        suppressWatcher = false
        emitChange(editable)
    }

    fun clearFormatting() {
        val view = editText ?: return
        val editable = view.text ?: return
        val start = view.selectionStart.coerceAtLeast(0)
        val end = view.selectionEnd.coerceAtLeast(0)
        activeInlineStyles = emptySet()
        activeTextColor = null
        activeHighlightColor = null
        activeFontSizeScale = null
        activeFontFamily = null
        onSelectionChangedCallback?.invoke(emptySet())
        if (start == end) return
        val min = minOf(start, end)
        val max = maxOf(start, end)
        pushUndoSnapshot(editable, start)
        suppressWatcher = true
        editable.getSpans(min, max, Any::class.java).forEach { span ->
            if (span is StyleSpan || span is UnderlineSpan || span is StrikethroughSpan ||
                span is SuperscriptSpan || span is SubscriptSpan || span is ForegroundColorSpan ||
                span is BackgroundColorSpan || span is RelativeSizeSpan || span is TypefaceSpan ||
                span is QuoteSpan || span is AlignmentSpan
            ) {
                editable.removeSpan(span)
            }
        }
        suppressWatcher = false
        emitChange(editable)
    }

    // --- Group 04: Lists (Bullet, Numbered, Checklist, Nested) ---
    fun toggleBulletList() {
        val view = editText ?: return
        val editable = view.text ?: return
        val (lineStart, lineEnd) = currentLineBounds(editable, view.selectionStart, view.selectionEnd)
        pushUndoSnapshot(editable, view.selectionStart)
        suppressWatcher = true
        val existing = editable.getSpans(lineStart, lineEnd, BulletSpan::class.java)
        if (existing.isNotEmpty()) {
            existing.forEach { editable.removeSpan(it) }
        } else {
            editable.setSpan(BulletSpan(24, 0xFFA5B4FC.toInt()), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        suppressWatcher = false
        emitChange(editable)
    }

    fun insertNumberedList() {
        prefixSelectedLines { idx, line ->
            val cleaned = line.replace(Regex("^\\d+\\.\\s*"), "")
            "${idx + 1}. $cleaned"
        }
    }

    fun insertOrToggleChecklist() {
        prefixSelectedLines { _, line ->
            when {
                line.startsWith("☐ ") -> "☑ " + line.removePrefix("☐ ")
                line.startsWith("☑ ") -> "☐ " + line.removePrefix("☑ ")
                else -> "☐ $line"
            }
        }
    }

    fun toggleChecklistOnCurrentLine(): Boolean {
        val view = editText ?: return false
        val editable = view.text ?: return false
        val (lineStart, lineEnd) = currentLineBounds(editable, view.selectionStart, view.selectionStart)
        val lineText = editable.subSequence(lineStart, lineEnd).toString()
        val toggled = when {
            lineText.startsWith("☐ ") -> "☑ " + lineText.removePrefix("☐ ")
            lineText.startsWith("☑ ") -> "☐ " + lineText.removePrefix("☑ ")
            else -> return false
        }
        pushUndoSnapshot(editable, view.selectionStart)
        suppressWatcher = true
        editable.replace(lineStart, lineEnd, toggled)
        suppressWatcher = false
        emitChange(editable)
        return true
    }

    fun insertNestedListItem() {
        prefixSelectedLines { _, line -> "    • ${line.trimStart()}" }
    }

    private fun prefixSelectedLines(transform: (index: Int, line: String) -> String) {
        val view = editText ?: return
        val editable = view.text ?: return
        val (lineStart, lineEnd) = currentLineBounds(editable, view.selectionStart, view.selectionEnd)
        val chunk = editable.subSequence(lineStart, lineEnd).toString()
        val lines = chunk.split("\n")
        val updated = lines.mapIndexed(transform).joinToString("\n")
        pushUndoSnapshot(editable, view.selectionStart)
        suppressWatcher = true
        editable.replace(lineStart, lineEnd, updated)
        suppressWatcher = false
        emitChange(editable)
    }

    // --- Group 05: Alignment & Spacing ---
    fun applyAlignment(alignment: Layout.Alignment) {
        val view = editText ?: return
        val editable = view.text ?: return
        val (lineStart, lineEnd) = currentLineBounds(editable, view.selectionStart, view.selectionEnd)
        pushUndoSnapshot(editable, view.selectionStart)
        suppressWatcher = true
        editable.getSpans(lineStart, lineEnd, AlignmentSpan::class.java).forEach { editable.removeSpan(it) }
        editable.setSpan(AlignmentSpan.Standard(alignment), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        suppressWatcher = false
        emitChange(editable)
    }

    fun changeIndent(increase: Boolean) {
        val view = editText ?: return
        val editable = view.text ?: return
        val (lineStart, lineEnd) = currentLineBounds(editable, view.selectionStart, view.selectionEnd)
        pushUndoSnapshot(editable, view.selectionStart)
        suppressWatcher = true
        val existing = editable.getSpans(lineStart, lineEnd, LeadingMarginSpan.Standard::class.java)
        val currentIndent = existing.firstOrNull()?.getLeadingMargin(true) ?: 0
        existing.forEach { editable.removeSpan(it) }
        val nextIndent = if (increase) (currentIndent + 40).coerceAtMost(240) else (currentIndent - 40).coerceAtLeast(0)
        if (nextIndent > 0) {
            editable.setSpan(LeadingMarginSpan.Standard(nextIndent), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        suppressWatcher = false
        emitChange(editable)
    }

    fun cycleLineSpacing(): Float {
        lineSpacingMultiplier = when (lineSpacingMultiplier) {
            1.0f -> 1.25f
            1.25f -> 1.5f
            1.5f -> 1.8f
            else -> 1.0f
        }
        editText?.setLineSpacing(paragraphSpacingPx.toFloat(), lineSpacingMultiplier)
        return lineSpacingMultiplier
    }

    fun cycleParagraphSpacing(): Int {
        paragraphSpacingPx = when (paragraphSpacingPx) {
            0 -> 12
            12 -> 24
            else -> 0
        }
        editText?.setLineSpacing(paragraphSpacingPx.toFloat(), lineSpacingMultiplier)
        return paragraphSpacingPx
    }

    // --- Group 06: Insert ---
    fun insertTextAtCursor(snippet: String) {
        val view = editText ?: return
        val editable = view.text ?: return
        val pos = view.selectionStart.coerceIn(0, editable.length)
        pushUndoSnapshot(editable, pos)
        suppressWatcher = true
        editable.insert(pos, snippet)
        view.setSelection((pos + snippet.length).coerceAtMost(editable.length))
        suppressWatcher = false
        emitChange(editable)
    }

    fun insertHyperlink(label: String, url: String) {
        val view = editText ?: return
        val editable = view.text ?: return
        val pos = view.selectionStart.coerceIn(0, editable.length)
        val display = label.ifBlank { url }
        pushUndoSnapshot(editable, pos)
        suppressWatcher = true
        editable.insert(pos, display)
        editable.setSpan(URLSpan(url), pos, pos + display.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        editable.setSpan(ForegroundColorSpan(0xFFA5B4FC.toInt()), pos, pos + display.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        view.setSelection((pos + display.length).coerceAtMost(editable.length))
        suppressWatcher = false
        emitChange(editable)
    }

    fun insertCodeBlock() {
        val view = editText ?: return
        val editable = view.text ?: return
        val pos = view.selectionStart.coerceIn(0, editable.length)
        val block = "\n  // code block\n"
        pushUndoSnapshot(editable, pos)
        suppressWatcher = true
        editable.insert(pos, block)
        editable.setSpan(TypefaceSpan("monospace"), pos, pos + block.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        editable.setSpan(BackgroundColorSpan(0xFF232B38.toInt()), pos, pos + block.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        suppressWatcher = false
        emitChange(editable)
    }

    fun insertTable(rows: Int, cols: Int) {
        val header = (1..cols).joinToString(" | ") { "Col $it" }
        val sep = (1..cols).joinToString("-+-") { "---" }
        val body = (1 until rows).joinToString("\n") { (1..cols).joinToString(" | ") { "   " } }
        val table = "\n$header\n$sep\n$body\n"
        insertTextAtCursor(table)
    }

    fun insertDateTime() {
        val stamp = SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()).format(Date())
        insertTextAtCursor(stamp)
    }

    fun insertImageFromUri(context: Context, uri: Uri) {
        val view = editText ?: return
        val editable = view.text ?: return
        runCatching {
            val stream = context.contentResolver.openInputStream(uri)
            val drawable = BitmapDrawable(context.resources, stream)
            val maxW = (view.width.takeIf { it > 0 } ?: 600) - 48
            val ratio = if (drawable.intrinsicWidth > maxW && drawable.intrinsicWidth > 0) {
                maxW.toFloat() / drawable.intrinsicWidth.toFloat()
            } else 1f
            val w = (drawable.intrinsicWidth * ratio).toInt().coerceAtLeast(120)
            val h = (drawable.intrinsicHeight * ratio).toInt().coerceAtLeast(120)
            drawable.setBounds(0, 0, w, h)

            val pos = view.selectionStart.coerceIn(0, editable.length)
            pushUndoSnapshot(editable, pos)
            suppressWatcher = true
            editable.insert(pos, "\n[Image]\n")
            editable.setSpan(ImageSpan(drawable, uri.toString()), pos + 1, pos + 8, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            suppressWatcher = false
            emitChange(editable)
        }
    }

    // --- Group 07: Editing ---
    fun selectAll() {
        editText?.selectAll()
    }

    fun copySelection(context: Context) {
        val view = editText ?: return
        val start = view.selectionStart.coerceAtLeast(0)
        val end = view.selectionEnd.coerceAtLeast(0)
        val text = if (start != end) {
            view.text.subSequence(minOf(start, end), maxOf(start, end)).toString()
        } else {
            view.text.toString()
        }
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("EdgeNote", text))
    }

    fun pasteFromClipboard(context: Context) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
        if (!text.isNullOrEmpty()) {
            insertTextAtCursor(text)
        }
    }

    fun findMatchIndices(query: String): List<IntRange> {
        val text = editText?.text?.toString() ?: return emptyList()
        if (query.isBlank()) return emptyList()
        val matches = mutableListOf<IntRange>()
        var idx = text.indexOf(query, ignoreCase = true)
        while (idx >= 0) {
            matches.add(idx until (idx + query.length))
            idx = text.indexOf(query, startIndex = idx + query.length, ignoreCase = true)
        }
        return matches
    }

    fun focusMatch(range: IntRange) {
        val view = editText ?: return
        if (range.first >= 0 && range.last < view.text.length) {
            view.requestFocus()
            view.setSelection(range.first, range.last + 1)
        }
    }

    fun replaceOne(query: String, replacement: String, range: IntRange) {
        val view = editText ?: return
        val editable = view.text ?: return
        if (range.first < 0 || range.last >= editable.length) return
        pushUndoSnapshot(editable, range.first)
        suppressWatcher = true
        editable.replace(range.first, range.last + 1, replacement)
        view.setSelection(range.first + replacement.length)
        suppressWatcher = false
        emitChange(editable)
    }

    fun replaceAll(query: String, replacement: String): Int {
        val view = editText ?: return 0
        val editable = view.text ?: return 0
        val matches = findMatchIndices(query)
        if (matches.isEmpty()) return 0
        pushUndoSnapshot(editable, view.selectionStart)
        suppressWatcher = true
        for (range in matches.asReversed()) {
            editable.replace(range.first, range.last + 1, replacement)
        }
        suppressWatcher = false
        emitChange(editable)
        return matches.size
    }

    fun currentHtml(): String {
        val text = editText?.text ?: return ""
        return HtmlCompat.toHtml(text, HtmlCompat.TO_HTML_PARAGRAPH_LINES_CONSECUTIVE)
    }

    fun currentPlain(): String = editText?.text?.toString() ?: ""

    private fun currentLineBounds(seq: CharSequence, selStart: Int, selEnd: Int): Pair<Int, Int> {
        val min = minOf(selStart, selEnd).coerceIn(0, seq.length)
        val max = maxOf(selStart, selEnd).coerceIn(0, seq.length)
        var lineStart = min
        while (lineStart > 0 && seq[lineStart - 1] != '\n') lineStart--
        var lineEnd = max
        while (lineEnd < seq.length && seq[lineEnd] != '\n') lineEnd++
        if (lineStart == lineEnd && seq.isEmpty()) return 0 to 0
        return lineStart to lineEnd
    }

    private fun emitChange(editable: Editable) {
        val plain = editable.toString()
        val html = HtmlCompat.toHtml(editable, HtmlCompat.TO_HTML_PARAGRAPH_LINES_CONSECUTIVE)
        onContentChanged?.invoke(plain, html)
    }
}

object NoteExporter {
    fun exportTxt(context: Context, uri: Uri, title: String, content: String): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            val body = "${title.ifBlank { "Untitled Note" }}\n${"=".repeat(32)}\n\n$content"
            out.write(body.toByteArray(Charsets.UTF_8))
        } ?: error("Cannot open output stream")
    }

    fun exportPdf(context: Context, uri: Uri, title: String, content: String): Result<Unit> = runCatching {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 48
        val contentWidth = pageWidth - margin * 2

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.BLACK
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.DKGRAY
            textSize = 12f
        }

        val bodyText = content.ifBlank { " " }
        val layout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            StaticLayout.Builder.obtain(bodyText, 0, bodyText.length, bodyPaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(4f, 1.25f)
                .build()
        } else {
            @Suppress("DEPRECATION")
            StaticLayout(bodyText, bodyPaint, contentWidth, Layout.Alignment.ALIGN_NORMAL, 1.25f, 4f, false)
        }

        val usableHeight = pageHeight - margin * 2
        var currentLine = 0
        var pageNum = 1

        do {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            val page = doc.startPage(pageInfo)
            val canvas: Canvas = page.canvas
            canvas.save()
            canvas.translate(margin.toFloat(), margin.toFloat())

            var y = 0f
            if (pageNum == 1) {
                canvas.drawText(title.ifBlank { "Untitled Note" }, 0f, 20f, titlePaint)
                y = 48f
            }

            while (currentLine < layout.lineCount) {
                val lineTop = layout.getLineTop(currentLine)
                val lineBottom = layout.getLineBottom(currentLine)
                val lineH = (lineBottom - lineTop).toFloat().coerceAtLeast(16f)
                if (y + lineH > usableHeight) break
                val start = layout.getLineStart(currentLine)
                val end = layout.getLineEnd(currentLine)
                val lineStr = bodyText.substring(start, end).replace("\n", "")
                canvas.drawText(lineStr, 0f, y + lineH * 0.8f, bodyPaint)
                y += lineH
                currentLine++
            }

            canvas.restore()
            doc.finishPage(page)
            pageNum++
        } while (currentLine < layout.lineCount)

        context.contentResolver.openOutputStream(uri)?.use { out ->
            doc.writeTo(out)
        } ?: error("Cannot open output stream")
        doc.close()
    }
}
