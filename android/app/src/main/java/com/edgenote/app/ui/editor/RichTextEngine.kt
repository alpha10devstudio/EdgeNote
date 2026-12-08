package com.edgenote.app.ui.editor

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Typeface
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
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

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

enum class ListStyleType(val label: String) {
    NONE("None"),
    DISC("Disc Bullet (•)"),
    CIRCLE("Circle Bullet (◦)"),
    SQUARE("Square Bullet (▪)"),
    NUMBERED("Numbered (1, 2, 3)"),
    ALPHA("Alphabetical (a, b, c)"),
    ROMAN("Roman (i, ii, iii)"),
    CHECKLIST("Checklist (☐)"),
    NESTED("Nested List")
}

enum class TextAlignOption(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right"),
    JUSTIFY("Justify")
}

enum class ImageAlign {
    LEFT, CENTER, RIGHT
}

data class HighlightSwatch(
    val label: String,
    val bgColor: Int?,
    val contrastTextColor: Int?
)

val VIBRANT_HIGHLIGHT_PALETTE = listOf(
    HighlightSwatch("None", null, null),
    HighlightSwatch("Yellow", 0xFFFEF08A.toInt(), 0xFF101318.toInt()),
    HighlightSwatch("Orange", 0xFFFED7AA.toInt(), 0xFF101318.toInt()),
    HighlightSwatch("Pink", 0xFFFBCFE8.toInt(), 0xFF101318.toInt()),
    HighlightSwatch("Red", 0xFFFECACA.toInt(), 0xFF101318.toInt()),
    HighlightSwatch("Green", 0xFFBBF7D0.toInt(), 0xFF101318.toInt()),
    HighlightSwatch("Blue", 0xFFBFDBFE.toInt(), 0xFF101318.toInt()),
    HighlightSwatch("Purple", 0xFFDDD6FE.toInt(), 0xFF101318.toInt()),
    HighlightSwatch("Cyan", 0xFFA5F3FC.toInt(), 0xFF101318.toInt())
)

val TEXT_COLOR_SWATCHES = listOf(
    "Default" to null,
    "Lavender" to 0xFFA5B4FC.toInt(),
    "Sky" to 0xFF7DD3FC.toInt(),
    "Mint" to 0xFF6EE7B7.toInt(),
    "Amber" to 0xFFFCD34D.toInt(),
    "Coral" to 0xFFEF5350.toInt(),
    "Rose" to 0xFFF472B6.toInt(),
    "Slate" to 0xFFCBD5E1.toInt(),
    "Ink" to 0xFF101318.toInt()
)

data class EditorFormatState(
    val activeInline: Set<InlineFormat> = emptySet(),
    val mixedInline: Set<InlineFormat> = emptySet(),
    val activeTextColor: Int? = null,
    val activeHighlightColor: Int? = null,
    val activeHeading: BlockHeading = BlockHeading.NORMAL,
    val activeListStyle: ListStyleType = ListStyleType.NONE,
    val activeAlignment: TextAlignOption = TextAlignOption.LEFT,
    val lineSpacing: Float = 1.5f,
    val paraSpacingPx: Int = 10,
    val activeFontSizeScale: Float? = null,
    val activeFontFamily: String? = null
)

sealed interface NoteBlock {
    val id: String

    data class TextBlock(
        override val id: String = UUID.randomUUID().toString(),
        val html: String = "",
        val plain: String = ""
    ) : NoteBlock

    data class TableBlock(
        override val id: String = UUID.randomUUID().toString(),
        val rows: List<List<String>>
    ) : NoteBlock

    data class ImageBlock(
        override val id: String = UUID.randomUUID().toString(),
        val uri: String,
        val widthFraction: Float = 0.85f,
        val aspectRatio: Float = 1.33f,
        val alignment: ImageAlign = ImageAlign.CENTER
    ) : NoteBlock
}

