package com.ridevolume.app

import android.app.Application
import com.ridevolume.app.data.RideHistoryRepository
import com.ridevolume.app.data.SettingsRepository
import com.ridevolume.app.data.maintenance.MaintenanceRepository
import com.ridevolume.app.service.RideRuntimeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class RideVolumeApplication : Application() {
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var rideHistoryRepository: RideHistoryRepository
        private set
    lateinit var maintenanceRepository: MaintenanceRepository
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        rideHistoryRepository = RideHistoryRepository(this)
        maintenanceRepository = MaintenanceRepository(this)
        RideRuntimeState.ensureInitialized()
        appScope.launch {
            rideHistoryRepository.load()
            settingsRepository.presetState.collect { state ->
                RideRuntimeState.setActivePresetName(state.active.name)
            }
        }
    }
}
