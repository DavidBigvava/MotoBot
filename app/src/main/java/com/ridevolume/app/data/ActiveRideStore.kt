package com.ridevolume.app.data

import android.content.Context
import com.ridevolume.app.engine.RideStats
import com.ridevolume.app.engine.TrackPoint
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class ActiveRideSnapshot(
    val startedAtMs: Long,
    val presetName: String,
    val presetId: String,
    val preRideVolumePercent: Int,
    val points: List<TrackPoint>,
    val stats: RideStats,
)

/**
 * Persists an in-progress ride so a sticky service restart can resume
 * instead of wiping the unsaved trail.
 */
class ActiveRideStore(context: Context) {
    private val file = File(context.filesDir, "active_ride.json")

    @Synchronized
    fun save(snapshot: ActiveRideSnapshot) {
        file.writeText(encode(snapshot))
    }

    @Synchronized
    fun load(): ActiveRideSnapshot? {
        if (!file.exists()) return null
        return runCatching { decode(file.readText()) }.getOrNull()
    }

    @Synchronized
    fun clear() {
        if (file.exists()) file.delete()
    }

    fun exists(): Boolean = file.exists()

    private fun encode(snapshot: ActiveRideSnapshot): String {
        val points = JSONArray()
        snapshot.points.forEach { p ->
            points.put(
                JSONObject()
                    .put("lat", p.latitude)
                    .put("lng", p.longitude)
                    .put("spd", p.speedKmh.toDouble())
                    .put("t", p.timestampMs)
                    .put("a", p.accelMs2.toDouble()),
            )
        }
        val s = snapshot.stats
        return JSONObject()
            .put("startedAtMs", snapshot.startedAtMs)
            .put("presetName", snapshot.presetName)
            .put("presetId", snapshot.presetId)
            .put("preRideVolumePercent", snapshot.preRideVolumePercent)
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

    private fun decode(json: String): ActiveRideSnapshot {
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
        return ActiveRideSnapshot(
            startedAtMs = o.getLong("startedAtMs"),
            presetName = o.optString("presetName", ""),
            presetId = o.optString("presetId", ""),
            preRideVolumePercent = o.optInt("preRideVolumePercent", 50),
            points = points,
            stats = RideStats(
                distanceMeters = s.optDouble("distanceMeters", 0.0),
                elapsedMs = s.optLong("elapsedMs", 0L),
                movingMs = s.optLong("movingMs", 0L),
                stoppedMs = s.optLong("stoppedMs", 0L),
                stopCount = s.optInt("stopCount", 0),
                currentSpeedKmh = points.lastOrNull()?.speedKmh ?: 0f,
                maxSpeedKmh = s.optDouble("maxSpeedKmh", 0.0).toFloat(),
                avgMovingSpeedKmh = s.optDouble("avgMovingSpeedKmh", 0.0).toFloat(),
                maxAccelMs2 = s.optDouble("maxAccelMs2", 0.0).toFloat(),
                maxBrakeMs2 = s.optDouble("maxBrakeMs2", 0.0).toFloat(),
                pointCount = s.optInt("pointCount", points.size),
            ),
        )
    }
}
