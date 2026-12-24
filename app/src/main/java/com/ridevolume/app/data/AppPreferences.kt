package com.ridevolume.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appPrefsStore: DataStore<Preferences> by preferencesDataStore(name = "ride_volume_app_prefs")

data class AppPrefs(
    val sunMode: Boolean = false,
    val restorePreRideVolume: Boolean = false,
    val showKawasaki: Boolean = false,
    val autoAddRideKm: Boolean = true,
    val rideKmPromptCount: Int = 0,
)

class AppPreferences(private val context: Context) {
    private object Keys {
        val sunMode = booleanPreferencesKey("sun_mode")
        val restorePreRideVolume = booleanPreferencesKey("restore_pre_ride_volume")
        val showKawasaki = booleanPreferencesKey("show_kawasaki")
        val autoAddRideKm = booleanPreferencesKey("auto_add_ride_km")
        val rideKmPromptCount = intPreferencesKey("ride_km_prompt_count")
    }

    val prefs: Flow<AppPrefs> = context.appPrefsStore.data.map { p ->
        AppPrefs(
            sunMode = p[Keys.sunMode] ?: false,
            restorePreRideVolume = p[Keys.restorePreRideVolume] ?: false,
            showKawasaki = p[Keys.showKawasaki] ?: false,
            autoAddRideKm = p[Keys.autoAddRideKm] ?: true,
            rideKmPromptCount = p[Keys.rideKmPromptCount] ?: 0,
        )
    }

    suspend fun setSunMode(enabled: Boolean) {
        context.appPrefsStore.edit { it[Keys.sunMode] = enabled }
    }

    suspend fun setRestorePreRideVolume(enabled: Boolean) {
        context.appPrefsStore.edit { it[Keys.restorePreRideVolume] = enabled }
    }

    suspend fun setShowKawasaki(enabled: Boolean) {
        context.appPrefsStore.edit { it[Keys.showKawasaki] = enabled }
    }

    suspend fun setAutoAddRideKm(enabled: Boolean) {
        context.appPrefsStore.edit { it[Keys.autoAddRideKm] = enabled }
    }

    suspend fun bumpRideKmPromptCount() {
        context.appPrefsStore.edit { prefs ->
            prefs[Keys.rideKmPromptCount] = (prefs[Keys.rideKmPromptCount] ?: 0) + 1
        }
    }
}
