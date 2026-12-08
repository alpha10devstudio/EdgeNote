package com.edgenote.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.edgenote.app.ui.editor.BlockHeading
import com.edgenote.app.ui.editor.HighlightSwatch
import com.edgenote.app.ui.editor.ListStyleType
import com.edgenote.app.ui.editor.TEXT_COLOR_SWATCHES
import com.edgenote.app.ui.editor.TextAlignOption
import com.edgenote.app.ui.editor.VIBRANT_HIGHLIGHT_PALETTE
import com.edgenote.app.ui.theme.LocalEdgeNoteColors
import kotlin.math.roundToInt

enum class ActiveToolPopup {
    LISTS, ALIGNMENT, HEADING, TEXT_COLOR, HIGHLIGHT, LINE_SPACING
}

@Composable
fun SmartToolPopupContainer(
    anchorBounds: IntRect,
    preferAbove: Boolean,
    widthDp: Int = 240,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    val density = LocalDensity.current
    val config = LocalConfiguration.current
    val screenW = with(density) { config.screenWidthDp.dp.roundToPx() }
    val screenH = with(density) { config.screenHeightDp.dp.roundToPx() }
    val popupW = with(density) { widthDp.dp.roundToPx() }
    val marginPx = with(density) { 12.dp.roundToPx() }
    val gapPx = with(density) { 8.dp.roundToPx() }
    val estimatedH = with(density) { 290.dp.roundToPx() }

    val x = (anchorBounds.left + anchorBounds.width / 2 - popupW / 2)
        .coerceIn(marginPx, (screenW - popupW - marginPx).coerceAtLeast(marginPx))

    val y = if (preferAbove) {
        (anchorBounds.top - estimatedH - gapPx).coerceAtLeast(marginPx)
    } else {
        (anchorBounds.bottom + gapPx).coerceAtMost((screenH - estimatedH - marginPx).coerceAtLeast(marginPx))
    }

    Popup(
        offset = IntOffset(x, y),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.primarySurface,
            border = BorderStroke(1.dp, colors.divider),
            shadowElevation = 12.dp,
            modifier = Modifier.width(widthDp.dp)
        ) {
            Column(
                modifier = Modifier.padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                content = content
            )
        }
    }
}

@Composable
private fun PopupOptionRow(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.floatingActionBar else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) Color.White else colors.primaryAccent,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) Color.White else colors.primaryText,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun ListToolPopup(
    anchorBounds: IntRect,
    preferAbove: Boolean,
    activeList: ListStyleType,
    onSelect: (ListStyleType) -> Unit,
    onDismiss: () -> Unit
) {
    SmartToolPopupContainer(
        anchorBounds = anchorBounds,
        preferAbove = preferAbove,
        widthDp = 224,
        onDismiss = onDismiss
    ) {
        val options = listOf(
            Triple(ListStyleType.DISC, "Disc Bullet (•)", Icons.AutoMirrored.Rounded.FormatListBulleted),
            Triple(ListStyleType.CIRCLE, "Circle Bullet (◦)", Icons.Rounded.RadioButtonUnchecked),
            Triple(ListStyleType.SQUARE, "Square Bullet (▪)", Icons.Rounded.CheckBoxOutlineBlank),
            Triple(ListStyleType.NUMBERED, "Numbered (1, 2, 3)", Icons.Rounded.FormatListNumbered),
            Triple(ListStyleType.ALPHA, "Alphabetical (a, b, c)", Icons.Rounded.SortByAlpha),
            Triple(ListStyleType.ROMAN, "Roman (i, ii, iii)", Icons.Rounded.FormatListNumbered),
            Triple(ListStyleType.CHECKLIST, "Checklist (☐)", Icons.Rounded.CheckBox),
            Triple(ListStyleType.NESTED, "Nested List", Icons.Rounded.SubdirectoryArrowRight)
        )
        options.forEach { (style, label, icon) ->
            PopupOptionRow(
                icon = icon,
                label = label,
                selected = activeList == style,
                onClick = {
                    onSelect(style)
                    onDismiss()
                }
            )
        }
    }
}

