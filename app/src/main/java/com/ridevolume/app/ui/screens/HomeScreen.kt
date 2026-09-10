package com.ridevolume.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ridevolume.app.data.PresetState
import com.ridevolume.app.data.RideSettings
import com.ridevolume.app.service.RideUiState
import com.ridevolume.app.ui.theme.Accent
import com.ridevolume.app.ui.theme.Bg
import com.ridevolume.app.ui.theme.Danger
import com.ridevolume.app.ui.theme.Fg
import com.ridevolume.app.ui.theme.Muted
import com.ridevolume.app.ui.theme.Ok
import com.ridevolume.app.ui.theme.Panel

@Composable
fun HomeScreen(
    settings: RideSettings,
    presetState: PresetState,
    runtime: RideUiState,
    fineGranted: Boolean,
    backgroundGranted: Boolean,
    notificationsGranted: Boolean,
    batteryOk: Boolean,
    onToggle: () -> Unit,
    onSelectPreset: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onRefreshPermissions: () -> Unit,
) {
    val buttonColor by animateColorAsState(
        targetValue = if (runtime.isRunning) Danger else Accent,
        animationSpec = tween(250),
        label = "toggleColor",
    )
    val pulse by animateFloatAsState(
        targetValue = if (runtime.isRunning) 1f else 0.92f,
        animationSpec = tween(400),
        label = "pulse",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Bg, Panel.copy(alpha = 0.9f), Bg),
                ),
            )
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "RIDE VOLUME",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Accent,
                )
                Text(
                    text = if (runtime.isRunning) "ACTIVE" else "READY",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (runtime.isRunning) Ok else Muted,
                )
            }
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Settings",
                    tint = Fg,
                    modifier = Modifier.size(32.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            presetState.presets.forEach { preset ->
                val selected = preset.id == presetState.activePresetId
                FilterChip(
                    selected = selected,
                    onClick = { onSelectPreset(preset.id) },
                    label = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (preset.isDefault) {
                                Icon(
                                    Icons.Default.Star,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .padding(end = 2.dp),
                                )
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

        Spacer(modifier = Modifier.height(20.dp))

        TelemetryBlock(
            label = "SPEED",
            value = "%.0f".format(runtime.smoothedSpeedKmh),
            unit = "km/h",
            detail = if (runtime.waitingForStopDelay) {
                "Holding volume · stop delay"
            } else {
                "Raw %.0f km/h".format(runtime.rawSpeedKmh)
            },
        )

        Spacer(modifier = Modifier.height(16.dp))

        TelemetryBlock(
            label = "VOLUME",
            value = "${runtime.volumePercent}",
            unit = "%",
            detail = when {
                runtime.memsBoostActive ->
                    "MEMS boost · accel %.1f m/s² · GPS would be %d%%"
                        .format(runtime.forwardAccelMs2, runtime.gpsVolumePercent)
                else ->
                    "${settings.minVolumePercent}% @ ${settings.minSpeedKmh.toInt()} · " +
                        "${settings.maxVolumePercent}% @ ${settings.maxSpeedKmh.toInt()} km/h"
            },
        )

        Spacer(modifier = Modifier.height(36.dp))

        Button(
            onClick = onToggle,
            modifier = Modifier
                .size((220 * pulse).dp)
                .border(4.dp, Fg.copy(alpha = 0.2f), CircleShape),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = buttonColor,
                contentColor = if (runtime.isRunning) Fg else Bg,
            ),
        ) {
            Text(
                text = if (runtime.isRunning) "STOP" else "START",
                fontSize = 36.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "GPS speed + MEMS accel boost.\nMusic stays in Spotify / Bluetooth.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )

        if (runtime.lastError != null) {
            Spacer(modifier = Modifier.height(12.dp))
            WarningRow(text = runtime.lastError!!, actionLabel = "App settings", onAction = onOpenAppSettings)
        }

        if (!fineGranted) {
            Spacer(modifier = Modifier.height(12.dp))
            WarningRow(
                text = "Location permission required for speed.",
                actionLabel = "Grant",
                onAction = onToggle,
            )
        } else if (!backgroundGranted) {
            Spacer(modifier = Modifier.height(12.dp))
            WarningRow(
                text = "Allow “all the time” location so it works with the screen off.",
                actionLabel = "Fix",
                onAction = onOpenAppSettings,
            )
        }

        if (!notificationsGranted) {
            Spacer(modifier = Modifier.height(8.dp))
            WarningRow(
                text = "Notifications are required for background control.",
                actionLabel = "Fix",
                onAction = onOpenAppSettings,
            )
        }

        if (!batteryOk) {
            Spacer(modifier = Modifier.height(8.dp))
            WarningRow(
                text = "Disable battery optimization so Android does not pause GPS on long rides.",
                actionLabel = "Allow",
                onAction = onOpenBatterySettings,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        TextButton(onClick = onRefreshPermissions) {
            Text("Refresh permission status", color = Muted)
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun TelemetryBlock(
    label: String,
    value: String,
    unit: String,
    detail: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Panel)
            .border(1.dp, Fg.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
            .padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = Accent)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = MaterialTheme.typography.displayLarge,
                color = Fg,
            )
            Text(
                text = " $unit",
                style = MaterialTheme.typography.headlineMedium,
                color = Muted,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }
        Text(text = detail, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
}

@Composable
private fun WarningRow(
    text: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Danger.copy(alpha = 0.15f))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Default.Warning, contentDescription = null, tint = Accent)
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = Fg,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onAction) {
            Text(actionLabel, color = Accent, fontWeight = FontWeight.Bold)
        }
    }
}
