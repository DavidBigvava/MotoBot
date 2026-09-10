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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.ridevolume.app.data.PresetState
import com.ridevolume.app.data.RideSettings
import com.ridevolume.app.data.SettingsLimits
import com.ridevolume.app.ui.theme.Accent
import com.ridevolume.app.ui.theme.Bg
import com.ridevolume.app.ui.theme.Fg
import com.ridevolume.app.ui.theme.Muted
import com.ridevolume.app.ui.theme.Panel
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    presetState: PresetState,
    onBack: () -> Unit,
    onSelectPreset: (String) -> Unit,
    onSetDefault: (String) -> Unit,
    onAddPreset: () -> Unit,
    onDeletePreset: (String) -> Unit,
    onChange: ((RideSettings) -> RideSettings) -> Unit,
    onReset: () -> Unit,
) {
    val settings = presetState.settings
    val active = presetState.active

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
            SettingsCard(title = "Vehicle presets") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    presetState.presets.forEach { preset ->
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
                    TextButton(onClick = { onSetDefault(active.id) }) {
                        Text(if (active.isDefault) "★ Default" else "Make default", color = Accent)
                    }
                    if (presetState.presets.size > 1) {
                        TextButton(onClick = { onDeletePreset(active.id) }) {
                            Text("Delete", color = Accent)
                        }
                    }
                }
                Text(
                    text = "Each bike keeps its own volume, speed, MEMS, and delay settings.",
                    style = MaterialTheme.typography.bodyMedium,
                )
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
                    label = "Maximum volume (GPS curve)",
                    valueLabel = "${settings.maxVolumePercent}%",
                    value = settings.maxVolumePercent.toFloat(),
                    range = settings.minVolumePercent.toFloat()..SettingsLimits.volumePercent.last.toFloat(),
                    onChange = { v -> onChange { it.copy(maxVolumePercent = v.roundToInt()) } },
                )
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

            SettingsCard(title = "MEMS acceleration boost") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Enable MEMS boost", style = MaterialTheme.typography.bodyLarge, color = Fg)
                    Switch(
                        checked = settings.memsEnabled,
                        onCheckedChange = { enabled -> onChange { it.copy(memsEnabled = enabled) } },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Bg,
                            checkedTrackColor = Accent,
                        ),
                    )
                }
                SettingSlider(
                    label = "Boost starts above",
                    valueLabel = "%.1f m/s²".format(settings.memsAccelThresholdMs2),
                    value = settings.memsAccelThresholdMs2,
                    range = SettingsLimits.memsAccelThresholdMs2,
                    onChange = { v -> onChange { it.copy(memsAccelThresholdMs2 = v) } },
                )
                SettingSlider(
                    label = "Full 100% volume at",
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
                Text(
                    text = "While accelerating hard, volume rises toward 100%. When you stop accelerating, it blends back to the GPS speed curve.",
                    style = MaterialTheme.typography.bodyMedium,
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

            Button(
                onClick = onReset,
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
