package com.ridevolume.app.ui.screens

import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ridevolume.app.data.RideSettings
import com.ridevolume.app.service.GpsFixStatus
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
    bikeName: String,
    runtime: RideUiState,
    sunMode: Boolean,
    fineGranted: Boolean,
    backgroundGranted: Boolean,
    notificationsGranted: Boolean,
    batteryOk: Boolean,
    onToggle: () -> Unit,
    onPauseAuto: () -> Unit,
    onResumeAuto: () -> Unit,
    onToggleSunMode: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenAutostart: () -> Unit,
) {
    val buttonColor by animateColorAsState(
        targetValue = if (runtime.isRunning) Danger else Accent,
        animationSpec = tween(250),
        label = "toggleColor",
    )
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val checklistNeeded = !fineGranted || !backgroundGranted || !notificationsGranted || !batteryOk

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Bg, Panel.copy(alpha = 0.9f), Bg),
                ),
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bikeName.uppercase(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Accent,
                )
                Text(
                    text = if (runtime.isRunning) "ACTIVE" else "READY",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (runtime.isRunning) Ok else Muted,
                )
            }
            IconButton(onClick = onToggleSunMode, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = if (sunMode) Icons.Default.NightsStay else Icons.Default.WbSunny,
                    contentDescription = if (sunMode) "Night mode" else "Sun mode",
                    tint = Accent,
                    modifier = Modifier.size(28.dp),
                )
            }
            IconButton(onClick = onOpenSettings, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Settings",
                    tint = Fg,
                    modifier = Modifier.size(28.dp),
                )
            }
        }

        if (landscape) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CompactHud(runtime = runtime, settings = settings)
                    Spacer(Modifier.height(10.dp))
                    RideSideControls(
                        runtime = runtime,
                        onPauseAuto = onPauseAuto,
                        onResumeAuto = onResumeAuto,
                    )
                    if (!runtime.isRunning && checklistNeeded) {
                        Spacer(Modifier.height(10.dp))
                        PreRideChecklist(
                            fineGranted = fineGranted,
                            backgroundGranted = backgroundGranted,
                            notificationsGranted = notificationsGranted,
                            batteryOk = batteryOk,
                            lastError = runtime.lastError,
                            onGrant = onToggle,
                            onOpenAppSettings = onOpenAppSettings,
                            onOpenBatterySettings = onOpenBatterySettings,
                            onOpenAutostart = onOpenAutostart,
                        )
                    }
                }
                StartStopButton(
                    running = runtime.isRunning,
                    color = buttonColor,
                    onToggle = onToggle,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!runtime.isRunning && checklistNeeded) {
                    PreRideChecklist(
                        fineGranted = fineGranted,
                        backgroundGranted = backgroundGranted,
                        notificationsGranted = notificationsGranted,
                        batteryOk = batteryOk,
                        lastError = runtime.lastError,
                        onGrant = onToggle,
                        onOpenAppSettings = onOpenAppSettings,
                        onOpenBatterySettings = onOpenBatterySettings,
                        onOpenAutostart = onOpenAutostart,
                    )
                    Spacer(Modifier.height(12.dp))
                } else if (runtime.lastError != null) {
                    WarningRow(
                        text = runtime.lastError!!,
                        actionLabel = "App settings",
                        onAction = onOpenAppSettings,
                    )
                    Spacer(Modifier.height(12.dp))
                }

                CompactHud(runtime = runtime, settings = settings)
                Spacer(Modifier.height(12.dp))
                RideSideControls(
                    runtime = runtime,
                    onPauseAuto = onPauseAuto,
                    onResumeAuto = onResumeAuto,
                )
            }

            Spacer(Modifier.height(8.dp))
            StartStopButton(
                running = runtime.isRunning,
                color = buttonColor,
                onToggle = onToggle,
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun CompactHud(
    runtime: RideUiState,
    settings: RideSettings,
) {
    val gpsLabel = when (runtime.gpsStatus) {
        GpsFixStatus.Waiting -> "GPS waiting"
        GpsFixStatus.Weak -> "GPS weak"
        GpsFixStatus.Ok -> "GPS OK"
    }
    val gpsColor = when (runtime.gpsStatus) {
        GpsFixStatus.Waiting -> Accent
        GpsFixStatus.Weak -> Danger
        GpsFixStatus.Ok -> Ok
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Panel)
            .border(1.dp, Fg.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom,
        ) {
            HudMetric(
                label = "SPEED",
                value = "%.0f".format(runtime.smoothedSpeedKmh),
                unit = "km/h",
            )
            HudMetric(
                label = "VOLUME",
                value = "${runtime.volumePercent}",
                unit = "%",
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = gpsLabel + (runtime.gpsAccuracyM?.let { " · ±%.0f m".format(it) } ?: ""),
            style = MaterialTheme.typography.bodyMedium,
            color = gpsColor,
        )
        val detail = when {
            runtime.autoVolumePaused -> "Auto volume paused"
            runtime.volumeHoldActive -> "Holding your volume"
            runtime.waitingForStopDelay -> "Holding volume · stop delay"
            runtime.memsBoostActive -> "MEMS boost"
            runtime.isRunning && !runtime.musicPlaying -> "No music playing on STREAM_MUSIC"
            else -> "${settings.minVolumePercent}% @ ${settings.minSpeedKmh.toInt()} · " +
                "${settings.maxVolumePercent}% @ ${settings.maxSpeedKmh.toInt()} km/h"
        }
        Text(text = detail, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        if (runtime.isRunning) {
            Text(
                text = "%.1f km".format(runtime.stats.distanceKm),
                style = MaterialTheme.typography.labelLarge,
                color = Fg,
            )
        }
    }
}

@Composable
private fun HudMetric(label: String, value: String, unit: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = Accent)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(text = value, style = MaterialTheme.typography.displayLarge, color = Fg)
            Text(
                text = " $unit",
                style = MaterialTheme.typography.headlineMedium,
                color = Muted,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }
    }
}

