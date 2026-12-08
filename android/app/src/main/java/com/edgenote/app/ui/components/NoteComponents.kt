package com.edgenote.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.edgenote.app.data.local.DailyNoteWithEntries
import com.edgenote.app.data.local.QuickNoteEntryEntity
import com.edgenote.app.data.local.RegularNoteEntity
import com.edgenote.app.data.preferences.SortOption
import com.edgenote.app.ui.theme.LocalEdgeNoteColors
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

object DateFormatUtils {
    private val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
    private val dateTimeFormat = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
    private val fullDateFormat = SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault())

    fun formatTime(millis: Long): String = timeFormat.format(Date(millis))
    fun formatShortDateTime(millis: Long): String = dateTimeFormat.format(Date(millis))
    fun formatFullDateTime(millis: Long): String = fullDateFormat.format(Date(millis))

    fun friendlyDailyLabel(isoDate: String): String {
        val today = LocalDate.now()
        val yesterday = today.minusDays(1)
        return when (isoDate) {
            today.toString() -> "Today"
            yesterday.toString() -> "Yesterday"
            else -> runCatching {
                LocalDate.parse(isoDate).format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy"))
            }.getOrDefault(isoDate)
        }
    }

    fun recentGroupLabel(millis: Long): String {
        val noteDate = java.time.Instant.ofEpochMilli(millis)
            .atZone(java.time.ZoneId.systemDefault())
            .toLocalDate()
        val today = LocalDate.now()
        return when {
            noteDate == today -> "Today"
            noteDate == today.minusDays(1) -> "Yesterday"
            noteDate.isAfter(today.minusDays(7)) -> "Earlier This Week"
            else -> "Older"
        }
    }
}

val NOTE_COLOR_OPTIONS: List<Pair<String, Long>> = listOf(
    "Default" to 0L,
    "Indigo" to 0xFF27365F,
    "Slate Blue" to 0xFF1E3A5F,
    "Emerald" to 0xFF1B3B2F,
    "Amber" to 0xFF3E301B,
    "Rose" to 0xFF3D222B,
    "Violet" to 0xFF2E2447
)

fun applySort(notes: List<RegularNoteEntity>, sortOption: SortOption): List<RegularNoteEntity> {
    return when (sortOption) {
        SortOption.RECENTLY_EDITED -> notes.sortedByDescending { it.updatedAt }
        SortOption.RECENTLY_CREATED -> notes.sortedByDescending { it.createdAt }
        SortOption.OLDEST_FIRST -> notes.sortedBy { it.createdAt }
        SortOption.ALPHA_ASC -> notes.sortedBy { it.title.lowercase() }
        SortOption.ALPHA_DESC -> notes.sortedByDescending { it.title.lowercase() }
    }
}

@Composable
fun EdgeSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String = "Search notes and daily entries...",
    modifier: Modifier = Modifier
) {
    val colors = LocalEdgeNoteColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colors.primarySurface,
        border = BorderStroke(1.dp, colors.divider)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search",
                tint = colors.secondaryText,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                androidx.compose.foundation.text.BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.primaryAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    decorationBox = { inner ->
                        if (query.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        inner()
                    }
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = colors.secondaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RegularNoteCard(
    note: RegularNoteEntity,
    compact: Boolean,
    isSelected: Boolean,
    multiSelectMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onTogglePin: () -> Unit,
    onDuplicate: () -> Unit,
    onShare: () -> Unit,
    onMoveToTrash: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalEdgeNoteColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    val cardBg = when {
        isSelected -> colors.floatingActionBar.copy(alpha = 0.45f)
        note.color != 0L && colors.isDark -> Color(note.color)
        else -> colors.primarySurface
    }
    val borderColor = if (isSelected) colors.primaryAccent else colors.divider

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(if (compact) 12.dp else 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (multiSelectMode) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onClick() },
                        colors = CheckboxDefaults.colors(checkedColor = colors.primaryAccent)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = note.title.ifBlank { "Untitled Note" },
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (note.isFavorite) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "Favorite",
                        tint = Color(0xFFFCD34D),
                        modifier = Modifier
                            .size(16.dp)
                            .padding(end = 2.dp)
                    )
                }
                if (note.isPinned) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "Pinned",
                        tint = colors.primaryAccent,
                        modifier = Modifier
                            .size(16.dp)
                            .padding(end = 2.dp)
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Note options",
                            tint = colors.secondaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = colors.secondarySurface
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit", color = colors.primaryText) },
                            leadingIcon = { Icon(Icons.Rounded.Edit, null, tint = colors.primaryText) },
                            onClick = { menuExpanded = false; onClick() }
                        )
                        DropdownMenuItem(
                            text = { Text(if (note.isPinned) "Unpin" else "Pin", color = colors.primaryText) },
                            leadingIcon = { Icon(Icons.Rounded.PushPin, null, tint = colors.primaryAccent) },
                            onClick = { menuExpanded = false; onTogglePin() }
                        )
                        DropdownMenuItem(
                            text = { Text("Duplicate", color = colors.primaryText) },
                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, tint = colors.primaryText) },
                            onClick = { menuExpanded = false; onDuplicate() }
                        )
                        DropdownMenuItem(
                            text = { Text("Share", color = colors.primaryText) },
                            leadingIcon = { Icon(Icons.Rounded.Share, null, tint = colors.primaryText) },
                            onClick = { menuExpanded = false; onShare() }
                        )
                        DropdownMenuItem(
                            text = { Text("Move to Trash", color = colors.error) },
                            leadingIcon = { OpenTrashBinIcon(tint = colors.error, modifier = Modifier.size(20.dp)) },
                            onClick = { menuExpanded = false; onMoveToTrash() }
                        )
                    }
                }
            }

            if (note.content.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = note.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondaryText,
                    maxLines = if (compact) 2 else 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (note.color != 0L) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(note.color))
                            .border(1.dp, colors.divider, CircleShape)
                    )
                }
                Text(
                    text = DateFormatUtils.formatShortDateTime(note.updatedAt),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.secondaryText
                )
            }
        }
    }
}

