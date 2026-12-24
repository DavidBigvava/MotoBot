package com.ridevolume.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ridevolume.app.RideVolumeApplication
import com.ridevolume.app.audio.MediaVolumeController
import com.ridevolume.app.data.AppPrefs
import com.ridevolume.app.data.PresetState
import com.ridevolume.app.data.RideExport
import com.ridevolume.app.data.SavedRide
import com.ridevolume.app.data.defaultPresets
import com.ridevolume.app.data.maintenance.BikeMaintenanceState
import com.ridevolume.app.data.maintenance.MaintenanceBikeId
import com.ridevolume.app.data.maintenance.overdueCount
import com.ridevolume.app.engine.MemsCalibrator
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
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RideRuntimeState.seedVolume(MediaVolumeController(this).currentPercent())
        SpeedVolumeService.resumeIfNeeded(this)
        enableEdgeToEdge()
        val startFromTile = intent?.getBooleanExtra(EXTRA_START_RIDE, false) == true
        setContent {
            val app = application as RideVolumeApplication
            val appPrefs by app.appPreferences.prefs.collectAsStateWithLifecycle(initialValue = AppPrefs())
            val runtime by RideRuntimeState.state.collectAsStateWithLifecycle()
            val view = LocalView.current
            LaunchedEffect(runtime.isRunning) {
                if (runtime.isRunning) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
            LaunchedEffect(appPrefs.sunMode) {
                val lp = window.attributes
                lp.screenBrightness = if (appPrefs.sunMode) 1f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = lp
                view.keepScreenOn = runtime.isRunning
            }
            RideVolumeTheme(sunMode = appPrefs.sunMode) {
                RideVolumeApp(
                    presetStateFlow = app.settingsRepository.presetState,
                    historyFlow = app.rideHistoryRepository.rides,
                    maintenanceFlow = app.maintenanceRepository.bikes,
                    appPrefsFlow = app.appPreferences.prefs,
                    startFromTile = startFromTile,
                    onSelectPreset = { id -> app.settingsRepository.setActivePreset(id) },
                    onSetDefault = { id -> app.settingsRepository.setDefaultPreset(id) },
                    onAddPreset = {
                        app.settingsRepository.addPreset(
                            name = "Bike ${System.currentTimeMillis() % 1000}",
                            copyFromActive = true,
                        )
                    },
                    onDeletePreset = { id -> app.settingsRepository.deletePreset(id) },
                    onRenamePreset = { id, name -> app.settingsRepository.renamePreset(id, name) },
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
                    onSunMode = { app.appPreferences.setSunMode(it) },
                    onRestoreVolume = { app.appPreferences.setRestorePreRideVolume(it) },
                    onShowKawasaki = { app.appPreferences.setShowKawasaki(it) },
                    onAutoAddRideKm = { app.appPreferences.setAutoAddRideKm(it) },
                    onCalibrateMems = {
                        val threshold = MemsCalibrator.calibrateSitStill(this)
                        app.settingsRepository.updateActiveSettings {
                            it.copy(memsAccelThresholdMs2 = threshold)
                        }
                    },
                    onExport = { bikes, rides -> shareExport(bikes, rides) },
                    onShareRide = { ride -> shareRideGpx(ride) },
                    onStartRide = { startRideService() },
                    onStopRide = { SpeedVolumeService.stop(this) },
                    onPauseAuto = { SpeedVolumeService.pauseAuto(this) },
                    onResumeAuto = { SpeedVolumeService.resumeAuto(this) },
                    openBatterySettings = { openBatteryOptimizationSettings() },
                    openAppSettings = { openAppSettingsScreen() },
                    openAutostart = { openHyperOsAutostart() },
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Tile opens the activity; start still goes through the permission checklist.
    }

    private fun startRideService() {
        SpeedVolumeService.start(this)
    }

    override fun onResume() {
        super.onResume()
        if (!RideRuntimeState.state.value.isRunning) {
            RideRuntimeState.seedVolume(MediaVolumeController(this).currentPercent())
        }
        SpeedVolumeService.resumeIfNeeded(this)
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

    private fun openHyperOsAutostart() {
        val candidates = listOf(
            Intent().setClassName(
                "com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity",
            ),
            Intent("miui.intent.action.OP_AUTO_START").addCategory(Intent.CATEGORY_DEFAULT),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
            },
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(packageManager) != null) {
                startActivity(intent)
                return
            }
        }
        openAppSettingsScreen()
    }

    private fun shareExport(
        bikes: Map<String, BikeMaintenanceState>,
        rides: List<SavedRide>,
    ) {
        val dir = File(cacheDir, "exports").also { it.mkdirs() }
        val file = File(dir, "motorcycle-export.json")
        file.writeText(RideExport.careAndRidesJson(bikes, rides))
        shareFile(file, "application/json")
    }

    private fun shareRideGpx(ride: SavedRide) {
        val dir = File(cacheDir, "exports").also { it.mkdirs() }
        val file = File(dir, "${ride.id}.gpx")
        file.writeText(RideExport.rideToGpx(ride))
        shareFile(file, "application/gpx+xml")
    }

    private fun shareFile(file: File, mime: String) {
        val uri = FileProvider.getUriForFile(this, "$packageName.files", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, "Share"))
    }

    companion object {
        const val EXTRA_START_RIDE = "start_ride"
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
    appPrefsFlow: Flow<AppPrefs>,
    startFromTile: Boolean,
    onSelectPreset: suspend (String) -> Unit,
    onSetDefault: suspend (String) -> Unit,
    onAddPreset: suspend () -> Unit,
    onDeletePreset: suspend (String) -> Unit,
    onRenamePreset: suspend (String, String) -> Unit,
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
    onSunMode: suspend (Boolean) -> Unit,
    onRestoreVolume: suspend (Boolean) -> Unit,
    onShowKawasaki: suspend (Boolean) -> Unit,
    onAutoAddRideKm: suspend (Boolean) -> Unit,
    onCalibrateMems: suspend () -> Unit,
    onExport: (Map<String, BikeMaintenanceState>, List<SavedRide>) -> Unit,
    onShareRide: (SavedRide) -> Unit,
    onStartRide: () -> Unit,
    onStopRide: () -> Unit,
    onPauseAuto: () -> Unit,
    onResumeAuto: () -> Unit,
    openBatterySettings: () -> Unit,
    openAppSettings: () -> Unit,
    openAutostart: () -> Unit,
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
    val appPrefs by appPrefsFlow.collectAsStateWithLifecycle(initialValue = AppPrefs())
    val runtime by RideRuntimeState.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var fineGranted by remember { mutableStateOf(hasFineLocation()) }
    var backgroundGranted by remember { mutableStateOf(hasBackgroundLocation()) }
    var notificationsGranted by remember { mutableStateOf(hasNotifications()) }
    var batteryOk by remember { mutableStateOf(isIgnoringBatteryOptimizations()) }
    var pendingStart by remember { mutableStateOf(false) }
    var pendingBackgroundThenStart by remember { mutableStateOf(false) }
    var calibratingMems by remember { mutableStateOf(false) }
    var tileStartConsumed by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        fineGranted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true || hasFineLocation()
        notificationsGranted =
            result[Manifest.permission.POST_NOTIFICATIONS] != false && hasNotifications()
        if (pendingStart && fineGranted) {
            pendingStart = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !hasBackgroundLocation()) {
                pendingBackgroundThenStart = true
            } else {
                onStartRide()
            }
        }
    }

    val backgroundLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        backgroundGranted = hasBackgroundLocation()
        if (pendingBackgroundThenStart) {
            pendingBackgroundThenStart = false
            onStartRide()
        }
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !backgroundGranted) {
            pendingBackgroundThenStart = true
            backgroundLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            return
        }
        onStartRide()
    }

    LaunchedEffect(pendingBackgroundThenStart, fineGranted) {
        if (pendingBackgroundThenStart && fineGranted &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !hasBackgroundLocation()
        ) {
            backgroundLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        }
    }

    LaunchedEffect(startFromTile) {
        if (startFromTile && !tileStartConsumed && !runtime.isRunning) {
            tileStartConsumed = true
            requestStart()
        }
    }

    fun toggleRide() {
        if (runtime.isRunning) onStopRide() else requestStart()
    }

    val careBadge = MaintenanceBikeId.entries.sumOf { bike ->
        val state = maintenance[bike.name] ?: return@sumOf 0
        overdueCount(bike, state)
    }

    NavHost(navController = navController, startDestination = "main") {
        composable("main") {
            val tabs = MainTab.entries
            val pagerState = rememberPagerState(pageCount = { tabs.size })
            val lockSwipe = runtime.isRunning || pagerState.currentPage == MainTab.Map.ordinal
            Scaffold(
                containerColor = Bg,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Bg)
                    .safeDrawingPadding(),
                bottomBar = {
                    Column {
                        NavigationBar(containerColor = Panel, contentColor = Fg) {
                            tabs.forEachIndexed { index, tab ->
                                NavigationBarItem(
                                    selected = pagerState.currentPage == index,
                                    onClick = {
                                        scope.launch { pagerState.animateScrollToPage(index) }
                                    },
                                    icon = {
                                        if (tab == MainTab.Care && careBadge > 0) {
                                            BadgedBox(badge = { Badge { Text("$careBadge") } }) {
                                                Icon(tab.icon, contentDescription = tab.label)
                                            }
                                        } else {
                                            Icon(tab.icon, contentDescription = tab.label)
                                        }
                                    },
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
                    }
                },
            ) { padding ->
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    beyondViewportPageCount = 1,
                    userScrollEnabled = !lockSwipe,
                ) { page ->
                    when (tabs[page]) {
                        MainTab.Volume -> HomeScreen(
                            settings = presetState.settings,
                            bikeName = presetState.active.name,
                            runtime = runtime,
                            sunMode = appPrefs.sunMode,
                            fineGranted = fineGranted,
                            backgroundGranted = backgroundGranted,
                            notificationsGranted = notificationsGranted,
                            batteryOk = batteryOk,
                            onToggle = { toggleRide() },
                            onPauseAuto = onPauseAuto,
                            onResumeAuto = onResumeAuto,
                            onToggleSunMode = { scope.launch { onSunMode(!appPrefs.sunMode) } },
                            onOpenSettings = { navController.navigate("settings") },
                            onOpenBatterySettings = {
                                openBatterySettings()
                                batteryOk = isIgnoringBatteryOptimizations()
                            },
                            onOpenAppSettings = openAppSettings,
                            onOpenAutostart = openAutostart,
                        )
                        MainTab.Map -> MapScreen(
                            runtime = runtime,
                            settings = presetState.settings,
                            sunMode = appPrefs.sunMode,
                            onStop = onStopRide,
                            onOpenSettings = { navController.navigate("settings") },
                        )
                        MainTab.Stats -> StatsScreen(
                            runtime = runtime,
                            history = history,
                            onStop = onStopRide,
                            onOpenRide = { ride ->
                                if (!runtime.isRunning) {
                                    RideRuntimeState.selectHistoryRide(ride)
                                    scope.launch { pagerState.animateScrollToPage(MainTab.Map.ordinal) }
                                }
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
                            onShareRide = onShareRide,
                            onOpenSettings = { navController.navigate("settings") },
                        )
                        MainTab.Care -> MaintenanceScreen(
                            bikes = maintenance,
                            activePresetId = presetState.activePresetId,
                            showKawasaki = appPrefs.showKawasaki,
                            rideRunning = runtime.isRunning,
                            lastRideKmAdded = runtime.lastRideKmAdded,
                            onSelectBike = { bike ->
                                scope.launch { onSelectPreset(bike.presetId) }
                            },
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
                            onStopRide = onStopRide,
                            onOpenSettings = { navController.navigate("settings") },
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
                    appPrefs = appPrefs,
                    calibratingMems = calibratingMems,
                    onBack = { navController.popBackStack() },
                    onSelectPreset = { id -> scope.launch { onSelectPreset(id) } },
                    onSetDefault = { id -> scope.launch { onSetDefault(id) } },
                    onAddPreset = { scope.launch { onAddPreset() } },
                    onDeletePreset = { id -> scope.launch { onDeletePreset(id) } },
                    onRenamePreset = { id, name -> scope.launch { onRenamePreset(id, name) } },
                    onChange = { transform ->
                        scope.launch { onUpdateSettings(transform) }
                    },
                    onReset = {
                        scope.launch { onResetSettings() }
                    },
                    onSunMode = { scope.launch { onSunMode(it) } },
                    onRestoreVolume = { scope.launch { onRestoreVolume(it) } },
                    onShowKawasaki = { scope.launch { onShowKawasaki(it) } },
                    onAutoAddRideKm = { scope.launch { onAutoAddRideKm(it) } },
                    onCalibrateMems = {
                        scope.launch {
                            calibratingMems = true
                            onCalibrateMems()
                            calibratingMems = false
                        }
                    },
                    onExport = { onExport(maintenance, history) },
                )
            }
        }
    }
}