@Composable
fun AlignmentToolPopup(
    anchorBounds: IntRect,
    preferAbove: Boolean,
    activeAlign: TextAlignOption,
    onSelect: (TextAlignOption) -> Unit,
    onDismiss: () -> Unit
) {
    SmartToolPopupContainer(
        anchorBounds = anchorBounds,
        preferAbove = preferAbove,
        widthDp = 196,
        onDismiss = onDismiss
    ) {
        PopupOptionRow(Icons.AutoMirrored.Rounded.FormatAlignLeft, "Align Left", activeAlign == TextAlignOption.LEFT) {
            onSelect(TextAlignOption.LEFT); onDismiss()
        }
        PopupOptionRow(Icons.Rounded.FormatAlignCenter, "Center", activeAlign == TextAlignOption.CENTER) {
            onSelect(TextAlignOption.CENTER); onDismiss()
        }
        PopupOptionRow(Icons.AutoMirrored.Rounded.FormatAlignRight, "Align Right", activeAlign == TextAlignOption.RIGHT) {
            onSelect(TextAlignOption.RIGHT); onDismiss()
        }
        PopupOptionRow(Icons.Rounded.FormatAlignJustify, "Justify", activeAlign == TextAlignOption.JUSTIFY) {
            onSelect(TextAlignOption.JUSTIFY); onDismiss()
        }
    }
}

@Composable
fun HeadingToolPopup(
    anchorBounds: IntRect,
    preferAbove: Boolean,
    activeHeading: BlockHeading,
    onSelect: (BlockHeading) -> Unit,
    onDismiss: () -> Unit
) {
    SmartToolPopupContainer(
        anchorBounds = anchorBounds,
        preferAbove = preferAbove,
        widthDp = 196,
        onDismiss = onDismiss
    ) {
        val items = listOf(
            Triple(BlockHeading.TITLE, "Title", Icons.Rounded.Title),
            Triple(BlockHeading.H1, "Heading 1", Icons.Rounded.FormatSize),
            Triple(BlockHeading.H2, "Heading 2", Icons.Rounded.FormatSize),
            Triple(BlockHeading.H3, "Heading 3", Icons.Rounded.FormatSize),
            Triple(BlockHeading.H4, "Heading 4", Icons.Rounded.FormatSize),
            Triple(BlockHeading.NORMAL, "Normal Text", Icons.Rounded.Notes),
            Triple(BlockHeading.QUOTE, "Quote Block", Icons.Rounded.FormatQuote)
        )
        items.forEach { (h, label, icon) ->
            PopupOptionRow(icon, label, activeHeading == h) {
                onSelect(h); onDismiss()
            }
        }
    }
}

