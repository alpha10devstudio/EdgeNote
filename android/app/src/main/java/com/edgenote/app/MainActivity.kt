package com.edgenote.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.edgenote.app.floating.FloatingService
import com.edgenote.app.ui.screens.*
import com.edgenote.app.ui.theme.EdgeNoteTheme
import com.edgenote.app.ui.theme.LocalEdgeNoteColors
import com.edgenote.app.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val settings by viewModel.settings.collectAsState()
            val dailyNotes by viewModel.dailyNotes.collectAsState()
            val regularNotes by viewModel.regularNotes.collectAsState()
            val pinnedNotes by viewModel.pinnedNotes.collectAsState()
            val trashedNotes by viewModel.trashedNotes.collectAsState()
            val searchQuery by viewModel.searchQuery.collectAsState()
            val selectedDailyDate by viewModel.selectedDailyDate.collectAsState()
            val initReady by viewModel.initReady.collectAsState()
            val initProgress by viewModel.initProgress.collectAsState()
            val initError by viewModel.initError.collectAsState()

            var showSplash by remember { mutableStateOf(true) }
            var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(this)) }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        hasOverlayPermission = Settings.canDrawOverlays(this@MainActivity)
                        syncFloatingService(settings.handleEnabled, hasOverlayPermission)
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            LaunchedEffect(settings.handleEnabled, hasOverlayPermission) {
                syncFloatingService(settings.handleEnabled, hasOverlayPermission)
            }

            val requestOverlayPermission: () -> Unit = {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }

            EdgeNoteTheme(
                themeMode = settings.themeMode.name,
                accentHex = settings.accentColor,
                fontScale = settings.fontSizeScale
            ) {
                Crossfade(
                    targetState = showSplash,
                    animationSpec = tween(durationMillis = 300),
                    label = "SplashToApp"
                ) { isSplashVisible ->
                    if (isSplashVisible) {
                        AnimatedSplashScreen(
                            initReady = initReady,
                            initProgress = initProgress,
                            initError = initError,
                            onFinished = { showSplash = false },
                            onRetry = { showSplash = false }
                        )
                    } else {
                        val colors = LocalEdgeNoteColors.current
                        val navController = rememberNavController()
                        val backStack by navController.currentBackStackEntryAsState()
                        val currentRoute = backStack?.destination?.route

                        val showBottomBar = currentRoute in setOf("notes", "pinned", "recent", "settings")

                        Scaffold(
                            containerColor = colors.mainBackground,
                    bottomBar = {
                        if (showBottomBar) {
                            NavigationBar(
                                containerColor = colors.primarySurface,
                                contentColor = colors.primaryText
                            ) {
                                val tabs = listOf(
                                    Triple("notes", "Notes", Icons.Rounded.Description),
                                    Triple("pinned", "Pinned", Icons.Rounded.PushPin),
                                    Triple("recent", "Recent", Icons.Rounded.Schedule),
                                    Triple("settings", "Settings", Icons.Rounded.Settings)
                                )
                                tabs.forEach { (route, label, icon) ->
                                    val selected = currentRoute == route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            if (currentRoute != route) {
                                                navController.navigate(route) {
                                                    popUpTo("notes") { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            }
                                        },
                                        icon = { Icon(icon, contentDescription = label) },
                                        label = { Text(label) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = colors.primaryAccent,
                                            selectedTextColor = colors.primaryAccent,
                                            indicatorColor = colors.floatingActionBar,
                                            unselectedIconColor = colors.secondaryText,
                                            unselectedTextColor = colors.secondaryText
                                        )
                                    )
                                }
                            }
                        }
                    }
                ) { padding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        NavHost(navController = navController, startDestination = "notes") {
                            composable("notes") {
                                HomeScreen(
                                    dailyNotes = dailyNotes,
                                    regularNotes = regularNotes,
                                    pinnedNotes = pinnedNotes,
                                    settings = settings,
                                    searchQuery = searchQuery,
                                    selectedDailyDate = selectedDailyDate,
                                    onSearchQueryChange = viewModel::setSearchQuery,
                                    onSelectDailyDate = viewModel::setSelectedDailyDate,
                                    onOpenSettings = { navController.navigate("settings") },
                                    onOpenAllNotes = { navController.navigate("all_notes") },
                                    onOpenPinnedNotes = { navController.navigate("pinned") },
                                    onOpenTrash = { navController.navigate("trash") },
                                    onCreateRegularNote = { navController.navigate("editor/regular/new") },
                                    onOpenRegularNote = { id -> navController.navigate("editor/regular/$id") },
                                    onOpenQuickEntry = { id -> navController.navigate("editor/quick/$id") },
                                    onCreateQuickEntry = { navController.navigate("editor/quick/new") },
                                    onTogglePinRegular = viewModel::togglePinRegularNote,
                                    onDuplicateRegular = viewModel::duplicateRegularNote,
                                    onMoveToTrash = viewModel::moveRegularNoteToTrash,
                                    onTogglePinQuickEntry = viewModel::togglePinQuickEntry,
                                    onDeleteQuickEntry = viewModel::deleteQuickEntry,
                                    onEnableOverlayPermission = requestOverlayPermission,
                                    hasOverlayPermission = hasOverlayPermission
                                )
                            }

                            composable("pinned") {
                                PinnedNotesScreen(
                                    pinnedNotes = pinnedNotes,
                                    settings = settings,
                                    onOpenNote = { id -> navController.navigate("editor/regular/$id") },
                                    onTogglePin = viewModel::togglePinRegularNote,
                                    onDuplicate = viewModel::duplicateRegularNote,
                                    onMoveToTrash = viewModel::moveRegularNoteToTrash
                                )
                            }

                            composable("recent") {
                                RecentNotesScreen(
                                    notes = regularNotes,
                                    settings = settings,
                                    onOpenNote = { id -> navController.navigate("editor/regular/$id") },
                                    onTogglePin = viewModel::togglePinRegularNote,
                                    onDuplicate = viewModel::duplicateRegularNote,
                                    onMoveToTrash = viewModel::moveRegularNoteToTrash
                                )
                            }

                            composable("settings") {
                                SettingsScreen(
                                    viewModel = viewModel,
                                    settings = settings,
                                    hasOverlayPermission = hasOverlayPermission,
                                    onRequestOverlayPermission = requestOverlayPermission
                                )
                            }

                            composable("all_notes") {
                                AllNotesScreen(
                                    notes = regularNotes,
                                    settings = settings,
                                    onBack = { navController.popBackStack() },
                                    onCreateNote = { navController.navigate("editor/regular/new") },
                                    onOpenNote = { id -> navController.navigate("editor/regular/$id") },
                                    onTogglePin = viewModel::togglePinRegularNote,
                                    onDuplicate = viewModel::duplicateRegularNote,
                                    onMoveToTrash = viewModel::moveRegularNoteToTrash,
                                    onBulkMoveToTrash = viewModel::bulkMoveToTrash
                                )
                            }

                            composable("trash") {
                                TrashScreen(
                                    trashedNotes = trashedNotes,
                                    onBack = { navController.popBackStack() },
                                    onRestore = viewModel::restoreRegularNote,
                                    onDeletePermanently = viewModel::deleteRegularNotePermanently,
                                    onBulkDeletePermanently = viewModel::bulkDeletePermanently,
                                    onEmptyTrash = viewModel::emptyTrash
                                )
                            }

                            composable(
                                route = "editor/{kind}/{id}",
                                arguments = listOf(
                                    navArgument("kind") { type = NavType.StringType },
                                    navArgument("id") { type = NavType.StringType }
                                )
                            ) { entry ->
                                val kind = entry.arguments?.getString("kind") ?: "regular"
                                val idArg = entry.arguments?.getString("id") ?: "new"
                                NoteEditorScreen(
                                    viewModel = viewModel,
                                    settings = settings,
                                    isQuickEntry = kind == "quick",
                                    initialId = if (idArg == "new") null else idArg,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }
                    }
                }
            }
        }
    }

    private fun syncFloatingService(enabled: Boolean, hasPermission: Boolean) {
        val serviceIntent = Intent(this, FloatingService::class.java)
        if (enabled && hasPermission) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
        } else {
            stopService(serviceIntent)
        }
    }
}
