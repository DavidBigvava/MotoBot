package com.ridevolume.app.data

import android.content.Context
import com.ridevolume.app.engine.RideStats
import com.ridevolume.app.engine.TrackPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max

data class SavedRide(
    val id: String,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val presetName: String,
    val stats: RideStats,
    val points: List<TrackPoint>,
)

class RideHistoryRepository(context: Context) {
    private val dir = File(context.filesDir, "rides").also { it.mkdirs() }
    private val _rides = MutableStateFlow<List<SavedRide>>(emptyList())
    val rides: StateFlow<List<SavedRide>> = _rides.asStateFlow()

    suspend fun load() = withContext(Dispatchers.IO) {
        val loaded = dir.listFiles { f -> f.extension == "json" }
            ?.mapNotNull { file -> runCatching { decode(file.readText()) }.getOrNull() }
            ?.sortedByDescending { it.endedAtMs }
            ?: emptyList()
        _rides.value = loaded
    }

    suspend fun saveRide(
        startedAtMs: Long,
        endedAtMs: Long,
        presetName: String,
        stats: RideStats,
        points: List<TrackPoint>,
    ): SavedRide? = withContext(Dispatchers.IO) {
        if (points.isEmpty() && stats.distanceMeters < 10.0) return@withContext null
        val ride = SavedRide(
            id = "ride_${UUID.randomUUID()}",
            startedAtMs = startedAtMs,
            endedAtMs = endedAtMs,
            presetName = presetName,
            stats = stats,
            points = points,
        )
        File(dir, "${ride.id}.json").writeText(encode(ride))
        _rides.value = listOf(ride) + _rides.value
        ride
    }

    suspend fun deleteRide(id: String) = withContext(Dispatchers.IO) {
        File(dir, "$id.json").delete()
        _rides.value = _rides.value.filterNot { it.id == id }
    }

    suspend fun deleteAll() = withContext(Dispatchers.IO) {
        dir.listFiles()?.forEach { it.delete() }
        _rides.value = emptyList()
    }

    private fun encode(ride: SavedRide): String {
        val points = JSONArray()
        ride.points.forEach { p ->
            points.put(
                JSONObject()
                    .put("lat", p.latitude)
                    .put("lng", p.longitude)
                    .put("spd", p.speedKmh.toDouble())
                    .put("t", p.timestampMs)
                    .put("a", p.accelMs2.toDouble()),
            )
        }
        val s = ride.stats
        return JSONObject()
            .put("id", ride.id)
            .put("startedAtMs", ride.startedAtMs)
            .put("endedAtMs", ride.endedAtMs)
            .put("presetName", ride.presetName)
            .put(
                "stats",
                JSONObject()
                    .put("distanceMeters", s.distanceMeters)
                    .put("elapsedMs", s.elapsedMs)
                    .put("movingMs", s.movingMs)
                    .put("stoppedMs", s.stoppedMs)
                    .put("stopCount", s.stopCount)
                    .put("maxSpeedKmh", s.maxSpeedKmh.toDouble())
                    .put("avgMovingSpeedKmh", s.avgMovingSpeedKmh.toDouble())
                    .put("maxAccelMs2", s.maxAccelMs2.toDouble())
                    .put("maxBrakeMs2", s.maxBrakeMs2.toDouble())
                    .put("pointCount", s.pointCount),
            )
            .put("points", points)
            .toString()
    }

    private fun decode(json: String): SavedRide {
        val o = JSONObject(json)
        val s = o.getJSONObject("stats")
        val arr = o.getJSONArray("points")
        val points = buildList {
            for (i in 0 until arr.length()) {
                val p = arr.getJSONObject(i)
                add(
                    TrackPoint(
                        latitude = p.getDouble("lat"),
                        longitude = p.getDouble("lng"),
                        speedKmh = p.getDouble("spd").toFloat(),
                        timestampMs = p.getLong("t"),
                        accelMs2 = p.optDouble("a", 0.0).toFloat(),
                    ),
                )
            }
        }
        return SavedRide(
            id = o.getString("id"),
            startedAtMs = o.getLong("startedAtMs"),
            endedAtMs = o.getLong("endedAtMs"),
            presetName = o.optString("presetName", ""),
            stats = RideStats(
                distanceMeters = s.getDouble("distanceMeters"),
                elapsedMs = s.getLong("elapsedMs"),
                movingMs = s.getLong("movingMs"),
                stoppedMs = s.getLong("stoppedMs"),
                stopCount = s.getInt("stopCount"),
                currentSpeedKmh = 0f,
                maxSpeedKmh = s.getDouble("maxSpeedKmh").toFloat(),
                avgMovingSpeedKmh = s.getDouble("avgMovingSpeedKmh").toFloat(),
                maxAccelMs2 = s.getDouble("maxAccelMs2").toFloat(),
                maxBrakeMs2 = s.getDouble("maxBrakeMs2").toFloat(),
                pointCount = s.getInt("pointCount"),
            ),
            points = points,
        )
    }
}