@Composable
fun DailyNoteGroupCard(
    dailyNoteWithEntries: DailyNoteWithEntries,
    onEditEntry: (QuickNoteEntryEntity) -> Unit,
    onTogglePinEntry: (QuickNoteEntryEntity) -> Unit,
    onDeleteEntry: (QuickNoteEntryEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalEdgeNoteColors.current
    val sortedEntries = remember(dailyNoteWithEntries.entries) {
        dailyNoteWithEntries.entries.sortedByDescending { it.createdAt }
    }
    if (sortedEntries.isEmpty()) return

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.primarySurface,
        border = BorderStroke(1.dp, colors.divider)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        tint = colors.primaryAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = DateFormatUtils.friendlyDailyLabel(dailyNoteWithEntries.dailyNote.noteDate),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.primaryText
                    )
                }
                Text(
                    text = "${sortedEntries.size} ${if (sortedEntries.size == 1) "entry" else "entries"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.secondaryText
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = colors.divider, thickness = 1.dp)

            sortedEntries.forEachIndexed { index, entry ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEditEntry(entry) }
                        .padding(vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            if (entry.title.isNotBlank() && entry.title != "Untitled Note") {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = entry.content.ifBlank { "(Empty entry)" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (entry.title.isNotBlank() && entry.title != "Untitled Note") colors.secondaryText else colors.primaryText,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = DateFormatUtils.formatTime(entry.updatedAt),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.secondaryText
                            )
                        }
                        IconButton(
                            onClick = { onTogglePinEntry(entry) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = if (entry.isPinned) "Unpin entry" else "Pin entry",
                                tint = if (entry.isPinned) colors.primaryAccent else colors.secondaryText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { onDeleteEntry(entry) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete entry",
                                tint = colors.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                if (index < sortedEntries.lastIndex) {
                    HorizontalDivider(color = colors.divider.copy(alpha = 0.6f), thickness = 1.dp)
                }
            }
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "Delete",
    isDestructive: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.primarySurface,
        titleContentColor = colors.primaryText,
        textContentColor = colors.secondaryText,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDestructive) colors.error else colors.primaryAccent,
                    contentColor = if (isDestructive) Color.White else colors.mainBackground
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.secondaryText)
            }
        }
    )
}

@Composable
fun NoteColorPickerDialog(
    selectedColor: Long,
    onColorSelected: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.primarySurface,
        titleContentColor = colors.primaryText,
        title = { Text("Note Accent Color") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NOTE_COLOR_OPTIONS.forEach { (label, colorVal) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onColorSelected(colorVal)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(if (colorVal == 0L) colors.secondarySurface else Color(colorVal))
                                .border(
                                    width = if (selectedColor == colorVal) 2.dp else 1.dp,
                                    color = if (selectedColor == colorVal) colors.primaryAccent else colors.divider,
                                    shape = CircleShape
                                )
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(label, color = colors.primaryText, modifier = Modifier.weight(1f))
                        if (selectedColor == colorVal) {
                            Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = colors.primaryAccent)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = colors.secondaryText)
            }
        }
    )
}
