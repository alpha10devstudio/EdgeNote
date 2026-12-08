package com.edgenote.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.edgenote.app.data.local.DailyNoteWithEntries
import com.edgenote.app.data.local.QuickNoteEntryEntity
import com.edgenote.app.data.local.RegularNoteEntity
import com.edgenote.app.data.preferences.EdgeNoteSettings
import com.edgenote.app.ui.components.ConfirmDialog
import com.edgenote.app.ui.components.DailyNoteGroupCard
import com.edgenote.app.ui.components.DateFormatUtils
import com.edgenote.app.ui.components.EdgeSearchBar
import com.edgenote.app.ui.components.RegularNoteCard
import com.edgenote.app.ui.theme.LocalEdgeNoteColors

@Composable
fun HomeScreen(
    dailyNotes: List<DailyNoteWithEntries>,
    regularNotes: List<RegularNoteEntity>,
    pinnedNotes: List<RegularNoteEntity>,
    settings: EdgeNoteSettings,
    searchQuery: String,
    selectedDailyDate: String?,
    onSearchQueryChange: (String) -> Unit,
    onSelectDailyDate: (String?) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAllNotes: () -> Unit,
    onOpenPinnedNotes: () -> Unit,
    onOpenTrash: () -> Unit,
    onCreateRegularNote: () -> Unit,
    onOpenRegularNote: (String) -> Unit,
    onOpenQuickEntry: (String) -> Unit,
    onCreateQuickEntry: () -> Unit,
    onTogglePinRegular: (String) -> Unit,
    onDuplicateRegular: (String) -> Unit,
    onMoveToTrash: (String) -> Unit,
    onTogglePinQuickEntry: (String) -> Unit,
    onDeleteQuickEntry: (String) -> Unit,
    onEnableOverlayPermission: () -> Unit,
    hasOverlayPermission: Boolean
) {
    val colors = LocalEdgeNoteColors.current
    val context = LocalContext.current
    var pendingDeleteRegular by remember { mutableStateOf<RegularNoteEntity?>(null) }
    var pendingDeleteQuick by remember { mutableStateOf<QuickNoteEntryEntity?>(null) }

    val q = searchQuery.trim().lowercase()
    val filteredDaily = remember(dailyNotes, q, selectedDailyDate) {
        dailyNotes
            .filter { selectedDailyDate == null || it.dailyNote.noteDate == selectedDailyDate }
            .map { group ->
                if (q.isEmpty()) group
                else group.copy(
                    entries = group.entries.filter {
                        it.title.lowercase().contains(q) || it.content.lowercase().contains(q)
                    }
                )
            }
            .filter { it.entries.isNotEmpty() }
    }

    val filteredRegular = remember(regularNotes, q) {
        if (q.isEmpty()) regularNotes
        else regularNotes.filter {
            it.title.lowercase().contains(q) || it.content.lowercase().contains(q)
        }
    }

    val shareNote: (RegularNoteEntity) -> Unit = { note ->
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, note.title)
            putExtra(Intent.EXTRA_TEXT, "${note.title}\n\n${note.content}")
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share note"))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "EdgeNote",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.primaryText
                        )
                        Text(
                            text = "Quick Notes. Always Within Reach.",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.secondaryText
                        )
                    }
                    Row {
                        IconButton(
                            onClick = onOpenTrash,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Trash",
                                tint = colors.secondaryText
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Settings",
                                tint = colors.primaryText
                            )
                        }
                    }
                }
            }

            // Overlay permission guidance banner when missing
            if (!hasOverlayPermission) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEnableOverlayPermission() },
                        shape = RoundedCornerShape(16.dp),
                        color = colors.floatingActionBar.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, colors.primaryAccent.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = null,
                                tint = colors.primaryAccent
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Enable Display Over Other Apps",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.primaryText
                                )
                                Text(
                                    text = "Allow overlay permission so the Floating Edge Handle works over any app.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.secondaryText
                                )
                            }
                            TextButton(onClick = onEnableOverlayPermission) {
                                Text("Allow", color = colors.primaryAccent)
                            }
                        }
                    }
                }
            }

            // Search Bar
            item {
                EdgeSearchBar(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange
                )
            }

            // Section A: Daily Quick Notes (Date-Based System)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Daily Quick Notes",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.primaryText
                    )
                    TextButton(onClick = onCreateQuickEntry) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = null,
                            tint = colors.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Quick Entry", color = colors.primaryAccent)
                    }
                }
            }

            // Date selector strip (All Dates + available calendar dates)
            if (dailyNotes.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedDailyDate == null,
                                onClick = { onSelectDailyDate(null) },
                                label = { Text("All Dates") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.floatingActionBar,
                                    selectedLabelColor = colors.icon
                                )
                            )
                        }
                        items(dailyNotes, key = { it.dailyNote.id }) { group ->
                            val date = group.dailyNote.noteDate
                            FilterChip(
                                selected = selectedDailyDate == date,
                                onClick = {
                                    onSelectDailyDate(if (selectedDailyDate == date) null else date)
                                },
                                label = { Text(DateFormatUtils.friendlyDailyLabel(date)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.floatingActionBar,
                                    selectedLabelColor = colors.icon
                                )
                            )
                        }
                    }
                }
            }

            if (filteredDaily.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = colors.primarySurface,
                        border = BorderStroke(1.dp, colors.divider)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EventNote,
                                contentDescription = null,
                                tint = colors.secondaryText,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No daily quick entries yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.primaryText
                            )
                            Text(
                                text = "Tap the Floating Edge Handle or Quick Entry to capture thoughts grouped by date.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.secondaryText
                            )
                        }
                    }
                }
            } else {
                items(filteredDaily, key = { it.dailyNote.id }) { group ->
                    DailyNoteGroupCard(
                        dailyNoteWithEntries = group,
                        onEditEntry = { onOpenQuickEntry(it.id) },
                        onTogglePinEntry = { onTogglePinQuickEntry(it.id) },
                        onDeleteEntry = { entry ->
                            if (settings.confirmBeforeDelete) pendingDeleteQuick = entry
                            else onDeleteQuickEntry(entry.id)
                        }
                    )
                }
            }

            // Section B: My Notes (Regular Independent Notes)
            if (pinnedNotes.isNotEmpty() && q.isEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Pinned Notes",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.primaryText
                        )
                        TextButton(onClick = onOpenPinnedNotes) {
                            Text("See All", color = colors.primaryAccent)
                        }
                    }
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(pinnedNotes.take(6), key = { it.id }) { note ->
                            Box(modifier = Modifier.width(240.dp)) {
                                RegularNoteCard(
                                    note = note,
                                    compact = true,
                                    isSelected = false,
                                    multiSelectMode = false,
                                    onClick = { onOpenRegularNote(note.id) },
                                    onLongClick = {},
                                    onTogglePin = { onTogglePinRegular(note.id) },
                                    onDuplicate = { onDuplicateRegular(note.id) },
                                    onShare = { shareNote(note) },
                                    onMoveToTrash = {
                                        if (settings.confirmBeforeDelete) pendingDeleteRegular = note
                                        else onMoveToTrash(note.id)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "My Notes",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.primaryText
                    )
                    TextButton(onClick = onOpenAllNotes) {
                        Text("All Notes", color = colors.primaryAccent)
                    }
                }
            }

            if (filteredRegular.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = colors.primarySurface,
                        border = BorderStroke(1.dp, colors.divider)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = null,
                                tint = colors.secondaryText,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No regular notes yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.primaryText
                            )
                            Text(
                                text = "Tap + to create a standalone note.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.secondaryText
                            )
                        }
                    }
                }
            } else {
                items(filteredRegular.take(10), key = { it.id }) { note ->
                    RegularNoteCard(
                        note = note,
                        compact = settings.compactCards,
                        isSelected = false,
                        multiSelectMode = false,
                        onClick = { onOpenRegularNote(note.id) },
                        onLongClick = {},
                        onTogglePin = { onTogglePinRegular(note.id) },
                        onDuplicate = { onDuplicateRegular(note.id) },
                        onShare = { shareNote(note) },
                        onMoveToTrash = {
                            if (settings.confirmBeforeDelete) pendingDeleteRegular = note
                            else onMoveToTrash(note.id)
                        }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = onCreateRegularNote,
            containerColor = colors.primaryAccent,
            contentColor = colors.mainBackground,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Create new note"
            )
        }
    }

    pendingDeleteRegular?.let { target ->
        ConfirmDialog(
            title = "Move note to Trash?",
            message = "\"${target.title.ifBlank { "Untitled Note" }}\" will be moved to Trash.",
            confirmLabel = "Move to Trash",
            onConfirm = {
                onMoveToTrash(target.id)
                pendingDeleteRegular = null
            },
            onDismiss = { pendingDeleteRegular = null }
        )
    }

    pendingDeleteQuick?.let { target ->
        ConfirmDialog(
            title = "Delete quick entry?",
            message = "This entry will be removed from its daily quick note document.",
            confirmLabel = "Delete",
            onConfirm = {
                onDeleteQuickEntry(target.id)
                pendingDeleteQuick = null
            },
            onDismiss = { pendingDeleteQuick = null }
        )
    }
}
