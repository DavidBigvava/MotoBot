package com.ridevolume.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.ridevolume.app.data.AppPrefs
import com.ridevolume.app.data.PresetState
import com.ridevolume.app.data.RideSettings
import com.ridevolume.app.data.SettingsLimits
import com.ridevolume.app.ui.theme.Accent
import com.ridevolume.app.ui.theme.Bg
import com.ridevolume.app.ui.theme.Danger
import com.ridevolume.app.ui.theme.Fg
import com.ridevolume.app.ui.theme.Muted
import com.ridevolume.app.ui.theme.Panel
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    presetState: PresetState,
    appPrefs: AppPrefs,
    calibratingMems: Boolean,
    onBack: () -> Unit,
    onSelectPreset: (String) -> Unit,
    onSetDefault: (String) -> Unit,
    onAddPreset: () -> Unit,
    onDeletePreset: (String) -> Unit,
    onRenamePreset: (String, String) -> Unit,
    onChange: ((RideSettings) -> RideSettings) -> Unit,
    onReset: () -> Unit,
    onSunMode: (Boolean) -> Unit,
    onRestoreVolume: (Boolean) -> Unit,
    onShowKawasaki: (Boolean) -> Unit,
    onAutoAddRideKm: (Boolean) -> Unit,
    onCalibrateMems: () -> Unit,
    onExport: () -> Unit,
) {
    val settings = presetState.settings
    val active = presetState.active
    var advanced by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var renameOpen by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf(active.name) }

    val visiblePresets = presetState.presets.filter { preset ->
        preset.id != "preset_kawasaki" || appPrefs.showKawasaki || preset.id == presetState.activePresetId
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg),
    ) {
        TopAppBar(
            title = { Text("Settings · ${active.name}", color = Fg) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Fg,
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Bg,
                titleContentColor = Fg,
            ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SettingsCard(title = "Display") {
                ToggleRow("Sun mode", appPrefs.sunMode, onSunMode)
                Text(
                    "Sun mode brightens secondary text and switches the map to light tiles.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            SettingsCard(title = "Vehicle presets") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    visiblePresets.forEach { preset ->
                        FilterChip(
                            selected = preset.id == presetState.activePresetId,
                            onClick = { onSelectPreset(preset.id) },
                            label = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (preset.isDefault) {
                                        Icon(Icons.Default.Star, null, Modifier.padding(end = 2.dp))
                                    }
                                    Text(preset.name)
                                }
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Accent,
                                selectedLabelColor = Bg,
                                containerColor = Panel,
                                labelColor = Fg,
                            ),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onAddPreset) {
                        Text("Add bike", color = Accent)
                    }
                    TextButton(onClick = {
                        renameText = active.name
                        renameOpen = true
                    }) {
                        Text("Rename", color = Accent)
                    }
                    TextButton(onClick = { onSetDefault(active.id) }) {
                        Text(if (active.isDefault) "★ Default" else "Make default", color = Accent)
                    }
                    if (presetState.presets.size > 1) {
                        TextButton(onClick = { confirmDelete = true }) {
                            Text("Delete", color = Danger)
                        }
                    }
                }
                ToggleRow("Show Kawasaki Ninja 400", appPrefs.showKawasaki, onShowKawasaki)
            }

            SettingsCard(title = "Volume range") {
                SettingSlider(
                    label = "Minimum volume",
                    valueLabel = "${settings.minVolumePercent}%",
                    value = settings.minVolumePercent.toFloat(),
                    range = SettingsLimits.volumePercent.first.toFloat()..settings.maxVolumePercent.toFloat(),
                    onChange = { v -> onChange { it.copy(minVolumePercent = v.roundToInt()) } },
                )
                SettingSlider(
                    label = "Maximum volume",
                    valueLabel = "${settings.maxVolumePercent}%",
                    value = settings.maxVolumePercent.toFloat(),
                    range = settings.minVolumePercent.toFloat()..SettingsLimits.volumePercent.last.toFloat(),
                    onChange = { v -> onChange { it.copy(maxVolumePercent = v.roundToInt()) } },
                )
                ToggleRow("Restore volume on Stop", appPrefs.restorePreRideVolume, onRestoreVolume)
            }

            SettingsCard(title = "Speed triggers (km/h)") {
                SettingSlider(
                    label = "Speed for minimum volume",
                    valueLabel = "${settings.minSpeedKmh.roundToInt()} km/h",
                    value = settings.minSpeedKmh,
                    range = 0f..(settings.maxSpeedKmh - 1f).coerceAtLeast(1f),
                    onChange = { v -> onChange { it.copy(minSpeedKmh = v) } },
                )
                SettingSlider(
                    label = "Speed for maximum volume",
                    valueLabel = "${settings.maxSpeedKmh.roundToInt()} km/h",
                    value = settings.maxSpeedKmh,
                    range = (settings.minSpeedKmh + 1f)..SettingsLimits.speedKmh.endInclusive,
                    onChange = { v -> onChange { it.copy(maxSpeedKmh = v) } },
                )
            }

            SettingsCard(title = "Stop / slow-down delay") {
                SettingSlider(
                    label = "Delay before dropping to minimum",
                    valueLabel = "${settings.stopDelaySeconds}s",
                    value = settings.stopDelaySeconds.toFloat(),
                    range = SettingsLimits.stopDelaySeconds.first.toFloat()..
                        SettingsLimits.stopDelaySeconds.last.toFloat(),
                    steps = SettingsLimits.stopDelaySeconds.last - SettingsLimits.stopDelaySeconds.first - 1,
                    onChange = { v -> onChange { it.copy(stopDelaySeconds = v.roundToInt()) } },
                )
            }

            SettingsCard(title = "MEMS acceleration boost") {
                ToggleRow("Enable MEMS boost", settings.memsEnabled) { enabled ->
                    onChange { it.copy(memsEnabled = enabled) }
                }
                Button(
                    onClick = onCalibrateMems,
                    enabled = !calibratingMems,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg),
                ) {
                    Text(if (calibratingMems) "Hold still…" else "Calibrate MEMS (sit still)")
                }
                Text(
                    "Sit still on the parked scooter. Calibration raises the boost threshold above handlebar noise.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            SettingsCard(title = "Care") {
                ToggleRow("Add ride km to odometer", appPrefs.autoAddRideKm, onAutoAddRideKm)
            }

            TextButton(onClick = { advanced = !advanced }) {
                Text(if (advanced) "Hide advanced" else "Advanced", color = Accent)
            }

            if (advanced) {
                SettingsCard(title = "MEMS thresholds") {
                    SettingSlider(
                        label = "Boost starts above",
                        valueLabel = "%.1f m/s²".format(settings.memsAccelThresholdMs2),
                        value = settings.memsAccelThresholdMs2,
                        range = SettingsLimits.memsAccelThresholdMs2,
                        onChange = { v -> onChange { it.copy(memsAccelThresholdMs2 = v) } },
                    )
                    SettingSlider(
                        label = "Full boost at",
                        valueLabel = "%.1f m/s²".format(settings.memsFullBoostAccelMs2),
                        value = settings.memsFullBoostAccelMs2,
                        range = SettingsLimits.memsFullBoostAccelMs2,
                        onChange = { v -> onChange { it.copy(memsFullBoostAccelMs2 = v) } },
                    )
                    SettingSlider(
                        label = "Blend back to GPS",
                        valueLabel = "${settings.memsBlendBackMs} ms",
                        value = settings.memsBlendBackMs.toFloat(),
                        range = SettingsLimits.memsBlendBackMs.first.toFloat()..
                            SettingsLimits.memsBlendBackMs.last.toFloat(),
                        onChange = { v -> onChange { it.copy(memsBlendBackMs = v.roundToInt()) } },
                    )
                }

                SettingsCard(title = "Smoothing & GPS") {
                    SettingSlider(
                        label = "GPS smoothing",
                        valueLabel = "${settings.smoothingPercent}%",
                        value = settings.smoothingPercent.toFloat(),
                        range = SettingsLimits.smoothingPercent.first.toFloat()..
                            SettingsLimits.smoothingPercent.last.toFloat(),
                        onChange = { v -> onChange { it.copy(smoothingPercent = v.roundToInt()) } },
                    )
                    Text("GPS update rate", style = MaterialTheme.typography.titleLarge, color = Fg)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingsLimits.updateIntervalMsOptions.forEach { ms ->
                            FilterChip(
                                selected = settings.updateIntervalMs == ms,
                                onClick = { onChange { it.copy(updateIntervalMs = ms) } },
                                label = { Text("${ms / 1000f}s") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Accent,
                                    selectedLabelColor = Bg,
                                    containerColor = Panel,
                                    labelColor = Fg,
                                ),
                            )
                        }
                    }
                }

                SettingsCard(title = "Ride stats / map trail") {
                    SettingSlider(
                        label = "Stop speed threshold",
                        valueLabel = "%.0f km/h".format(settings.stopSpeedKmh),
                        value = settings.stopSpeedKmh,
                        range = SettingsLimits.stopSpeedKmh,
                        onChange = { v -> onChange { it.copy(stopSpeedKmh = v) } },
                    )
                    SettingSlider(
                        label = "Min stop duration",
                        valueLabel = "${settings.minStopDurationSeconds}s",
                        value = settings.minStopDurationSeconds.toFloat(),
                        range = SettingsLimits.minStopDurationSeconds.first.toFloat()..
                            SettingsLimits.minStopDurationSeconds.last.toFloat(),
                        onChange = { v -> onChange { it.copy(minStopDurationSeconds = v.roundToInt()) } },
                    )
                    SettingSlider(
                        label = "Trail accel color sensitivity",
                        valueLabel = "%.1f".format(settings.accelColorSensitivity),
                        value = settings.accelColorSensitivity,
                        range = SettingsLimits.accelColorSensitivity,
                        onChange = { v -> onChange { it.copy(accelColorSensitivity = v) } },
                    )
                }
            }

            Button(
                onClick = onExport,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Accent),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("Export Care + rides")
            }

            Button(
                onClick = { confirmReset = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Accent),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("Reset this bike’s settings to defaults")
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset settings?", color = Fg) },
            text = { Text("This bike’s volume and speed settings return to defaults.", color = Muted) },
            confirmButton = {
                TextButton(onClick = {
                    onReset()
                    confirmReset = false
                }) { Text("Reset", color = Danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("Cancel", color = Muted) }
            },
            containerColor = Panel,
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${active.name}?", color = Fg) },
            text = { Text("This preset and its settings will be removed.", color = Muted) },
            confirmButton = {
                TextButton(onClick = {
                    onDeletePreset(active.id)
                    confirmDelete = false
                }) { Text("Delete", color = Danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = Muted) }
            },
            containerColor = Panel,
        )
    }

    if (renameOpen) {
        AlertDialog(
            onDismissRequest = { renameOpen = false },
            title = { Text("Rename bike", color = Fg) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Accent,
                        unfocusedBorderColor = Muted.copy(alpha = 0.4f),
                        focusedTextColor = Fg,
                        unfocusedTextColor = Fg,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRenamePreset(active.id, renameText)
                    renameOpen = false
                }) { Text("Save", color = Accent) }
            },
            dismissButton = {
                TextButton(onClick = { renameOpen = false }) { Text("Cancel", color = Muted) }
            },
            containerColor = Panel,
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Fg, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Bg,
                checkedTrackColor = Accent,
            ),
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Panel)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(text = title, style = MaterialTheme.typography.headlineMedium, color = Accent)
        content()
    }
}

@Composable
private fun SettingSlider(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyLarge, color = Fg)
            Text(text = valueLabel, style = MaterialTheme.typography.labelLarge, color = Accent)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = Accent,
                activeTrackColor = Accent,
                inactiveTrackColor = Muted.copy(alpha = 0.35f),
            ),
        )
    }
}
