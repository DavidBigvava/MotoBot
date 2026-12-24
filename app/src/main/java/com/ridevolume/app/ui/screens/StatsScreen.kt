package com.ridevolume.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.ridevolume.app.data.SavedRide
import com.ridevolume.app.service.RideUiState
import com.ridevolume.app.ui.components.LargeStopButton
import com.ridevolume.app.ui.components.TabHeaderBar
import com.ridevolume.app.ui.theme.Accent
import com.ridevolume.app.ui.theme.Bg
import com.ridevolume.app.ui.theme.Danger
import com.ridevolume.app.ui.theme.Fg
import com.ridevolume.app.ui.theme.Muted
import com.ridevolume.app.ui.theme.Ok
import com.ridevolume.app.ui.theme.Panel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun StatsScreen(
    runtime: RideUiState,
    history: List<SavedRide>,
    onStop: () -> Unit,
    onOpenRide: (SavedRide) -> Unit,
    onDeleteRide: (String) -> Unit,
    onDeleteAll: () -> Unit,
    onShareRide: (SavedRide) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val live = runtime.stats
    val finished = runtime.lastFinishedStats
    val showFinished = !runtime.isRunning && finished != null && finished.pointCount > 0
    val stats = if (runtime.isRunning) live else (finished ?: live)
    val dateFmt = SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault())
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }
    var confirmDeleteAll by remember { mutableStateOf(false) }

    val weekKm = periodKm(history, days = 7) + if (runtime.isRunning) live.distanceKm else 0.0
    val monthKm = periodKm(history, days = 30) + if (runtime.isRunning) live.distanceKm else 0.0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TabHeaderBar(title = "RIDE STATS", onOpenSettings = onOpenSettings)
        Text(
            text = when {
                runtime.isRunning -> "Live · ${runtime.activePresetName}"
                showFinished -> "Last finished · ${runtime.activePresetName}"
                else -> "Start a ride to collect stats"
            },
            style = MaterialTheme.typography.labelLarge,
            color = if (runtime.isRunning) Ok else Muted,
        )

        if (runtime.isRunning) {
            LargeStopButton(onStop = onStop)
        }

        StatsCard(title = "This week / month") {
            StatRow("This week", "%.1f km".format(weekKm))
            StatRow("This month", "%.1f km".format(monthKm))
        }

        StatsCard(title = "Distance & time") {
            StatRow("Distance", "%.2f km".format(stats.distanceKm))
            StatRow("Elapsed", formatDuration(stats.elapsedSeconds))
            StatRow("Moving", formatDuration(stats.movingSeconds))
            StatRow("Stopped", formatDuration(stats.stoppedSeconds))
            StatRow("Stops", "${stats.stopCount}")
        }

        StatsCard(title = "Speed & accel") {
            StatRow("Current", "%.0f km/h".format(stats.currentSpeedKmh))
            StatRow("Max", "%.0f km/h".format(stats.maxSpeedKmh))
            StatRow("Avg moving", "%.0f km/h".format(stats.avgMovingSpeedKmh))
            StatRow("Max accel", "%.1f m/s²".format(stats.maxAccelMs2))
            StatRow("Max brake", "%.1f m/s²".format(stats.maxBrakeMs2))
        }

        StatsCard(title = "History") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (history.isEmpty()) "No saved rides yet" else "${history.size} rides",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                )
                if (history.isNotEmpty()) {
                    TextButton(onClick = { confirmDeleteAll = true }) {
                        Text("Delete all", color = Danger)
                    }
                }
            }

            history.forEach { ride ->
                val selected = runtime.selectedHistoryRideId == ride.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) Accent.copy(alpha = 0.18f) else Bg.copy(alpha = 0.35f))
                        .clickable(enabled = !runtime.isRunning) { onOpenRide(ride) }
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = dateFmt.format(Date(ride.startedAtMs)),
                            style = MaterialTheme.typography.bodyLarge,
                            color = Fg,
                        )
                        Text(
                            text = "%.1f km · %s".format(
                                ride.stats.distanceKm,
                                formatDuration(ride.stats.elapsedSeconds),
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Muted,
                        )
                    }
                    IconButton(onClick = { onShareRide(ride) }) {
                        Icon(Icons.Default.Share, contentDescription = "Share GPX", tint = Accent)
                    }
                    IconButton(onClick = { pendingDeleteId = ride.id }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Danger)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }

    pendingDeleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text("Delete this ride?", color = Fg) },
            text = { Text("The saved trail and stats will be removed.", color = Muted) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteRide(id)
                    pendingDeleteId = null
                }) { Text("Delete", color = Danger) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) { Text("Cancel", color = Muted) }
            },
            containerColor = Panel,
        )
    }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text("Delete all rides?", color = Fg) },
            text = { Text("This cannot be undone.", color = Muted) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteAll()
                    confirmDeleteAll = false
                }) { Text("Delete all", color = Danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAll = false }) { Text("Cancel", color = Muted) }
            },
            containerColor = Panel,
        )
    }
}

private fun periodKm(history: List<SavedRide>, days: Int): Double {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, -days)
    val cutoff = cal.timeInMillis
    return history.filter { it.endedAtMs >= cutoff }.sumOf { it.stats.distanceKm }
}

@Composable
private fun StatsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Panel)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = title, style = MaterialTheme.typography.titleLarge, color = Accent)
        content()
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Muted)
        Text(value, style = MaterialTheme.typography.labelLarge, color = Fg)
    }
}

private fun formatDuration(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0L)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}
