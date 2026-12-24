package com.ridevolume.app

import android.app.Application
import com.ridevolume.app.data.ActiveRideStore
import com.ridevolume.app.data.AppPreferences
import com.ridevolume.app.data.RideHistoryRepository
import com.ridevolume.app.data.SettingsRepository
import com.ridevolume.app.data.maintenance.MaintenanceRepository
import com.ridevolume.app.service.MaintenanceNotifier
import com.ridevolume.app.service.RideRuntimeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class RideVolumeApplication : Application() {
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var rideHistoryRepository: RideHistoryRepository
        private set
    lateinit var maintenanceRepository: MaintenanceRepository
        private set
    lateinit var appPreferences: AppPreferences
        private set
    lateinit var activeRideStore: ActiveRideStore
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        rideHistoryRepository = RideHistoryRepository(this)
        maintenanceRepository = MaintenanceRepository(this)
        appPreferences = AppPreferences(this)
        activeRideStore = ActiveRideStore(this)
        RideRuntimeState.ensureInitialized()
        MaintenanceNotifier.ensureChannel(this)
        appScope.launch {
            rideHistoryRepository.load()
            val snapshot = activeRideStore.load()
            if (snapshot != null) {
                RideRuntimeState.restoreRunning(snapshot.presetName, snapshot.points, snapshot.stats)
            }
            settingsRepository.presetState.collect { state ->
                RideRuntimeState.setActivePresetName(state.active.name)
            }
        }
        appScope.launch {
            val bikes = maintenanceRepository.bikes.first()
            MaintenanceNotifier.notifyIfParkedDue(
                this@RideVolumeApplication,
                bikes,
                rideRunning = activeRideStore.exists(),
            )
        }
    }
}