@Composable
fun TextColorToolPopup(
    anchorBounds: IntRect,
    preferAbove: Boolean,
    activeColor: Int?,
    onSelect: (Int?) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    var showCustom by remember { mutableStateOf(false) }
    val initColor = activeColor?.let { Color(it) } ?: colors.primaryAccent
    var r by remember { mutableFloatStateOf(initColor.red) }
    var g by remember { mutableFloatStateOf(initColor.green) }
    var b by remember { mutableFloatStateOf(initColor.blue) }

    SmartToolPopupContainer(
        anchorBounds = anchorBounds,
        preferAbove = preferAbove,
        widthDp = 248,
        onDismiss = onDismiss
    ) {
        Text(
            "Text Color",
            style = MaterialTheme.typography.labelMedium,
            color = colors.secondaryText,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
        )
        TEXT_COLOR_SWATCHES.chunked(5).forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { (label, cInt) ->
                    val swatchColor = cInt?.let { Color(it) } ?: colors.primaryText
                    val isSelected = activeColor == cInt
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) colors.primaryAccent else colors.divider,
                                shape = CircleShape
                            )
                            .clickable {
                                onSelect(cInt)
                                onDismiss()
                            }
                    ) {
                        if (isSelected) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = label,
                                tint = if (swatchColor.red * 0.299f + swatchColor.green * 0.587f + swatchColor.blue * 0.114f > 0.6f) Color.Black else Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(vertical = 6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { showCustom = !showCustom }
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Custom RGB Color", style = MaterialTheme.typography.labelMedium, color = colors.primaryAccent)
            Icon(
                if (showCustom) Icons.Rounded.ExpandLess else Icons.Rounded.Palette,
                contentDescription = null,
                tint = colors.primaryAccent,
                modifier = Modifier.size(16.dp)
            )
        }

        if (showCustom) {
            val customColor = Color(r, g, b, 1f)
            Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(customColor)
                            .border(1.dp, colors.divider, CircleShape)
                    )
                    Text("R", style = MaterialTheme.typography.labelMedium, color = colors.secondaryText)
                    Slider(value = r, onValueChange = { r = it }, modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Spacer(Modifier.width(28.dp))
                    Text("G", style = MaterialTheme.typography.labelMedium, color = colors.secondaryText)
                    Slider(value = g, onValueChange = { g = it }, modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Spacer(Modifier.width(28.dp))
                    Text("B", style = MaterialTheme.typography.labelMedium, color = colors.secondaryText)
                    Slider(value = b, onValueChange = { b = it }, modifier = Modifier.weight(1f))
                }
                Button(
                    onClick = {
                        onSelect(customColor.toArgb())
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent, contentColor = colors.mainBackground),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Apply Color", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun HighlightColorToolPopup(
    anchorBounds: IntRect,
    preferAbove: Boolean,
    activeHighlight: Int?,
    onSelect: (HighlightSwatch) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    SmartToolPopupContainer(
        anchorBounds = anchorBounds,
        preferAbove = preferAbove,
        widthDp = 248,
        onDismiss = onDismiss
    ) {
        Text(
            "Highlight Color",
            style = MaterialTheme.typography.labelMedium,
            color = colors.secondaryText,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
        )
        VIBRANT_HIGHLIGHT_PALETTE.chunked(5).forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { swatch ->
                    val isSelected = activeHighlight == swatch.bgColor
                    val bg = swatch.bgColor?.let { Color(it) } ?: colors.secondarySurface
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(bg)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) colors.primaryAccent else colors.divider,
                                shape = CircleShape
                            )
                            .clickable {
                                onSelect(swatch)
                                onDismiss()
                            }
                    ) {
                        if (swatch.bgColor == null) {
                            Icon(Icons.Rounded.Block, contentDescription = "No Highlight", tint = colors.secondaryText, modifier = Modifier.size(16.dp))
                        } else if (isSelected) {
                            Icon(Icons.Rounded.Check, contentDescription = swatch.label, tint = Color(0xFF101318), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LineSpacingToolPopup(
    anchorBounds: IntRect,
    preferAbove: Boolean,
    currentSpacing: Float,
    onSelect: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    var customVal by remember(currentSpacing) { mutableFloatStateOf(currentSpacing) }

    SmartToolPopupContainer(
        anchorBounds = anchorBounds,
        preferAbove = preferAbove,
        widthDp = 220,
        onDismiss = onDismiss
    ) {
        val presets = listOf(
            "Compact (1.15x)" to 1.15f,
            "Normal (1.50x)" to 1.50f,
            "Relaxed (1.85x)" to 1.85f
        )
        presets.forEach { (label, valF) ->
            PopupOptionRow(
                icon = Icons.Rounded.FormatLineSpacing,
                label = label,
                selected = kotlin.math.abs(currentSpacing - valF) < 0.05f,
                onClick = {
                    onSelect(valF)
                    onDismiss()
                }
            )
        }
        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(vertical = 4.dp))
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Custom", style = MaterialTheme.typography.labelMedium, color = colors.secondaryText)
                Text("${String.format(java.util.Locale.US, "%.2f", customVal)}x", style = MaterialTheme.typography.labelMedium, color = colors.primaryAccent)
            }
            Slider(
                value = customVal,
                valueRange = 1.0f..2.4f,
                onValueChange = {
                    customVal = it
                    onSelect(it)
                }
            )
        }
    }
}
