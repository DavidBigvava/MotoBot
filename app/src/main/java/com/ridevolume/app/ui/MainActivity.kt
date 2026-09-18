package com.ridevolume.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ridevolume.app.RideVolumeApplication
import com.ridevolume.app.audio.MediaVolumeController
import com.ridevolume.app.data.PresetState
import com.ridevolume.app.data.SavedRide
import com.ridevolume.app.data.defaultPresets
import com.ridevolume.app.data.maintenance.BikeMaintenanceState
import com.ridevolume.app.service.RideRuntimeState
import com.ridevolume.app.service.SpeedVolumeService
import com.ridevolume.app.ui.map.MapScreen
import com.ridevolume.app.ui.screens.HomeScreen
import com.ridevolume.app.ui.screens.MaintenanceScreen
import com.ridevolume.app.ui.screens.SettingsScreen
import com.ridevolume.app.ui.screens.StatsScreen
import com.ridevolume.app.ui.theme.Accent
import com.ridevolume.app.ui.theme.Bg
import com.ridevolume.app.ui.theme.Fg
import com.ridevolume.app.ui.theme.Muted
import com.ridevolume.app.ui.theme.Panel
import com.ridevolume.app.ui.theme.RideVolumeTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RideRuntimeState.seedVolume(MediaVolumeController(this).currentPercent())
        enableEdgeToEdge()
        setContent {
            RideVolumeTheme {
                val app = application as RideVolumeApplication
                RideVolumeApp(
                    presetStateFlow = app.settingsRepository.presetState,
                    historyFlow = app.rideHistoryRepository.rides,
                    maintenanceFlow = app.maintenanceRepository.bikes,
                    onSelectPreset = { id -> app.settingsRepository.setActivePreset(id) },
                    onSetDefault = { id -> app.settingsRepository.setDefaultPreset(id) },
                    onAddPreset = {
                        app.settingsRepository.addPreset(
                            name = "Bike ${System.currentTimeMillis() % 1000}",
                            copyFromActive = true,
                        )
                    },
                    onDeletePreset = { id -> app.settingsRepository.deletePreset(id) },
                    onUpdateSettings = { transform ->
                        app.settingsRepository.updateActiveSettings(transform)
                    },
                    onResetSettings = { app.settingsRepository.resetActiveToDefaults() },
                    onDeleteRide = { id -> app.rideHistoryRepository.deleteRide(id) },
                    onDeleteAllRides = { app.rideHistoryRepository.deleteAll() },
                    onSetOdometer = { bikeId, km -> app.maintenanceRepository.setOdometer(bikeId, km) },
                    onAddCustomPart = { bikeId, name, km ->
                        app.maintenanceRepository.addCustomPart(bikeId, name, km)
                    },
                    onHidePart = { bikeId, partId ->
                        app.maintenanceRepository.hidePart(bikeId, partId)
                    },
                    onRestorePart = { bikeId, partId ->
                        app.maintenanceRepository.restorePart(bikeId, partId)
                    },
                    onAddService = { bikeId, partId, dateMs, odo, notes, cost ->
                        app.maintenanceRepository.addService(bikeId, partId, dateMs, odo, notes, cost)
                    },
                    onUpdateService = { bikeId, recordId, dateMs, odo, notes, cost ->
                        app.maintenanceRepository.updateService(bikeId, recordId, dateMs, odo, notes, cost)
                    },
                    onDeleteService = { bikeId, recordId ->
                        app.maintenanceRepository.deleteService(bikeId, recordId)
                    },
                    onStartRide = { startRideService() },
                    onStopRide = { SpeedVolumeService.stop(this) },
                    openBatterySettings = { openBatteryOptimizationSettings() },
                    openAppSettings = { openAppSettingsScreen() },
                    hasFineLocation = {
                        ContextCompat.checkSelfPermission(
                            this,
                            Manifest.permission.ACCESS_FINE_LOCATION,
                        ) == PackageManager.PERMISSION_GRANTED
                    },
                    hasBackgroundLocation = {
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                            true
                        } else {
                            ContextCompat.checkSelfPermission(
                                this,
                                Manifest.permission.ACCESS_BACKGROUND_LOCATION,
                            ) == PackageManager.PERMISSION_GRANTED
                        }
                    },
                    hasNotifications = {
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                            true
                        } else {
                            ContextCompat.checkSelfPermission(
                                this,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) == PackageManager.PERMISSION_GRANTED
                        }
                    },
                    isIgnoringBatteryOptimizations = {
                        val pm = getSystemService(POWER_SERVICE) as PowerManager
                        pm.isIgnoringBatteryOptimizations(packageName)
                    },
                )
            }
        }
    }

    private fun startRideService() {
        SpeedVolumeService.start(this)
    }

    override fun onResume() {
        super.onResume()
        if (!RideRuntimeState.state.value.isRunning) {
            RideRuntimeState.seedVolume(MediaVolumeController(this).currentPercent())
        }
    }

    private fun openBatteryOptimizationSettings() {
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:$packageName")
        }
        startActivity(intent)
    }

    private fun openAppSettingsScreen() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
        }
        startActivity(intent)
    }
}

