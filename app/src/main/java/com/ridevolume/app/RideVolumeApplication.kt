package com.ridevolume.app

import android.app.Application
import com.ridevolume.app.data.SettingsRepository
import com.ridevolume.app.service.RideRuntimeState

class RideVolumeApplication : Application() {
    lateinit var settingsRepository: SettingsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        RideRuntimeState.ensureInitialized()
    }
}