/**
 * Drop the trailing parked/gloves segment after the rider last moved,
 * then rebuild summary stats from the kept points.
 */
fun trimTrailingStop(
    points: List<TrackPoint>,
    stopSpeedKmh: Float,
    minStopDurationSeconds: Int,
): Pair<List<TrackPoint>, RideStats> {
    if (points.isEmpty()) return emptyList<TrackPoint>() to RideStats()

    val minStopMs = minStopDurationSeconds * 1000L
    val last = points.last()
    var cutExclusive = points.size

    // Walk backward while slow; if that trailing slow stretch is long enough, trim it.
    var i = points.lastIndex
    while (i >= 0 && points[i].speedKmh <= stopSpeedKmh) {
        i--
    }
    val firstSlowIndex = i + 1
    if (firstSlowIndex < points.size) {
        val trailingMs = last.timestampMs - points[firstSlowIndex].timestampMs
        if (trailingMs >= minStopMs || firstSlowIndex == 0 && points.last().speedKmh <= stopSpeedKmh) {
            // Keep up through last moving point (or first point if never moved).
            cutExclusive = firstSlowIndex.coerceAtLeast(1)
        }
    }

    val kept = points.subList(0, cutExclusive).toList()
    return kept to rebuildStats(kept, stopSpeedKmh, minStopDurationSeconds)
}

fun rebuildStats(
    points: List<TrackPoint>,
    stopSpeedKmh: Float,
    minStopDurationSeconds: Int,
): RideStats {
    if (points.isEmpty()) return RideStats()
    var distance = 0.0
    var movingMs = 0L
    var maxSpeed = 0f
    var maxAccel = 0f
    var maxBrake = 0f
    var stopCount = 0
    var stoppedMs = 0L
    var belowSince: Long? = null
    var inStop = false
    var stopStarted: Long? = null

    for (idx in 1 until points.size) {
        val prev = points[idx - 1]
        val cur = points[idx]
        val results = FloatArray(1)
        android.location.Location.distanceBetween(
            prev.latitude, prev.longitude, cur.latitude, cur.longitude, results,
        )
        val step = results[0].toDouble()
        if (step in 0.0..80.0) distance += step
        val dt = (cur.timestampMs - prev.timestampMs).coerceAtLeast(0L)
        if (cur.speedKmh > stopSpeedKmh) movingMs += dt
        maxSpeed = max(maxSpeed, cur.speedKmh)
        if (cur.accelMs2 > 0f) maxAccel = max(maxAccel, cur.accelMs2)
        if (cur.accelMs2 < 0f) maxBrake = max(maxBrake, abs(cur.accelMs2))
    }

    val minStopMs = minStopDurationSeconds * 1000L
    for (p in points) {
        if (p.speedKmh <= stopSpeedKmh) {
            if (belowSince == null) belowSince = p.timestampMs
            val elapsed = p.timestampMs - (belowSince ?: p.timestampMs)
            if (!inStop && elapsed >= minStopMs) {
                inStop = true
                stopCount += 1
                stopStarted = belowSince
            }
        } else {
            if (inStop) {
                val start = stopStarted ?: belowSince ?: p.timestampMs
                stoppedMs += (p.timestampMs - start).coerceAtLeast(0L)
                inStop = false
                stopStarted = null
            }
            belowSince = null
        }
    }
    // Do not add an open trailing stop — that is what end-trim removes.

    val elapsed = (points.last().timestampMs - points.first().timestampMs).coerceAtLeast(0L)
    val avg = if (movingMs > 0L) (distance / (movingMs / 1000.0) * 3.6).toFloat() else 0f
    return RideStats(
        distanceMeters = distance,
        elapsedMs = elapsed,
        movingMs = movingMs,
        stoppedMs = stoppedMs,
        stopCount = stopCount,
        currentSpeedKmh = points.last().speedKmh,
        maxSpeedKmh = maxSpeed,
        avgMovingSpeedKmh = avg,
        maxAccelMs2 = maxAccel,
        maxBrakeMs2 = maxBrake,
        pointCount = points.size,
    )
}