private enum class MainTab(val label: String, val icon: ImageVector) {
    Volume("Volume", Icons.Default.Speed),
    Map("Map", Icons.Default.Map),
    Stats("Stats", Icons.Default.Insights),
    Care("Care", Icons.Default.Build),
}

@Composable
private fun RideVolumeApp(
    presetStateFlow: Flow<PresetState>,
    historyFlow: StateFlow<List<SavedRide>>,
    maintenanceFlow: Flow<Map<String, BikeMaintenanceState>>,
    onSelectPreset: suspend (String) -> Unit,
    onSetDefault: suspend (String) -> Unit,
    onAddPreset: suspend () -> Unit,
    onDeletePreset: suspend (String) -> Unit,
    onUpdateSettings: suspend ((com.ridevolume.app.data.RideSettings) -> com.ridevolume.app.data.RideSettings) -> Unit,
    onResetSettings: suspend () -> Unit,
    onDeleteRide: suspend (String) -> Unit,
    onDeleteAllRides: suspend () -> Unit,
    onSetOdometer: suspend (String, Int) -> Unit,
    onAddCustomPart: suspend (String, String, Int) -> Unit,
    onHidePart: suspend (String, String) -> Unit,
    onRestorePart: suspend (String, String) -> Unit,
    onAddService: suspend (String, String, Long, Int, String, String) -> Unit,
    onUpdateService: suspend (String, String, Long, Int, String, String) -> Unit,
    onDeleteService: suspend (String, String) -> Unit,
    onStartRide: () -> Unit,
    onStopRide: () -> Unit,
    openBatterySettings: () -> Unit,
    openAppSettings: () -> Unit,
    hasFineLocation: () -> Boolean,
    hasBackgroundLocation: () -> Boolean,
    hasNotifications: () -> Boolean,
    isIgnoringBatteryOptimizations: () -> Boolean,
) {
    val navController = rememberNavController()
    val defaults = remember { defaultPresets() }
    val presetState by presetStateFlow.collectAsStateWithLifecycle(
        initialValue = PresetState(defaults, defaults.first { it.isDefault }.id),
    )
    val history by historyFlow.collectAsStateWithLifecycle()
    val maintenance by maintenanceFlow.collectAsStateWithLifecycle(initialValue = emptyMap())
    val runtime by RideRuntimeState.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var fineGranted by remember { mutableStateOf(hasFineLocation()) }
    var backgroundGranted by remember { mutableStateOf(hasBackgroundLocation()) }
    var notificationsGranted by remember { mutableStateOf(hasNotifications()) }
    var batteryOk by remember { mutableStateOf(isIgnoringBatteryOptimizations()) }
    var pendingStart by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        fineGranted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true || hasFineLocation()
        notificationsGranted =
            result[Manifest.permission.POST_NOTIFICATIONS] != false && hasNotifications()
        if (pendingStart && fineGranted) {
            pendingStart = false
            onStartRide()
        }
    }

    val backgroundLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        backgroundGranted = hasBackgroundLocation()
    }

    fun refreshPermissionState() {
        fineGranted = hasFineLocation()
        backgroundGranted = hasBackgroundLocation()
        notificationsGranted = hasNotifications()
        batteryOk = isIgnoringBatteryOptimizations()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        refreshPermissionState()
    }

    LaunchedEffect(Unit) {
        refreshPermissionState()
    }

    fun requestStart() {
        refreshPermissionState()
        val needed = mutableListOf<String>()
        if (!fineGranted) {
            needed += Manifest.permission.ACCESS_FINE_LOCATION
            needed += Manifest.permission.ACCESS_COARSE_LOCATION
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsGranted) {
            needed += Manifest.permission.POST_NOTIFICATIONS
        }
        if (needed.isNotEmpty()) {
            pendingStart = true
            permissionLauncher.launch(needed.toTypedArray())
            return
        }
        onStartRide()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !backgroundGranted) {
            backgroundLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        }
    }

    fun toggleRide() {
        if (runtime.isRunning) onStopRide() else requestStart()
    }

    NavHost(navController = navController, startDestination = "main") {
        composable("main") {
            val tabs = MainTab.entries
            val pagerState = rememberPagerState(pageCount = { tabs.size })
            Scaffold(
                containerColor = Bg,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Bg)
                    .safeDrawingPadding(),
                bottomBar = {
                    NavigationBar(containerColor = Panel, contentColor = Fg) {
                        tabs.forEachIndexed { index, tab ->
                            NavigationBarItem(
                                selected = pagerState.currentPage == index,
                                onClick = {
                                    scope.launch { pagerState.animateScrollToPage(index) }
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Accent,
                                    selectedTextColor = Accent,
                                    indicatorColor = Accent.copy(alpha = 0.18f),
                                    unselectedIconColor = Muted,
                                    unselectedTextColor = Muted,
                                ),
                            )
                        }
                    }
                },
            ) { padding ->
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    beyondViewportPageCount = 1,
                ) { page ->
                    when (tabs[page]) {
                        MainTab.Volume -> HomeScreen(
                            settings = presetState.settings,
                            presetState = presetState,
                            runtime = runtime,
                            fineGranted = fineGranted,
                            backgroundGranted = backgroundGranted,
                            notificationsGranted = notificationsGranted,
                            batteryOk = batteryOk,
                            onToggle = { toggleRide() },
                            onSelectPreset = { id -> scope.launch { onSelectPreset(id) } },
                            onOpenSettings = { navController.navigate("settings") },
                            onOpenBatterySettings = {
                                openBatterySettings()
                                batteryOk = isIgnoringBatteryOptimizations()
                            },
                            onOpenAppSettings = openAppSettings,
                            onRefreshPermissions = { refreshPermissionState() },
                        )
                        MainTab.Map -> MapScreen(
                            runtime = runtime,
                            settings = presetState.settings,
                            onStop = onStopRide,
                        )
                        MainTab.Stats -> StatsScreen(
                            runtime = runtime,
                            history = history,
                            onStop = onStopRide,
                            onOpenRide = { ride ->
                                RideRuntimeState.selectHistoryRide(ride)
                                scope.launch { pagerState.animateScrollToPage(MainTab.Map.ordinal) }
                            },
                            onDeleteRide = { id ->
                                scope.launch {
                                    onDeleteRide(id)
                                    if (runtime.selectedHistoryRideId == id) {
                                        RideRuntimeState.selectHistoryRide(null)
                                    }
                                }
                            },
                            onDeleteAll = {
                                scope.launch {
                                    onDeleteAllRides()
                                    RideRuntimeState.selectHistoryRide(null)
                                }
                            },
                        )
                        MainTab.Care -> MaintenanceScreen(
                            bikes = maintenance,
                            onSetOdometer = { bikeId, km -> scope.launch { onSetOdometer(bikeId, km) } },
                            onAddCustomPart = { bikeId, name, km ->
                                scope.launch { onAddCustomPart(bikeId, name, km) }
                            },
                            onHidePart = { bikeId, partId ->
                                scope.launch { onHidePart(bikeId, partId) }
                            },
                            onRestorePart = { bikeId, partId ->
                                scope.launch { onRestorePart(bikeId, partId) }
                            },
                            onAddService = { bikeId, partId, dateMs, odo, notes, cost ->
                                scope.launch { onAddService(bikeId, partId, dateMs, odo, notes, cost) }
                            },
                            onUpdateService = { bikeId, recordId, dateMs, odo, notes, cost ->
                                scope.launch { onUpdateService(bikeId, recordId, dateMs, odo, notes, cost) }
                            },
                            onDeleteService = { bikeId, recordId ->
                                scope.launch { onDeleteService(bikeId, recordId) }
                            },
                        )
                    }
                }
            }
        }
        composable("settings") {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Bg)
                    .safeDrawingPadding(),
            ) {
                SettingsScreen(
                    presetState = presetState,
                    onBack = { navController.popBackStack() },
                    onSelectPreset = { id -> scope.launch { onSelectPreset(id) } },
                    onSetDefault = { id -> scope.launch { onSetDefault(id) } },
                    onAddPreset = { scope.launch { onAddPreset() } },
                    onDeletePreset = { id -> scope.launch { onDeletePreset(id) } },
                    onChange = { transform ->
                        scope.launch { onUpdateSettings(transform) }
                    },
                    onReset = {
                        scope.launch { onResetSettings() }
                    },
                )
            }
        }
    }
}