@Composable
private fun RideSideControls(
    runtime: RideUiState,
    onPauseAuto: () -> Unit,
    onResumeAuto: () -> Unit,
) {
    if (!runtime.isRunning) return
    Button(
        onClick = if (runtime.autoVolumePaused) onResumeAuto else onPauseAuto,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (runtime.autoVolumePaused) Accent else Panel,
            contentColor = if (runtime.autoVolumePaused) Bg else Fg,
        ),
    ) {
        Text(
            text = if (runtime.autoVolumePaused) "RESUME AUTO" else "PAUSE AUTO",
            fontSize = 18.sp,
            fontWeight = FontWeight.Black,
        )
    }
}

@Composable
private fun StartStopButton(
    running: Boolean,
    color: androidx.compose.ui.graphics.Color,
    onToggle: () -> Unit,
) {
    Button(
        onClick = onToggle,
        modifier = Modifier
            .size(220.dp)
            .border(4.dp, Fg.copy(alpha = 0.2f), CircleShape),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = color,
            contentColor = Bg,
        ),
    ) {
        Text(
            text = if (running) "STOP" else "START",
            fontSize = 36.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PreRideChecklist(
    fineGranted: Boolean,
    backgroundGranted: Boolean,
    notificationsGranted: Boolean,
    batteryOk: Boolean,
    lastError: String?,
    onGrant: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAutostart: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Before you ride", style = MaterialTheme.typography.titleLarge, color = Accent)
        if (lastError != null) {
            WarningRow(text = lastError, actionLabel = "App settings", onAction = onOpenAppSettings)
        }
        if (!fineGranted) {
            WarningRow(
                text = "Location permission required for speed.",
                actionLabel = "Grant",
                onAction = onGrant,
            )
        }
        if (!backgroundGranted) {
            WarningRow(
                text = "Allow “all the time” location before relying on screen-off tracking.",
                actionLabel = "Fix",
                onAction = onOpenAppSettings,
            )
        }
        if (!notificationsGranted) {
            WarningRow(
                text = "Notifications keep the ride alive in the background.",
                actionLabel = "Fix",
                onAction = onOpenAppSettings,
            )
        }
        if (!batteryOk) {
            WarningRow(
                text = "Set battery to Unrestricted / No restrictions.",
                actionLabel = "Allow",
                onAction = onOpenBatterySettings,
            )
        }
        WarningRow(
            text = "POCO / HyperOS: turn on Autostart and lock the app in Recents.",
            actionLabel = "Open",
            onAction = onOpenAutostart,
        )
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
        Button(
            onClick = onAction,
            modifier = Modifier.height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg),
        ) {
            Text(actionLabel, fontWeight = FontWeight.Bold)
        }
    }
}
