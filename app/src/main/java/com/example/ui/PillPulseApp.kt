package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.PillPulseApplication
import com.example.R
import com.example.ui.screens.BackupScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.MedicationEditorSheet
import com.example.ui.screens.MedicationsScreen
import com.example.ui.screens.TodayScreen

private enum class PillPulseDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val title: String
) {
    TODAY("today", R.string.nav_today, Icons.Rounded.Today, Icons.Outlined.Today, "PillPulse"),
    CALENDAR("calendar", R.string.nav_calendar, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "Schedule Calendar"),
    MEDICATIONS("medications", R.string.nav_medications, Icons.Rounded.Medication, Icons.Outlined.Medication, "My Medications"),
    BACKUP("backup", R.string.nav_backup, Icons.Rounded.CloudUpload, Icons.Outlined.CloudUpload, "Backup & Alerts")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PillPulseApp() {
    val context = LocalContext.current
    val viewModel: PillPulseViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]) as PillPulseApplication
                PillPulseViewModel(
                    repository = app.repository,
                    backupPreferences = app.backupPreferences,
                    appContext = app.applicationContext
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    var notificationsGranted by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
    }

    val requestNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    var editingDraft by remember { mutableStateOf<MedicationDraft?>(null) }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val currentDest = PillPulseDestination.entries.firstOrNull { it.route == currentRoute }
        ?: PillPulseDestination.TODAY

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = currentDest.title,
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            floatingActionButton = {
                if (currentDest != PillPulseDestination.BACKUP) {
                    ExtendedFloatingActionButton(
                        onClick = { editingDraft = MedicationDraft() },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(id = R.string.cd_add_medication)
                            )
                        },
                        text = { Text("Add Med") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_add_medication")
                    )
                }
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        PillPulseDestination.entries.forEach { dest ->
                            val selected = navBackStackEntry?.destination?.hierarchy?.any {
                                it.route == dest.route
                            } == true
                            val label = stringResource(id = dest.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail {
                        Spacer(modifier = Modifier.weight(1f))
                        PillPulseDestination.entries.forEach { dest ->
                            val selected = navBackStackEntry?.destination?.hierarchy?.any {
                                it.route == dest.route
                            } == true
                            val label = stringResource(id = dest.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = PillPulseDestination.TODAY.route,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp)
                    ) {
                        composable(PillPulseDestination.TODAY.route) {
                            TodayScreen(
                                uiState = uiState,
                                notificationsGranted = notificationsGranted,
                                onRequestNotificationPermission = requestNotifications,
                                onSelectDate = viewModel::selectDate,
                                onMarkTaken = viewModel::markDoseTaken,
                                onMarkSkipped = viewModel::markDoseSkipped,
                                onUndoDose = viewModel::undoDose,
                                onAddMedication = { editingDraft = MedicationDraft() }
                            )
                        }

                        composable(PillPulseDestination.CALENDAR.route) {
                            CalendarScreen(
                                uiState = uiState,
                                onSelectDay = viewModel::selectCalendarDay,
                                onShiftMonth = viewModel::shiftCalendarMonth,
                                onJumpToday = viewModel::jumpCalendarToToday,
                                onMarkTaken = viewModel::markDoseTaken,
                                onMarkSkipped = viewModel::markDoseSkipped,
                                onUndoDose = viewModel::undoDose
                            )
                        }

                        composable(PillPulseDestination.MEDICATIONS.route) {
                            MedicationsScreen(
                                uiState = uiState,
                                onAddMedication = { editingDraft = MedicationDraft() },
                                onEditMedication = { med ->
                                    editingDraft = MedicationDraft.fromEntity(med)
                                },
                                onToggleActive = viewModel::toggleMedicationActive,
                                onRefillMedication = viewModel::refillMedication,
                                onDeleteMedication = viewModel::deleteMedication
                            )
                        }

                        composable(PillPulseDestination.BACKUP.route) {
                            BackupScreen(
                                uiState = uiState,
                                notificationsGranted = notificationsGranted,
                                onRequestNotificationPermission = requestNotifications,
                                onSendTestNotification = viewModel::sendTestNotification,
                                onExportEncryptedBackup = viewModel::exportEncryptedBackup,
                                onImportEncryptedBackup = viewModel::importEncryptedBackup
                            )
                        }
                    }
                }
            }
        }
    }

    editingDraft?.let { draft ->
        MedicationEditorSheet(
            initialDraft = draft,
            onDismiss = { editingDraft = null },
            onSave = { updated ->
                viewModel.saveMedication(updated) {
                    editingDraft = null
                }
            }
        )
    }
}
