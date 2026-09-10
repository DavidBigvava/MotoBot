package com.ridevolume.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.ridevolume.app.service.RideUiState
import com.ridevolume.app.ui.theme.Accent
import com.ridevolume.app.ui.theme.Bg
import com.ridevolume.app.ui.theme.Fg
import com.ridevolume.app.ui.theme.Muted
import com.ridevolume.app.ui.theme.Ok
import com.ridevolume.app.ui.theme.Panel

@Composable
fun StatsScreen(
    runtime: RideUiState,
    onStop: () -> Unit,
) {
    val live = runtime.stats
    val finished = runtime.lastFinishedStats
    val showFinished = !runtime.isRunning && finished != null && finished.pointCount > 0
    val stats = if (runtime.isRunning) live else (finished ?: live)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "RIDE STATS",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Accent,
                )
                Text(
                    text = when {
                        runtime.isRunning -> "Live"
                        showFinished -> "Last finished"
                        else -> "Start a ride to collect stats"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = if (runtime.isRunning) Ok else Muted,
                )
            }
            if (runtime.isRunning) {
                TextButton(onClick = onStop) {
                    Text("STOP", color = Accent)
                }
            }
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
            StatRow("Points", "${stats.pointCount}")
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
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
