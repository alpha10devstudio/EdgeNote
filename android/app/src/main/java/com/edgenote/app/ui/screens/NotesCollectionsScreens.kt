package com.edgenote.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.edgenote.app.data.local.RegularNoteEntity
import com.edgenote.app.data.preferences.EdgeNoteSettings
import com.edgenote.app.data.preferences.SortOption
import com.edgenote.app.data.preferences.ViewMode
import com.edgenote.app.ui.components.ConfirmDialog
import com.edgenote.app.ui.components.DateFormatUtils
import com.edgenote.app.ui.components.EdgeSearchBar
import com.edgenote.app.ui.components.RegularNoteCard
import com.edgenote.app.ui.components.applySort
import com.edgenote.app.ui.theme.LocalEdgeNoteColors
import com.edgenote.app.ui.viewmodel.NoteFilter

@Composable
fun AllNotesScreen(
    notes: List<RegularNoteEntity>,
    settings: EdgeNoteSettings,
    onBack: () -> Unit,
    onCreateNote: () -> Unit,
    onOpenNote: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onDuplicate: (String) -> Unit,
    onMoveToTrash: (String) -> Unit,
    onBulkMoveToTrash: (Collection<String>) -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var viewMode by remember(settings.defaultView) { mutableStateOf(settings.defaultView) }
    var sortOption by remember(settings.defaultSort) { mutableStateOf(settings.defaultSort) }
    var filter by remember { mutableStateOf(NoteFilter.ALL) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmBulkDelete by remember { mutableStateOf(false) }
    var pendingSingleDelete by remember { mutableStateOf<RegularNoteEntity?>(null) }

    val multiSelectMode = selectedIds.isNotEmpty()

    val displayed = remember(notes, query, sortOption, filter) {
        val q = query.trim().lowercase()
        val filtered = notes.filter { note ->
            val matchesQuery = q.isEmpty() || note.title.lowercase().contains(q) || note.content.lowercase().contains(q)
            val matchesFilter = when (filter) {
                NoteFilter.ALL -> true
                NoteFilter.PINNED -> note.isPinned
                NoteFilter.UNPINNED -> !note.isPinned
            }
            matchesQuery && matchesFilter
        }
        applySort(filtered, sortOption)
    }

    val shareNote: (RegularNoteEntity) -> Unit = { note ->
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, note.title)
            putExtra(Intent.EXTRA_TEXT, "${note.title}\n\n${note.content}")
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share note"))
    }

    Scaffold(
        containerColor = colors.mainBackground,
        floatingActionButton = {
            if (!multiSelectMode) {
                FloatingActionButton(
                    onClick = onCreateNote,
                    containerColor = colors.primaryAccent,
                    contentColor = colors.mainBackground,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "New note")
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { if (multiSelectMode) selectedIds = emptySet() else onBack() },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (multiSelectMode) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = if (multiSelectMode) "Cancel selection" else "Back",
                        tint = colors.primaryText
                    )
                }
                Text(
                    text = if (multiSelectMode) "${selectedIds.size} selected" else "All Notes",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.primaryText,
                    modifier = Modifier.weight(1f)
                )
                if (multiSelectMode) {
                    IconButton(
                        onClick = {
                            if (settings.confirmBeforeDelete) confirmBulkDelete = true
                            else {
                                onBulkMoveToTrash(selectedIds)
                                selectedIds = emptySet()
                            }
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete selected", tint = colors.error)
                    }
                } else {
                    IconButton(
                        onClick = { viewMode = if (viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (viewMode == ViewMode.LIST) Icons.Rounded.GridView else Icons.Rounded.ViewList,
                            contentDescription = "Toggle Grid or List View",
                            tint = colors.primaryText
                        )
                    }
                    Box {
                        IconButton(onClick = { sortMenuOpen = true }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Sort, contentDescription = "Sort notes", tint = colors.primaryText)
                        }
                        DropdownMenu(
                            expanded = sortMenuOpen,
                            onDismissRequest = { sortMenuOpen = false },
                            containerColor = colors.secondarySurface
                        ) {
                            listOf(
                                SortOption.RECENTLY_EDITED to "Recently Edited",
                                SortOption.RECENTLY_CREATED to "Recently Created",
                                SortOption.OLDEST_FIRST to "Oldest First",
                                SortOption.ALPHA_ASC to "Alphabetical A–Z",
                                SortOption.ALPHA_DESC to "Alphabetical Z–A"
                            ).forEach { (opt, label) ->
                                DropdownMenuItem(
                                    text = { Text(label, color = colors.primaryText) },
                                    trailingIcon = if (sortOption == opt) {
                                        { Icon(Icons.Rounded.Check, null, tint = colors.primaryAccent) }
                                    } else null,
                                    onClick = {
                                        sortOption = opt
                                        sortMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            EdgeSearchBar(query = query, onQueryChange = { query = it }, placeholder = "Search all notes...")
            Spacer(modifier = Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    NoteFilter.ALL to "All Notes",
                    NoteFilter.PINNED to "Pinned",
                    NoteFilter.UNPINNED to "Unpinned"
                ).forEach { (opt, label) ->
                    FilterChip(
                        selected = filter == opt,
                        onClick = { filter = opt },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.floatingActionBar,
                            selectedLabelColor = colors.icon
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (displayed.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No matching notes", style = MaterialTheme.typography.bodyLarge, color = colors.secondaryText)
                }
            } else if (viewMode == ViewMode.GRID) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(displayed, key = { it.id }) { note ->
                        val isSel = selectedIds.contains(note.id)
                        RegularNoteCard(
                            note = note,
                            compact = true,
                            isSelected = isSel,
                            multiSelectMode = multiSelectMode,
                            onClick = {
                                if (multiSelectMode) {
                                    selectedIds = if (isSel) selectedIds - note.id else selectedIds + note.id
                                } else onOpenNote(note.id)
                            },
                            onLongClick = { selectedIds = selectedIds + note.id },
                            onTogglePin = { onTogglePin(note.id) },
                            onDuplicate = { onDuplicate(note.id) },
                            onShare = { shareNote(note) },
                            onMoveToTrash = {
                                if (settings.confirmBeforeDelete) pendingSingleDelete = note
                                else onMoveToTrash(note.id)
                            }
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(displayed, key = { it.id }) { note ->
                        val isSel = selectedIds.contains(note.id)
                        RegularNoteCard(
                            note = note,
                            compact = settings.compactCards,
                            isSelected = isSel,
                            multiSelectMode = multiSelectMode,
                            onClick = {
                                if (multiSelectMode) {
                                    selectedIds = if (isSel) selectedIds - note.id else selectedIds + note.id
                                } else onOpenNote(note.id)
                            },
                            onLongClick = { selectedIds = selectedIds + note.id },
                            onTogglePin = { onTogglePin(note.id) },
                            onDuplicate = { onDuplicate(note.id) },
                            onShare = { shareNote(note) },
                            onMoveToTrash = {
                                if (settings.confirmBeforeDelete) pendingSingleDelete = note
                                else onMoveToTrash(note.id)
                            }
                        )
                    }
                }
            }
        }
    }

    if (confirmBulkDelete) {
        ConfirmDialog(
            title = "Move ${selectedIds.size} notes to Trash?",
            message = "You can restore them later from Trash.",
            confirmLabel = "Move to Trash",
            onConfirm = {
                onBulkMoveToTrash(selectedIds)
                selectedIds = emptySet()
                confirmBulkDelete = false
            },
            onDismiss = { confirmBulkDelete = false }
        )
    }

    pendingSingleDelete?.let { note ->
        ConfirmDialog(
            title = "Move note to Trash?",
            message = "\"${note.title.ifBlank { "Untitled Note" }}\" will be moved to Trash.",
            confirmLabel = "Move to Trash",
            onConfirm = {
                onMoveToTrash(note.id)
                pendingSingleDelete = null
            },
            onDismiss = { pendingSingleDelete = null }
        )
    }
}

@Composable
fun PinnedNotesScreen(
    pinnedNotes: List<RegularNoteEntity>,
    settings: EdgeNoteSettings,
    onOpenNote: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onDuplicate: (String) -> Unit,
    onMoveToTrash: (String) -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var viewMode by remember(settings.defaultView) { mutableStateOf(settings.defaultView) }
    var sortOption by remember(settings.defaultSort) { mutableStateOf(settings.defaultSort) }
    var sortOpen by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<RegularNoteEntity?>(null) }

    val filtered = remember(pinnedNotes, query, sortOption) {
        val q = query.trim().lowercase()
        applySort(
            pinnedNotes.filter {
                q.isEmpty() || it.title.lowercase().contains(q) || it.content.lowercase().contains(q)
            },
            sortOption
        )
    }

    val shareNote: (RegularNoteEntity) -> Unit = { note ->
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, note.title)
            putExtra(Intent.EXTRA_TEXT, "${note.title}\n\n${note.content}")
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share note"))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Pinned Notes",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.primaryText,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { viewMode = if (viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (viewMode == ViewMode.LIST) Icons.Rounded.GridView else Icons.Rounded.ViewList,
                    contentDescription = "Toggle view",
                    tint = colors.primaryText
                )
            }
            Box {
                IconButton(onClick = { sortOpen = true }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Sort, contentDescription = "Sort pinned notes", tint = colors.primaryText)
                }
                DropdownMenu(
                    expanded = sortOpen,
                    onDismissRequest = { sortOpen = false },
                    containerColor = colors.secondarySurface
                ) {
                    listOf(
                        SortOption.RECENTLY_EDITED to "Recently Edited",
                        SortOption.RECENTLY_CREATED to "Recently Created",
                        SortOption.ALPHA_ASC to "Alphabetical A–Z"
                    ).forEach { (opt, label) ->
                        DropdownMenuItem(
                            text = { Text(label, color = colors.primaryText) },
                            onClick = { sortOption = opt; sortOpen = false }
                        )
                    }
                }
            }
        }

        EdgeSearchBar(query = query, onQueryChange = { query = it }, placeholder = "Search pinned notes...")
        Spacer(modifier = Modifier.height(14.dp))

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.PushPin, null, tint = colors.secondaryText, modifier = Modifier.size(36.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("No pinned notes", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
                    Text("Pin important notes to keep them here.", style = MaterialTheme.typography.bodyMedium, color = colors.secondaryText)
                }
            }
        } else if (viewMode == ViewMode.GRID) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filtered, key = { it.id }) { note ->
                    RegularNoteCard(
                        note = note,
                        compact = true,
                        isSelected = false,
                        multiSelectMode = false,
                        onClick = { onOpenNote(note.id) },
                        onLongClick = {},
                        onTogglePin = { onTogglePin(note.id) },
                        onDuplicate = { onDuplicate(note.id) },
                        onShare = { shareNote(note) },
                        onMoveToTrash = {
                            if (settings.confirmBeforeDelete) pendingDelete = note
                            else onMoveToTrash(note.id)
                        }
                    )
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(filtered, key = { it.id }) { note ->
                    RegularNoteCard(
                        note = note,
                        compact = settings.compactCards,
                        isSelected = false,
                        multiSelectMode = false,
                        onClick = { onOpenNote(note.id) },
                        onLongClick = {},
                        onTogglePin = { onTogglePin(note.id) },
                        onDuplicate = { onDuplicate(note.id) },
                        onShare = { shareNote(note) },
                        onMoveToTrash = {
                            if (settings.confirmBeforeDelete) pendingDelete = note
                            else onMoveToTrash(note.id)
                        }
                    )
                }
            }
        }
    }

    pendingDelete?.let { target ->
        ConfirmDialog(
            title = "Move note to Trash?",
            message = "\"${target.title.ifBlank { "Untitled Note" }}\" will be moved to Trash.",
            confirmLabel = "Move to Trash",
            onConfirm = {
                onMoveToTrash(target.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
fun RecentNotesScreen(
    notes: List<RegularNoteEntity>,
    settings: EdgeNoteSettings,
    onOpenNote: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onDuplicate: (String) -> Unit,
    onMoveToTrash: (String) -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var sortDesc by remember { mutableStateOf(true) }

    val grouped = remember(notes, query, sortDesc) {
        val q = query.trim().lowercase()
        val filtered = notes.filter {
            q.isEmpty() || it.title.lowercase().contains(q) || it.content.lowercase().contains(q)
        }.let { list ->
            if (sortDesc) list.sortedByDescending { it.updatedAt }
            else list.sortedBy { it.updatedAt }
        }
        filtered.groupBy { DateFormatUtils.recentGroupLabel(it.updatedAt) }
    }

    val shareNote: (RegularNoteEntity) -> Unit = { note ->
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, note.title)
            putExtra(Intent.EXTRA_TEXT, "${note.title}\n\n${note.content}")
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share note"))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Recent Notes",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.primaryText,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { sortDesc = !sortDesc }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.SwapVert, contentDescription = "Toggle sort order", tint = colors.primaryText)
            }
        }

        EdgeSearchBar(query = query, onQueryChange = { query = it }, placeholder = "Search recent notes...")
        Spacer(modifier = Modifier.height(14.dp))

        if (grouped.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No recent notes yet", style = MaterialTheme.typography.bodyLarge, color = colors.secondaryText)
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                grouped.forEach { (groupLabel, groupItems) ->
                    item(key = "header_$groupLabel") {
                        Text(
                            text = groupLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryAccent,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    items(groupItems, key = { it.id }) { note ->
                        RegularNoteCard(
                            note = note,
                            compact = settings.compactCards,
                            isSelected = false,
                            multiSelectMode = false,
                            onClick = { onOpenNote(note.id) },
                            onLongClick = {},
                            onTogglePin = { onTogglePin(note.id) },
                            onDuplicate = { onDuplicate(note.id) },
                            onShare = { shareNote(note) },
                            onMoveToTrash = { onMoveToTrash(note.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TrashScreen(
    trashedNotes: List<RegularNoteEntity>,
    onBack: () -> Unit,
    onRestore: (String) -> Unit,
    onDeletePermanently: (String) -> Unit,
    onEmptyTrash: () -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    var pendingDelete by remember { mutableStateOf<RegularNoteEntity?>(null) }
    var confirmEmpty by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.primaryText)
            }
            Text(
                text = "Trash",
                style = MaterialTheme.typography.titleLarge,
                color = colors.primaryText,
                modifier = Modifier.weight(1f)
            )
            if (trashedNotes.isNotEmpty()) {
                TextButton(onClick = { confirmEmpty = true }) {
                    Text("Empty Trash", color = colors.error)
                }
            }
        }

        if (trashedNotes.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.DeleteSweep, null, tint = colors.secondaryText, modifier = Modifier.size(40.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Trash is empty", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(trashedNotes, key = { it.id }) { note ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.primarySurface,
                        border = BorderStroke(1.dp, colors.divider),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = note.title.ifBlank { "Untitled Note" },
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.primaryText
                            )
                            if (note.content.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = note.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.secondaryText,
                                    maxLines = 2
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { onRestore(note.id) }) {
                                    Icon(Icons.Rounded.RestoreFromTrash, null, tint = colors.primaryAccent, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Restore", color = colors.primaryAccent)
                                }
                                TextButton(onClick = { pendingDelete = note }) {
                                    Icon(Icons.Rounded.DeleteForever, null, tint = colors.error, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Delete", color = colors.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { note ->
        ConfirmDialog(
            title = "Delete permanently?",
            message = "\"${note.title.ifBlank { "Untitled Note" }}\" cannot be recovered after deletion.",
            confirmLabel = "Delete Forever",
            onConfirm = {
                onDeletePermanently(note.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }

    if (confirmEmpty) {
        ConfirmDialog(
            title = "Empty Trash?",
            message = "All ${trashedNotes.size} notes in Trash will be permanently deleted.",
            confirmLabel = "Empty Trash",
            onConfirm = {
                onEmptyTrash()
                confirmEmpty = false
            },
            onDismiss = { confirmEmpty = false }
        )
    }
}
