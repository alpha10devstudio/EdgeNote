package com.edgenote.app.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.edgenote.app.data.preferences.*
import com.edgenote.app.ui.components.ConfirmDialog
import com.edgenote.app.ui.components.NOTE_COLOR_OPTIONS
import com.edgenote.app.ui.theme.LocalEdgeNoteColors
import com.edgenote.app.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val ACCENT_OPTIONS = listOf(
    "Indigo" to 0xFFA5B4FC,
    "Sky" to 0xFF7DD3FC,
    "Mint" to 0xFF6EE7B7,
    "Amber" to 0xFFFCD34D,
    "Coral" to 0xFFFCA5A5
)

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    settings: EdgeNoteSettings,
    hasOverlayPermission: Boolean,
    onRequestOverlayPermission: () -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var statusBanner by remember { mutableStateOf<String?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        statusBanner = if (granted) "Notification permission granted" else "Notification permission denied"
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = viewModel.exportBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                statusBanner = "Backup exported successfully"
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: ""
                    val count = viewModel.importBackupJson(json)
                    statusBanner = "Imported $count items successfully"
                }.onFailure {
                    statusBanner = "Failed to import backup file"
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium, color = colors.primaryText)
            Text("Customize Edge Handle, Quick Panel, Appearance & Data", style = MaterialTheme.typography.bodyMedium, color = colors.secondaryText)
        }

        statusBanner?.let { msg ->
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.floatingActionBar,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = colors.success, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(msg, color = colors.icon, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        IconButton(onClick = { statusBanner = null }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Close, null, tint = colors.icon, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // 11.1 Edge Handle Settings
        item {
            SettingsCategoryCard(title = "Edge Handle", icon = Icons.Rounded.TouchApp) {
                SettingsSwitchRow(
                    title = "Enable Edge Handle",
                    description = "Show floating edge trigger over other apps",
                    checked = settings.handleEnabled,
                    onCheckedChange = { viewModel.setHandleEnabled(it) }
                )
                HorizontalDivider(color = colors.divider)
                SettingsSegmentedRow(
                    title = "Handle Position",
                    options = listOf(HandleSide.LEFT to "Left", HandleSide.RIGHT to "Right"),
                    selected = settings.handleSide,
                    onSelect = { viewModel.setHandleSide(it) }
                )
                HorizontalDivider(color = colors.divider)
                SettingsSegmentedRow(
                    title = "Handle Size",
                    options = listOf(HandleSize.SMALL to "Small", HandleSize.MEDIUM to "Medium", HandleSize.LARGE to "Large"),
                    selected = settings.handleSize,
                    onSelect = { viewModel.setHandleSize(it) }
                )
                HorizontalDivider(color = colors.divider)
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Handle Opacity", color = colors.primaryText, style = MaterialTheme.typography.bodyLarge)
                        Text("${(settings.handleOpacity * 100).roundToInt()}%", color = colors.primaryAccent)
                    }
                    Slider(
                        value = settings.handleOpacity,
                        onValueChange = { viewModel.setHandleOpacity(it) },
                        valueRange = 0.25f..1.0f,
                        colors = SliderDefaults.colors(thumbColor = colors.primaryAccent, activeTrackColor = colors.primaryAccent)
                    )
                }
                HorizontalDivider(color = colors.divider)
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    Text("Handle Color", color = colors.primaryText, style = MaterialTheme.typography.bodyLarge)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ACCENT_OPTIONS.forEach { (name, hex) ->
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (settings.handleColor == hex) 2.5.dp else 1.dp,
                                        color = if (settings.handleColor == hex) colors.icon else colors.divider,
                                        shape = CircleShape
                                    )
                                    .clickable { viewModel.setHandleColor(hex) }
                            )
                        }
                    }
                }
                HorizontalDivider(color = colors.divider)
                SettingsSwitchRow(
                    title = "Lock Position",
                    description = "Prevent accidental vertical dragging",
                    checked = settings.positionLocked,
                    onCheckedChange = { viewModel.setPositionLocked(it) }
                )
                HorizontalDivider(color = colors.divider)
                SettingsActionRow(
                    title = "Hide Handle Now",
                    description = "Temporarily disable the floating handle",
                    icon = Icons.Rounded.VisibilityOff,
                    onClick = {
                        viewModel.setHandleEnabled(false)
                        statusBanner = "Floating Handle hidden"
                    }
                )
            }
        }

        // 11.2 Quick Panel Settings
        item {
            SettingsCategoryCard(title = "Quick Panel", icon = Icons.Rounded.EditNote) {
                SettingsSegmentedRow(
                    title = "Panel Height",
                    options = listOf(40 to "40%", 45 to "45%", 50 to "50%"),
                    selected = settings.panelHeightPercent,
                    onSelect = { viewModel.setPanelHeight(it) }
                )
                HorizontalDivider(color = colors.divider)
                SettingsSwitchRow("Auto Focus", "Focus editor when panel opens", settings.autoFocus) { viewModel.setAutoFocus(it) }
                HorizontalDivider(color = colors.divider)
                SettingsSwitchRow("Auto Keyboard", "Open keyboard immediately", settings.autoKeyboard) { viewModel.setAutoKeyboard(it) }
                HorizontalDivider(color = colors.divider)
                SettingsSwitchRow("Auto-save", "Save quick entries automatically", settings.autoSave) { viewModel.setAutoSave(it) }
                HorizontalDivider(color = colors.divider)
                SettingsSwitchRow("Outside Tap to Minimize", "Minimize panel on outside tap", settings.outsideTapMinimize) { viewModel.setOutsideTapMinimize(it) }
                HorizontalDivider(color = colors.divider)
                SettingsSwitchRow("Swipe Down to Minimize", "Minimize panel by swiping down", settings.swipeDownMinimize) { viewModel.setSwipeDownMinimize(it) }
            }
        }

        // 11.3 Appearance Settings
        item {
            SettingsCategoryCard(title = "Appearance", icon = Icons.Rounded.Palette) {
                SettingsSegmentedRow(
                    title = "Theme",
                    options = listOf(ThemeMode.DARK to "Dark", ThemeMode.LIGHT to "Light", ThemeMode.SYSTEM to "System"),
                    selected = settings.themeMode,
                    onSelect = { viewModel.setThemeMode(it) }
                )
                HorizontalDivider(color = colors.divider)
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    Text("Accent Color", color = colors.primaryText, style = MaterialTheme.typography.bodyLarge)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ACCENT_OPTIONS.forEach { (_, hex) ->
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (settings.accentColor == hex) 2.5.dp else 1.dp,
                                        color = if (settings.accentColor == hex) colors.icon else colors.divider,
                                        shape = CircleShape
                                    )
                                    .clickable { viewModel.setAccentColor(hex) }
                            )
                        }
                    }
                }
                HorizontalDivider(color = colors.divider)
                SettingsSegmentedRow(
                    title = "Font Size",
                    options = listOf(0.9f to "Small", 1.0f to "Medium", 1.15f to "Large"),
                    selected = settings.fontSizeScale,
                    onSelect = { viewModel.setFontSizeScale(it) }
                )
                HorizontalDivider(color = colors.divider)
                SettingsSegmentedRow(
                    title = "Note Card Style",
                    options = listOf(false to "Standard", true to "Compact"),
                    selected = settings.compactCards,
                    onSelect = { viewModel.setCompactCards(it) }
                )
                HorizontalDivider(color = colors.divider)
                SettingsSegmentedRow(
                    title = "Default View",
                    options = listOf(ViewMode.LIST to "List", ViewMode.GRID to "Grid"),
                    selected = settings.defaultView,
                    onSelect = { viewModel.setDefaultView(it) }
                )
            }
        }

        // 11.4 Note Settings
        item {
            SettingsCategoryCard(title = "Note Settings", icon = Icons.Rounded.Tune) {
                SettingsSegmentedRow(
                    title = "Default Sorting",
                    options = listOf(
                        SortOption.RECENTLY_EDITED to "Edited",
                        SortOption.RECENTLY_CREATED to "Created",
                        SortOption.ALPHA_ASC to "A–Z"
                    ),
                    selected = settings.defaultSort,
                    onSelect = { viewModel.setDefaultSort(it) }
                )
                HorizontalDivider(color = colors.divider)
                SettingsSwitchRow("Confirm Before Delete", "Ask confirmation before deleting", settings.confirmBeforeDelete) {
                    viewModel.setConfirmBeforeDelete(it)
                }
                HorizontalDivider(color = colors.divider)
                SettingsSegmentedRow(
                    title = "Auto-save Interval",
                    options = listOf(400L to "Fast", 650L to "Normal", 1200L to "Relaxed"),
                    selected = settings.autoSaveIntervalMs,
                    onSelect = { viewModel.setAutoSaveInterval(it) }
                )
                HorizontalDivider(color = colors.divider)
                SettingsSegmentedRow(
                    title = "Trash Retention",
                    options = listOf(7 to "7d", 30 to "30d", 90 to "90d"),
                    selected = settings.trashRetentionDays,
                    onSelect = { viewModel.setTrashRetentionDays(it) }
                )
            }
        }

        // 11.5 Backup & Data
        item {
            SettingsCategoryCard(title = "Backup & Data", icon = Icons.Rounded.Backup) {
                SettingsActionRow(
                    title = "Export / Backup Notes",
                    description = "Save all Daily & Regular notes as JSON",
                    icon = Icons.Rounded.UploadFile,
                    onClick = { exportLauncher.launch("EdgeNote_Backup.json") }
                )
                HorizontalDivider(color = colors.divider)
                SettingsActionRow(
                    title = "Import / Restore Notes",
                    description = "Restore notes from an EdgeNote JSON file",
                    icon = Icons.Rounded.Download,
                    onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) }
                )
                HorizontalDivider(color = colors.divider)
                SettingsActionRow(
                    title = "Clear All Data",
                    description = "Delete all daily quick entries and regular notes",
                    icon = Icons.Rounded.DeleteForever,
                    isDestructive = true,
                    onClick = { showClearConfirm = true }
                )
            }
        }

        // 11.6 Permissions & About
        item {
            val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            } else true

            SettingsCategoryCard(title = "Permissions & About", icon = Icons.Rounded.Security) {
                SettingsActionRow(
                    title = "Display Over Other Apps",
                    description = if (hasOverlayPermission) "Granted — floating edge handle active" else "Required to draw edge handle above other apps",
                    icon = Icons.Rounded.Layers,
                    onClick = onRequestOverlayPermission
                )
                HorizontalDivider(color = colors.divider)
                SettingsActionRow(
                    title = "Notification Permission",
                    description = if (hasNotif) "Granted — keeps foreground floating service reliable" else "Required on Android 13+ for persistent handle status",
                    icon = Icons.Rounded.Notifications,
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            statusBanner = "Notification permission is active"
                        }
                    }
                )
                HorizontalDivider(color = colors.divider)
                SettingsActionRow(
                    title = "Battery Optimization Guidance",
                    description = "Exclude EdgeNote from battery restrictions so the edge handle stays responsive",
                    icon = Icons.Rounded.BatteryChargingFull,
                    onClick = {
                        runCatching {
                            val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                            context.startActivity(intent)
                        }.onFailure {
                            val appSettings = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:${context.packageName}")
                            )
                            context.startActivity(appSettings)
                        }
                    }
                )
                HorizontalDivider(color = colors.divider)
                SettingsActionRow(
                    title = "Privacy Policy",
                    description = "100% local Room & DataStore storage",
                    icon = Icons.Rounded.PrivacyTip,
                    onClick = { showPrivacyDialog = true }
                )
                HorizontalDivider(color = colors.divider)
                SettingsActionRow(
                    title = "About EdgeNote",
                    description = "Version 1.0.0 · Quick Notes. Always Within Reach.",
                    icon = Icons.Rounded.Info,
                    onClick = { showAboutDialog = true }
                )
            }
        }
    }

    if (showClearConfirm) {
        ConfirmDialog(
            title = "Clear All Data?",
            message = "Are you sure you want to permanently clear all Daily Quick Notes, Regular Notes, and Trash? This action cannot be undone.",
            confirmLabel = "Delete Permanently",
            onConfirm = {
                viewModel.clearAllData()
                showClearConfirm = false
                statusBanner = "All data cleared"
            },
            onDismiss = { showClearConfirm = false }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = colors.primarySurface,
            title = { Text("Privacy Policy", color = colors.primaryText) },
            text = { Text("EdgeNote stores all notes and preferences locally on your device. No data is transmitted to external servers.", color = colors.secondaryText) },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text("Close", color = colors.primaryAccent) }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = colors.primarySurface,
            title = { Text("EdgeNote v1.0.0", color = colors.primaryText) },
            text = { Text("Quick Notes. Always Within Reach.\nBuilt with Kotlin, Jetpack Compose, Room Database, and DataStore.", color = colors.secondaryText) },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) { Text("OK", color = colors.primaryAccent) }
            }
        )
    }
}

@Composable
private fun SettingsCategoryCard(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.primarySurface,
        border = BorderStroke(1.dp, colors.divider),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = colors.primaryAccent, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
            }
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.primaryText)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = colors.secondaryText)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.mainBackground,
                checkedTrackColor = colors.primaryAccent
            )
        )
    }
}

@Composable
private fun <T> SettingsSegmentedRow(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    Column(modifier = Modifier.padding(vertical = 10.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.primaryText)
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (value, label) ->
                val isActive = value == selected
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isActive) colors.floatingActionBar else colors.secondarySurface,
                    border = BorderStroke(1.dp, if (isActive) colors.primaryAccent else colors.divider),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(value) }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isActive) colors.icon else colors.secondaryText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    description: String,
    icon: ImageVector,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalEdgeNoteColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isDestructive) colors.error else colors.primaryAccent,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = if (isDestructive) colors.error else colors.primaryText)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = colors.secondaryText)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.secondaryText)
    }
}