object RichBlockDocument {
    private val TABLE_REGEX = Regex(
        """<table\b[^>]*data-edge-table=["']1["'][^>]*>(.*?)</table>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )
    private val FIGURE_REGEX = Regex(
        """<figure\b[^>]*data-edge-img=["']1["'][^>]*>.*?</figure>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )
    private val BLOCK_TOKEN_REGEX = Regex(
        """(<table\b[^>]*data-edge-table=["']1["'][^>]*>.*?</table>|<figure\b[^>]*data-edge-img=["']1["'][^>]*>.*?</figure>)""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )
    private val TR_REGEX = Regex("""<tr\b[^>]*>(.*?)</tr>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val CELL_REGEX = Regex("""<t[hd]\b[^>]*>(.*?)</t[hd]>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))

    private fun extractAttr(tag: String, name: String): String? {
        val r = Regex("""$name=["']([^"']*)["']""", RegexOption.IGNORE_CASE)
        return r.find(tag)?.groupValues?.getOrNull(1)
    }

    private fun escapeHtmlAttr(s: String): String =
        s.replace("&", "&amp;")
            .replace("\"", "&quot;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")

    private fun unescapeHtmlText(s: String): String =
        HtmlCompat.fromHtml(s, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trimEnd('\n')

    fun parse(html: String, plainFallback: String): List<NoteBlock> {
        if (html.isBlank()) {
            return listOf(NoteBlock.TextBlock(html = "", plain = plainFallback))
        }
        val blocks = mutableListOf<NoteBlock>()
        var lastIndex = 0
        for (match in BLOCK_TOKEN_REGEX.findAll(html)) {
            if (match.range.first > lastIndex) {
                val segment = html.substring(lastIndex, match.range.first)
                val cleanText = HtmlCompat.fromHtml(segment, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim()
                if (cleanText.isNotEmpty() || blocks.isEmpty()) {
                    blocks.add(NoteBlock.TextBlock(html = segment, plain = cleanText))
                }
            }
            val token = match.value
            if (token.startsWith("<table", ignoreCase = true)) {
                val rows = mutableListOf<List<String>>()
                for (tr in TR_REGEX.findAll(token)) {
                    val cells = CELL_REGEX.findAll(tr.groupValues[1])
                        .map { unescapeHtmlText(it.groupValues[1]) }
                        .toList()
                    if (cells.isNotEmpty()) rows.add(cells)
                }
                if (rows.isNotEmpty()) {
                    blocks.add(NoteBlock.TableBlock(rows = rows))
                }
            } else {
                val uri = extractAttr(token, "data-uri") ?: extractAttr(token, "src") ?: ""
                val w = extractAttr(token, "data-w")?.toFloatOrNull()?.coerceIn(0.3f, 1.0f) ?: 0.85f
                val ar = extractAttr(token, "data-ar")?.toFloatOrNull()?.coerceIn(0.3f, 4.0f) ?: 1.33f
                val align = runCatching {
                    ImageAlign.valueOf(extractAttr(token, "data-align") ?: "CENTER")
                }.getOrDefault(ImageAlign.CENTER)
                if (uri.isNotBlank()) {
                    blocks.add(
                        NoteBlock.ImageBlock(
                            uri = uri,
                            widthFraction = w,
                            aspectRatio = ar,
                            alignment = align
                        )
                    )
                }
            }
            lastIndex = match.range.last + 1
        }
        if (lastIndex < html.length) {
            val tail = html.substring(lastIndex)
            val tailPlain = HtmlCompat.fromHtml(tail, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trimEnd('\n')
            blocks.add(NoteBlock.TextBlock(html = tail, plain = tailPlain))
        }
        if (blocks.isEmpty()) {
            blocks.add(NoteBlock.TextBlock(html = html, plain = plainFallback))
        } else if (blocks.last() !is NoteBlock.TextBlock) {
            blocks.add(NoteBlock.TextBlock(html = "", plain = ""))
        }
        return blocks
    }

    fun serializeHtml(blocks: List<NoteBlock>): String {
        val sb = StringBuilder()
        blocks.forEach { block ->
            when (block) {
                is NoteBlock.TextBlock -> {
                    sb.append(block.html)
                }
                is NoteBlock.TableBlock -> {
                    sb.append("""<table data-edge-table="1">""")
                    block.rows.forEachIndexed { rIdx, row ->
                        sb.append("<tr>")
                        val tag = if (rIdx == 0) "th" else "td"
                        row.forEach { cell ->
                            sb.append("<$tag>${escapeHtmlAttr(cell)}</$tag>")
                        }
                        sb.append("</tr>")
                    }
                    sb.append("</table>")
                }
                is NoteBlock.ImageBlock -> {
                    val widthPct = (block.widthFraction.coerceIn(0.3f, 1.0f) * 100).toInt()
                    val cssAlign = when (block.alignment) {
                        ImageAlign.LEFT -> "margin-right:auto;"
                        ImageAlign.CENTER -> "margin-left:auto;margin-right:auto;"
                        ImageAlign.RIGHT -> "margin-left:auto;"
                    }
                    sb.append(
                        """<figure data-edge-img="1" data-uri="${escapeHtmlAttr(block.uri)}" data-w="${block.widthFraction}" data-ar="${block.aspectRatio}" data-align="${block.alignment.name}" style="width:${widthPct}%;${cssAlign}"><img src="${escapeHtmlAttr(block.uri)}" style="width:100%;height:auto;" /></figure>"""
                    )
                }
            }
        }
        return sb.toString()
    }

    fun serializePlain(blocks: List<NoteBlock>): String {
        return blocks.mapNotNull { block ->
            when (block) {
                is NoteBlock.TextBlock -> block.plain.takeIf { it.isNotBlank() }
                is NoteBlock.TableBlock -> block.rows.joinToString("\n") { it.joinToString(" | ") }.takeIf { it.isNotBlank() }
                is NoteBlock.ImageBlock -> "[Image]"
            }
        }.joinToString("\n\n")
    }

    fun copyImageToAppStorage(context: Context, uri: Uri): Pair<String, Float>? = runCatching {
        val dir = File(context.filesDir, "images").apply { if (!exists()) mkdirs() }
        val outFile = File(dir, "img_${UUID.randomUUID()}.jpg")
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        val rawW = opts.outWidth.coerceAtLeast(1)
        val rawH = opts.outHeight.coerceAtLeast(1)
        val aspectRatio = (rawW.toFloat() / rawH.toFloat()).coerceIn(0.35f, 3.5f)

        val maxDim = 1600
        var sampleSize = 1
        while (rawW / sampleSize > maxDim || rawH / sampleSize > maxDim) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return@runCatching null

        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 88, fos)
        }
        bitmap.recycle()
        Uri.fromFile(outFile).toString() to aspectRatio
    }.getOrNull()

    fun loadBitmap(context: Context, uriString: String): Bitmap? = runCatching {
        val uri = Uri.parse(uriString)
        if (uri.scheme == "file" && uri.path != null) {
            BitmapFactory.decodeFile(uri.path)
        } else {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        }
    }.getOrNull()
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
    var formatState = EditorFormatState()
        private set

    // Pending cursor-collapsed inline overrides (applied only when typing forward)
    private val pendingInlineOverrides = mutableMapOf<InlineFormat, Boolean>()
    private var pendingTextColor: Int? = null
    private var clearPendingTextColor = false
    private var pendingHighlightSwatch: HighlightSwatch? = null
    private var clearPendingHighlight = false
    private var pendingFontSizeScale: Float? = null
    private var pendingFontFamily: String? = null
    private var lastCursorAnchor: Int = -1

    private val undoStack = mutableListOf<RichSnapshot>()
    private val redoStack = mutableListOf<RichSnapshot>()
    private var suppressWatcher = false

    var onContentChanged: ((plain: String, html: String) -> Unit)? = null
    var onFormatStateChanged: ((EditorFormatState) -> Unit)? = null

    fun attach(view: EditText, initialHtml: String, initialPlain: String) {
        editText = view
        suppressWatcher = true
        val spanned = if (initialHtml.isNotBlank()) {
            HtmlCompat.fromHtml(initialHtml, HtmlCompat.FROM_HTML_MODE_COMPACT)
        } else {
            SpannableStringBuilder(initialPlain)
        }
        view.setText(spanned)
        view.setLineSpacing(formatState.paraSpacingPx.toFloat(), formatState.lineSpacing)
        suppressWatcher = false

        if (view is RichEditText) {
            view.onSelectionChangedListener = { selStart, selEnd ->
                handleSelectionMoved(selStart, selEnd)
            }
        }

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
                    applyCursorFormattingToInsertedRange(s, insertStart, insertStart + insertCount)
                }
                emitChange(s)
                refreshFormatState()
            }
        })
        refreshFormatState()
    }

    private fun handleSelectionMoved(selStart: Int, selEnd: Int) {
        if (suppressWatcher) return
        if (selStart != selEnd || selStart != lastCursorAnchor) {
            // Selection changed position: clear cursor-only forward overrides so ribbon reflects actual text at new cursor
            pendingInlineOverrides.clear()
            pendingTextColor = null
            clearPendingTextColor = false
            pendingHighlightSwatch = null
            clearPendingHighlight = false
            pendingFontSizeScale = null
            pendingFontFamily = null
            lastCursorAnchor = selStart
        }
        refreshFormatState()
    }

    private fun applyCursorFormattingToInsertedRange(editable: Editable, start: Int, end: Int) {
        suppressWatcher = true
        val activeAtCursor = formatState.activeInline

        // First strip any auto-extended spans that Android EditText extends past span boundaries if overridden OFF
        pendingInlineOverrides.forEach { (fmt, enabled) ->
            if (!enabled) {
                when (fmt) {
                    InlineFormat.BOLD -> splitRemoveStyleSpan(editable, start, end, Typeface.BOLD)
                    InlineFormat.ITALIC -> splitRemoveStyleSpan(editable, start, end, Typeface.ITALIC)
                    InlineFormat.UNDERLINE -> splitRemoveClassSpan(editable, start, end, UnderlineSpan::class.java)
                    InlineFormat.STRIKETHROUGH -> splitRemoveClassSpan(editable, start, end, StrikethroughSpan::class.java)
                    InlineFormat.SUPERSCRIPT -> splitRemoveClassSpan(editable, start, end, SuperscriptSpan::class.java)
                    InlineFormat.SUBSCRIPT -> splitRemoveClassSpan(editable, start, end, SubscriptSpan::class.java)
                }
            }
        }

        activeAtCursor.forEach { style ->
            when (style) {
                InlineFormat.BOLD -> if (editable.getSpans(start, end, StyleSpan::class.java).none { it.style == Typeface.BOLD }) {
                    editable.setSpan(StyleSpan(Typeface.BOLD), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                InlineFormat.ITALIC -> if (editable.getSpans(start, end, StyleSpan::class.java).none { it.style == Typeface.ITALIC }) {
                    editable.setSpan(StyleSpan(Typeface.ITALIC), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                InlineFormat.UNDERLINE -> if (editable.getSpans(start, end, UnderlineSpan::class.java).isEmpty()) {
                    editable.setSpan(UnderlineSpan(), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                InlineFormat.STRIKETHROUGH -> if (editable.getSpans(start, end, StrikethroughSpan::class.java).isEmpty()) {
                    editable.setSpan(StrikethroughSpan(), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                InlineFormat.SUPERSCRIPT -> if (editable.getSpans(start, end, SuperscriptSpan::class.java).isEmpty()) {
                    editable.setSpan(SuperscriptSpan(), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                InlineFormat.SUBSCRIPT -> if (editable.getSpans(start, end, SubscriptSpan::class.java).isEmpty()) {
                    editable.setSpan(SubscriptSpan(), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }

        if (clearPendingTextColor) {
            splitRemoveClassSpan(editable, start, end, ForegroundColorSpan::class.java)
        } else {
            val fg = pendingTextColor ?: formatState.activeTextColor
            if (fg != null && editable.getSpans(start, end, ForegroundColorSpan::class.java).isEmpty()) {
                editable.setSpan(ForegroundColorSpan(fg), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }

        if (clearPendingHighlight) {
            splitRemoveClassSpan(editable, start, end, BackgroundColorSpan::class.java)
            removeContrastInkIfPresent(editable, start, end)
        } else {
            val hl = pendingHighlightSwatch
            if (hl != null && hl.bgColor != null) {
                editable.setSpan(BackgroundColorSpan(hl.bgColor), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                hl.contrastTextColor?.let { ink ->
                    editable.setSpan(ForegroundColorSpan(ink), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }

        (pendingFontSizeScale ?: formatState.activeFontSizeScale)?.let {
            editable.setSpan(RelativeSizeSpan(it), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        (pendingFontFamily ?: formatState.activeFontFamily)?.let {
            editable.setSpan(TypefaceSpan(it), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        suppressWatcher = false
    }

    fun refreshFormatState() {
        val view = editText ?: return
        val editable = view.text ?: return
        val rawStart = view.selectionStart.coerceIn(0, editable.length)
        val rawEnd = view.selectionEnd.coerceIn(0, editable.length)
        val start = minOf(rawStart, rawEnd)
        val end = maxOf(rawStart, rawEnd)

        val activeInline = mutableSetOf<InlineFormat>()
        val mixedInline = mutableSetOf<InlineFormat>()

        if (start == end) {
            val probeStart = (start - 1).coerceAtLeast(0)
            val probeEnd = start
            if (probeEnd > probeStart) {
                if (hasStyleSpan(editable, probeStart, probeEnd, Typeface.BOLD)) activeInline += InlineFormat.BOLD
                if (hasStyleSpan(editable, probeStart, probeEnd, Typeface.ITALIC)) activeInline += InlineFormat.ITALIC
                if (editable.getSpans(probeStart, probeEnd, UnderlineSpan::class.java).isNotEmpty()) activeInline += InlineFormat.UNDERLINE
                if (editable.getSpans(probeStart, probeEnd, StrikethroughSpan::class.java).isNotEmpty()) activeInline += InlineFormat.STRIKETHROUGH
                if (editable.getSpans(probeStart, probeEnd, SuperscriptSpan::class.java).isNotEmpty()) activeInline += InlineFormat.SUPERSCRIPT
                if (editable.getSpans(probeStart, probeEnd, SubscriptSpan::class.java).isNotEmpty()) activeInline += InlineFormat.SUBSCRIPT
            }
            pendingInlineOverrides.forEach { (fmt, enabled) ->
                if (enabled) activeInline += fmt else activeInline -= fmt
            }
        } else {
            InlineFormat.entries.forEach { fmt ->
                val coverage = measureInlineCoverage(editable, start, end, fmt)
                if (coverage == Coverage.FULL) activeInline += fmt
                else if (coverage == Coverage.PARTIAL) mixedInline += fmt
            }
        }

        val probeS = if (start == end) (start - 1).coerceAtLeast(0) else start
        val probeE = if (start == end) start else end

        val detectedTextColor = if (clearPendingTextColor) null
        else pendingTextColor ?: if (probeE > probeS) {
            editable.getSpans(probeS, probeE, ForegroundColorSpan::class.java)
                .lastOrNull { it.foregroundColor != 0xFF101318.toInt() }?.foregroundColor
        } else null

        val detectedHighlight = if (clearPendingHighlight) null
        else pendingHighlightSwatch?.bgColor ?: if (probeE > probeS) {
            editable.getSpans(probeS, probeE, BackgroundColorSpan::class.java).lastOrNull()?.backgroundColor
        } else null

        val (lineStart, lineEnd) = currentLineBounds(editable, rawStart, rawEnd)
        val lineText = if (lineEnd > lineStart) editable.subSequence(lineStart, lineEnd).toString() else ""

        val detectedHeading = when {
            editable.getSpans(lineStart, lineEnd, QuoteSpan::class.java).isNotEmpty() -> BlockHeading.QUOTE
            else -> {
                val rel = editable.getSpans(lineStart, lineEnd, RelativeSizeSpan::class.java).lastOrNull()?.sizeChange
                when {
                    rel == null -> BlockHeading.NORMAL
                    rel >= 1.50f -> BlockHeading.TITLE
                    rel >= 1.35f -> BlockHeading.H1
                    rel >= 1.20f -> BlockHeading.H2
                    rel >= 1.12f -> BlockHeading.H3
                    rel >= 1.04f -> BlockHeading.H4
                    else -> BlockHeading.NORMAL
                }
            }
        }

        val detectedList = when {
            editable.getSpans(lineStart, lineEnd, BulletSpan::class.java).isNotEmpty() || lineText.startsWith("• ") -> ListStyleType.DISC
            lineText.startsWith("◦ ") -> ListStyleType.CIRCLE
            lineText.startsWith("▪ ") -> ListStyleType.SQUARE
            lineText.startsWith("☐ ") || lineText.startsWith("☑ ") -> ListStyleType.CHECKLIST
            lineText.startsWith("    • ") || lineText.startsWith("    ◦ ") -> ListStyleType.NESTED
            Regex("^\\d+\\.\\s").containsMatchIn(lineText) -> ListStyleType.NUMBERED
            Regex("^[a-z]\\.\\s").containsMatchIn(lineText) -> ListStyleType.ALPHA
            Regex("^[ivxlcdm]+\\.\\s", RegexOption.IGNORE_CASE).containsMatchIn(lineText) -> ListStyleType.ROMAN
            else -> ListStyleType.NONE
        }

        val alignSpan = editable.getSpans(lineStart, lineEnd, AlignmentSpan::class.java).lastOrNull()?.alignment
        val detectedAlign = when (alignSpan) {
            Layout.Alignment.ALIGN_CENTER -> TextAlignOption.CENTER
            Layout.Alignment.ALIGN_OPPOSITE -> TextAlignOption.RIGHT
            else -> TextAlignOption.LEFT
        }

        formatState = formatState.copy(
            activeInline = activeInline,
            mixedInline = mixedInline,
            activeTextColor = detectedTextColor,
            activeHighlightColor = detectedHighlight,
            activeHeading = detectedHeading,
            activeListStyle = detectedList,
            activeAlignment = detectedAlign
        )
        onFormatStateChanged?.invoke(formatState)
    }

    private enum class Coverage { NONE, PARTIAL, FULL }

    private fun measureInlineCoverage(editable: Editable, start: Int, end: Int, fmt: InlineFormat): Coverage {
        if (start >= end) return Coverage.NONE
        var coveredChars = 0
        val total = end - start
        for (i in start until end) {
            val active = when (fmt) {
                InlineFormat.BOLD -> hasStyleSpan(editable, i, i + 1, Typeface.BOLD)
                InlineFormat.ITALIC -> hasStyleSpan(editable, i, i + 1, Typeface.ITALIC)
                InlineFormat.UNDERLINE -> editable.getSpans(i, i + 1, UnderlineSpan::class.java).isNotEmpty()
                InlineFormat.STRIKETHROUGH -> editable.getSpans(i, i + 1, StrikethroughSpan::class.java).isNotEmpty()
                InlineFormat.SUPERSCRIPT -> editable.getSpans(i, i + 1, SuperscriptSpan::class.java).isNotEmpty()
                InlineFormat.SUBSCRIPT -> editable.getSpans(i, i + 1, SubscriptSpan::class.java).isNotEmpty()
            }
            if (active) coveredChars++
        }
        return when (coveredChars) {
            0 -> Coverage.NONE
            total -> Coverage.FULL
            else -> Coverage.PARTIAL
        }
    }

    private fun hasStyleSpan(editable: Editable, start: Int, end: Int, style: Int): Boolean {
        return editable.getSpans(start, end, StyleSpan::class.java).any {
            it.style == style || it.style == Typeface.BOLD_ITALIC
        }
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
        refreshFormatState()
    }

    fun toggleInlineFormat(format: InlineFormat) {
        val view = editText ?: return
        val editable = view.text ?: return
        val rawStart = view.selectionStart.coerceAtLeast(0)
        val rawEnd = view.selectionEnd.coerceAtLeast(0)

        if (rawStart == rawEnd) {
            val currentlyActive = formatState.activeInline.contains(format)
            pendingInlineOverrides[format] = !currentlyActive
            lastCursorAnchor = rawStart
            refreshFormatState()
            return
        }

        val min = minOf(rawStart, rawEnd)
        val max = maxOf(rawStart, rawEnd)
        pushUndoSnapshot(editable, rawStart)
        suppressWatcher = true

        val isFullyCovered = measureInlineCoverage(editable, min, max, format) == Coverage.FULL
        when (format) {
            InlineFormat.BOLD -> {
                if (isFullyCovered) splitRemoveStyleSpan(editable, min, max, Typeface.BOLD)
                else {
                    splitRemoveStyleSpan(editable, min, max, Typeface.BOLD)
                    editable.setSpan(StyleSpan(Typeface.BOLD), min, max, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
            InlineFormat.ITALIC -> {
                if (isFullyCovered) splitRemoveStyleSpan(editable, min, max, Typeface.ITALIC)
                else {
                    splitRemoveStyleSpan(editable, min, max, Typeface.ITALIC)
                    editable.setSpan(StyleSpan(Typeface.ITALIC), min, max, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
            InlineFormat.UNDERLINE -> toggleSpanWithSplit(editable, min, max, isFullyCovered, UnderlineSpan::class.java) { UnderlineSpan() }
            InlineFormat.STRIKETHROUGH -> toggleSpanWithSplit(editable, min, max, isFullyCovered, StrikethroughSpan::class.java) { StrikethroughSpan() }
            InlineFormat.SUPERSCRIPT -> toggleSpanWithSplit(editable, min, max, isFullyCovered, SuperscriptSpan::class.java) { SuperscriptSpan() }
            InlineFormat.SUBSCRIPT -> toggleSpanWithSplit(editable, min, max, isFullyCovered, SubscriptSpan::class.java) { SubscriptSpan() }
        }

        view.setSelection(min, max)
        suppressWatcher = false
        emitChange(editable)
        refreshFormatState()
    }

    private fun splitRemoveStyleSpan(editable: Editable, start: Int, end: Int, targetStyle: Int) {
        val spans = editable.getSpans(start, end, StyleSpan::class.java)
            .filter { it.style == targetStyle || it.style == Typeface.BOLD_ITALIC }
        spans.forEach { span ->
            val sStart = editable.getSpanStart(span)
            val sEnd = editable.getSpanEnd(span)
            val sFlags = editable.getSpanFlags(span)
            val wasBoth = span.style == Typeface.BOLD_ITALIC
            editable.removeSpan(span)
            if (sStart < start) {
                editable.setSpan(StyleSpan(span.style), sStart, start, sFlags)
            }
            if (sEnd > end) {
                editable.setSpan(StyleSpan(span.style), end, sEnd, sFlags)
            }
            if (wasBoth) {
                val keepStyle = if (targetStyle == Typeface.BOLD) Typeface.ITALIC else Typeface.BOLD
                editable.setSpan(StyleSpan(keepStyle), maxOf(sStart, start), minOf(sEnd, end), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
    }

    private fun <T> splitRemoveClassSpan(editable: Editable, start: Int, end: Int, clazz: Class<T>) {
        val spans = editable.getSpans(start, end, clazz)
        spans.forEach { span ->
            val sStart = editable.getSpanStart(span)
            val sEnd = editable.getSpanEnd(span)
            val sFlags = editable.getSpanFlags(span)
            editable.removeSpan(span)
            if (sStart < start) {
                newInstanceLike(span)?.let { editable.setSpan(it, sStart, start, sFlags) }
            }
            if (sEnd > end) {
                newInstanceLike(span)?.let { editable.setSpan(it, end, sEnd, sFlags) }
            }
        }
    }

    private fun <T> toggleSpanWithSplit(
        editable: Editable,
        start: Int,
        end: Int,
        isFullyCovered: Boolean,
        clazz: Class<T>,
        factory: () -> T
    ) {
        splitRemoveClassSpan(editable, start, end, clazz)
        if (!isFullyCovered) {
            editable.setSpan(factory(), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun newInstanceLike(span: Any?): Any? = when (span) {
        is UnderlineSpan -> UnderlineSpan()
        is StrikethroughSpan -> StrikethroughSpan()
        is SuperscriptSpan -> SuperscriptSpan()
        is SubscriptSpan -> SubscriptSpan()
        is ForegroundColorSpan -> ForegroundColorSpan(span.foregroundColor)
        is BackgroundColorSpan -> BackgroundColorSpan(span.backgroundColor)
        is RelativeSizeSpan -> RelativeSizeSpan(span.sizeChange)
        is TypefaceSpan -> TypefaceSpan(span.family)
        else -> null
    }

    fun applyHeading(heading: BlockHeading) {
        val view = editText ?: return
        val editable = view.text ?: return
        val (lineStart, lineEnd) = currentLineBounds(editable, view.selectionStart, view.selectionEnd)
        pushUndoSnapshot(editable, view.selectionStart)
        suppressWatcher = true

        // Toggle off back to NORMAL if same heading is tapped again
        val target = if (formatState.activeHeading == heading && heading != BlockHeading.NORMAL) {
            BlockHeading.NORMAL
        } else {
            heading
        }

        splitRemoveClassSpan(editable, lineStart, lineEnd, RelativeSizeSpan::class.java)
        splitRemoveClassSpan(editable, lineStart, lineEnd, QuoteSpan::class.java)

        if (lineEnd > lineStart) {
            when (target) {
                BlockHeading.TITLE -> {
                    editable.setSpan(RelativeSizeSpan(1.55f), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    if (!hasStyleSpan(editable, lineStart, lineEnd, Typeface.BOLD)) {
                        editable.setSpan(StyleSpan(Typeface.BOLD), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                }
                BlockHeading.H1 -> {
                    editable.setSpan(RelativeSizeSpan(1.40f), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    if (!hasStyleSpan(editable, lineStart, lineEnd, Typeface.BOLD)) {
                        editable.setSpan(StyleSpan(Typeface.BOLD), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                }
                BlockHeading.H2 -> {
                    editable.setSpan(RelativeSizeSpan(1.25f), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    if (!hasStyleSpan(editable, lineStart, lineEnd, Typeface.BOLD)) {
                        editable.setSpan(StyleSpan(Typeface.BOLD), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                }
                BlockHeading.H3 -> {
                    editable.setSpan(RelativeSizeSpan(1.15f), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    if (!hasStyleSpan(editable, lineStart, lineEnd, Typeface.BOLD)) {
                        editable.setSpan(StyleSpan(Typeface.BOLD), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                }
                BlockHeading.H4 -> {
                    editable.setSpan(RelativeSizeSpan(1.06f), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    if (!hasStyleSpan(editable, lineStart, lineEnd, Typeface.BOLD)) {
                        editable.setSpan(StyleSpan(Typeface.BOLD), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                }
                BlockHeading.NORMAL -> {
                    splitRemoveStyleSpan(editable, lineStart, lineEnd, Typeface.BOLD)
                    splitRemoveStyleSpan(editable, lineStart, lineEnd, Typeface.ITALIC)
                }
                BlockHeading.QUOTE -> {
                    editable.setSpan(QuoteSpan(0xFFA5B4FC.toInt()), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    if (!hasStyleSpan(editable, lineStart, lineEnd, Typeface.ITALIC)) {
                        editable.setSpan(StyleSpan(Typeface.ITALIC), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                }
            }
        }
        suppressWatcher = false
        emitChange(editable)
        refreshFormatState()
    }

    fun applyTextColor(colorInt: Int?) {
        val view = editText ?: return
        val editable = view.text ?: return
        val start = view.selectionStart.coerceAtLeast(0)
        val end = view.selectionEnd.coerceAtLeast(0)
        if (start == end) {
            if (colorInt == null || formatState.activeTextColor == colorInt) {
                pendingTextColor = null
                clearPendingTextColor = true
            } else {
                pendingTextColor = colorInt
                clearPendingTextColor = false
            }
            lastCursorAnchor = start
            refreshFormatState()
            return
        }
        val min = minOf(start, end)
        val max = maxOf(start, end)
        pushUndoSnapshot(editable, start)
        suppressWatcher = true
        splitRemoveClassSpan(editable, min, max, ForegroundColorSpan::class.java)
        if (colorInt != null) {
            editable.setSpan(ForegroundColorSpan(colorInt), min, max, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        view.setSelection(min, max)
        suppressWatcher = false
        emitChange(editable)
        refreshFormatState()
    }

    fun applyHighlightSwatch(swatch: HighlightSwatch) {
        val view = editText ?: return
        val editable = view.text ?: return
        val start = view.selectionStart.coerceAtLeast(0)
        val end = view.selectionEnd.coerceAtLeast(0)

        // Toggle off if already active
        val effective = if (swatch.bgColor != null && formatState.activeHighlightColor == swatch.bgColor) {
            VIBRANT_HIGHLIGHT_PALETTE.first()
        } else {
            swatch
        }

        if (start == end) {
            if (effective.bgColor == null) {
                pendingHighlightSwatch = null
                clearPendingHighlight = true
            } else {
                pendingHighlightSwatch = effective
                clearPendingHighlight = false
            }
            lastCursorAnchor = start
            refreshFormatState()
            return
        }

        val min = minOf(start, end)
        val max = maxOf(start, end)
        pushUndoSnapshot(editable, start)
        suppressWatcher = true
        splitRemoveClassSpan(editable, min, max, BackgroundColorSpan::class.java)
        removeContrastInkIfPresent(editable, min, max)
        if (effective.bgColor != null) {
            editable.setSpan(BackgroundColorSpan(effective.bgColor), min, max, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            effective.contrastTextColor?.let { ink ->
                editable.setSpan(ForegroundColorSpan(ink), min, max, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        view.setSelection(min, max)
        suppressWatcher = false
        emitChange(editable)
        refreshFormatState()
    }

    private fun removeContrastInkIfPresent(editable: Editable, start: Int, end: Int) {
        val spans = editable.getSpans(start, end, ForegroundColorSpan::class.java)
            .filter { it.foregroundColor == 0xFF101318.toInt() }
        spans.forEach { span ->
            val sStart = editable.getSpanStart(span)
            val sEnd = editable.getSpanEnd(span)
            val sFlags = editable.getSpanFlags(span)
            editable.removeSpan(span)
            if (sStart < start) editable.setSpan(ForegroundColorSpan(span.foregroundColor), sStart, start, sFlags)
            if (sEnd > end) editable.setSpan(ForegroundColorSpan(span.foregroundColor), end, sEnd, sFlags)
        }
    }

    fun applyFontSize(scale: Float) {
        val view = editText ?: return
        val editable = view.text ?: return
        val start = view.selectionStart.coerceAtLeast(0)
        val end = view.selectionEnd.coerceAtLeast(0)
        if (start == end) {
            pendingFontSizeScale = scale
            refreshFormatState()
            return
        }
        pushUndoSnapshot(editable, start)
        suppressWatcher = true
        val min = minOf(start, end)
        val max = maxOf(start, end)
        splitRemoveClassSpan(editable, min, max, RelativeSizeSpan::class.java)
        editable.setSpan(RelativeSizeSpan(scale), min, max, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        suppressWatcher = false
        emitChange(editable)
        refreshFormatState()
    }

    fun applyFontFamily(family: String) {
        val view = editText ?: return
        val editable = view.text ?: return
        val start = view.selectionStart.coerceAtLeast(0)
        val end = view.selectionEnd.coerceAtLeast(0)
        if (start == end) {
            pendingFontFamily = family
            refreshFormatState()
            return
        }
        pushUndoSnapshot(editable, start)
        suppressWatcher = true
        val min = minOf(start, end)
        val max = maxOf(start, end)
        splitRemoveClassSpan(editable, min, max, TypefaceSpan::class.java)
        editable.setSpan(TypefaceSpan(family), min, max, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        suppressWatcher = false
        emitChange(editable)
        refreshFormatState()
    }

    fun clearFormatting() {
        val view = editText ?: return
        val editable = view.text ?: return
        val start = view.selectionStart.coerceAtLeast(0)
        val end = view.selectionEnd.coerceAtLeast(0)

        pendingInlineOverrides.clear()
        InlineFormat.entries.forEach { pendingInlineOverrides[it] = false }
        pendingTextColor = null
        clearPendingTextColor = true
        pendingHighlightSwatch = null
        clearPendingHighlight = true
        pendingFontSizeScale = null
        pendingFontFamily = null

        if (start != end) {
            val min = minOf(start, end)
            val max = maxOf(start, end)
            pushUndoSnapshot(editable, start)
            suppressWatcher = true
            splitRemoveStyleSpan(editable, min, max, Typeface.BOLD)
            splitRemoveStyleSpan(editable, min, max, Typeface.ITALIC)
            splitRemoveClassSpan(editable, min, max, UnderlineSpan::class.java)
            splitRemoveClassSpan(editable, min, max, StrikethroughSpan::class.java)
            splitRemoveClassSpan(editable, min, max, SuperscriptSpan::class.java)
            splitRemoveClassSpan(editable, min, max, SubscriptSpan::class.java)
            splitRemoveClassSpan(editable, min, max, ForegroundColorSpan::class.java)
            splitRemoveClassSpan(editable, min, max, BackgroundColorSpan::class.java)
            splitRemoveClassSpan(editable, min, max, RelativeSizeSpan::class.java)
            splitRemoveClassSpan(editable, min, max, TypefaceSpan::class.java)
            splitRemoveClassSpan(editable, min, max, QuoteSpan::class.java)
            splitRemoveClassSpan(editable, min, max, AlignmentSpan::class.java)
            splitRemoveClassSpan(editable, min, max, BulletSpan::class.java)
            splitRemoveClassSpan(editable, min, max, LeadingMarginSpan::class.java)
            view.setSelection(min, max)
            suppressWatcher = false
            emitChange(editable)
        }
        refreshFormatState()
    }

    // --- Group 04: Lists (8 Styles with Clean Toggle) ---
    fun applyListStyle(style: ListStyleType) {
        val view = editText ?: return
        val editable = view.text ?: return
        val targetStyle = if (formatState.activeListStyle == style) ListStyleType.NONE else style
        val (lineStart, lineEnd) = currentLineBounds(editable, view.selectionStart, view.selectionEnd)
        val chunk = editable.subSequence(lineStart, lineEnd).toString()
        val lines = chunk.split("\n")

        val listPrefixRegex = Regex("""^(\s*)(?:•\s|◦\s|▪\s|☐\s|☑\s|\d+\.\s|[a-z]\.\s|[ivxlcdm]+\.\s)""", RegexOption.IGNORE_CASE)

        val updated = lines.mapIndexed { idx, rawLine ->
            val clean = rawLine.replace(listPrefixRegex, "")
            when (targetStyle) {
                ListStyleType.NONE -> clean
                ListStyleType.DISC -> "• $clean"
                ListStyleType.CIRCLE -> "◦ $clean"
                ListStyleType.SQUARE -> "▪ $clean"
                ListStyleType.NUMBERED -> "${idx + 1}. $clean"
                ListStyleType.ALPHA -> "${('a' + (idx % 26))}. $clean"
                ListStyleType.ROMAN -> "${toRoman(idx + 1)}. $clean"
                ListStyleType.CHECKLIST -> "☐ $clean"
                ListStyleType.NESTED -> "    • ${clean.trimStart()}"
            }
        }.joinToString("\n")

        pushUndoSnapshot(editable, view.selectionStart)
        suppressWatcher = true
        editable.getSpans(lineStart, lineEnd, BulletSpan::class.java).forEach { editable.removeSpan(it) }
        editable.replace(lineStart, lineEnd, updated)
        suppressWatcher = false
        emitChange(editable)
        refreshFormatState()
    }

    private fun toRoman(num: Int): String {
        val pairs = listOf(
            1000 to "m", 900 to "cm", 500 to "d", 400 to "cd",
            100 to "c", 90 to "xc", 50 to "l", 40 to "xl",
            10 to "x", 9 to "ix", 5 to "v", 4 to "iv", 1 to "i"
        )
        var n = num.coerceAtLeast(1)
        val sb = StringBuilder()
        for ((v, sym) in pairs) {
            while (n >= v) {
                sb.append(sym)
                n -= v
            }
        }
        return sb.toString()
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
        refreshFormatState()
        return true
    }

    // --- Group 05: Alignment & Spacing ---
    fun applyAlignment(option: TextAlignOption) {
        val view = editText ?: return
        val editable = view.text ?: return
        val target = if (formatState.activeAlignment == option && option != TextAlignOption.LEFT) {
            TextAlignOption.LEFT
        } else option

        val (lineStart, lineEnd) = currentLineBounds(editable, view.selectionStart, view.selectionEnd)
        pushUndoSnapshot(editable, view.selectionStart)
        suppressWatcher = true
        editable.getSpans(lineStart, lineEnd, AlignmentSpan::class.java).forEach { editable.removeSpan(it) }
        val androidAlign = when (target) {
            TextAlignOption.LEFT, TextAlignOption.JUSTIFY -> Layout.Alignment.ALIGN_NORMAL
            TextAlignOption.CENTER -> Layout.Alignment.ALIGN_CENTER
            TextAlignOption.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }
        if (lineEnd > lineStart) {
            editable.setSpan(AlignmentSpan.Standard(androidAlign), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            view.justificationMode = if (target == TextAlignOption.JUSTIFY) {
                android.text.Layout.JUSTIFICATION_MODE_INTER_WORD
            } else {
                android.text.Layout.JUSTIFICATION_MODE_NONE
            }
        }
        suppressWatcher = false
        formatState = formatState.copy(activeAlignment = target)
        onFormatStateChanged?.invoke(formatState)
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
        if (nextIndent > 0 && lineEnd > lineStart) {
            editable.setSpan(LeadingMarginSpan.Standard(nextIndent), lineStart, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        suppressWatcher = false
        emitChange(editable)
    }

    fun setLineSpacing(multiplier: Float) {
        val clamped = multiplier.coerceIn(1.0f, 2.5f)
        formatState = formatState.copy(lineSpacing = clamped)
        editText?.setLineSpacing(formatState.paraSpacingPx.toFloat(), clamped)
        onFormatStateChanged?.invoke(formatState)
    }

    fun setParagraphSpacing(px: Int): Int {
        val clamped = px.coerceIn(0, 32)
        formatState = formatState.copy(paraSpacingPx = clamped)
        editText?.setLineSpacing(clamped.toFloat(), formatState.lineSpacing)
        onFormatStateChanged?.invoke(formatState)
        return clamped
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

    fun insertDateTime() {
        val stamp = SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()).format(Date())
        insertTextAtCursor(stamp)
    }

    // --- Group 07: Editing ---
    fun selectAll() {
        editText?.selectAll()
        refreshFormatState()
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
            val canvas = page.canvas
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
