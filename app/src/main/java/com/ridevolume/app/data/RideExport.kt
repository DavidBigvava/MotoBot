package com.ridevolume.app.data

import com.ridevolume.app.data.maintenance.BikeMaintenanceState
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object RideExport {
    fun careAndRidesJson(
        bikes: Map<String, BikeMaintenanceState>,
        rides: List<SavedRide>,
    ): String {
        val bikesJson = JSONObject()
        bikes.forEach { (id, state) ->
            val records = JSONArray()
            state.records.forEach { r ->
                records.put(
                    JSONObject()
                        .put("id", r.id)
                        .put("partId", r.partId)
                        .put("dateMs", r.dateMs)
                        .put("odometerKm", r.odometerKm)
                        .put("notes", r.notes)
                        .put("cost", r.cost),
                )
            }
            bikesJson.put(
                id,
                JSONObject()
                    .put("odometerKm", state.currentOdometerKm)
                    .put("records", records),
            )
        }
        val ridesJson = JSONArray()
        rides.forEach { ride ->
            ridesJson.put(
                JSONObject()
                    .put("id", ride.id)
                    .put("startedAtMs", ride.startedAtMs)
                    .put("endedAtMs", ride.endedAtMs)
                    .put("presetName", ride.presetName)
                    .put("distanceKm", ride.stats.distanceKm)
                    .put("elapsedMs", ride.stats.elapsedMs)
                    .put("maxSpeedKmh", ride.stats.maxSpeedKmh.toDouble()),
            )
        }
        return JSONObject()
            .put("exportedAtMs", System.currentTimeMillis())
            .put("care", bikesJson)
            .put("rides", ridesJson)
            .toString(2)
    }

    fun rideToGpx(ride: SavedRide): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
        sb.append("""<gpx version="1.1" creator="Motorcycle" xmlns="http://www.topografix.com/GPX/1/1">""").append('\n')
        sb.append("  <trk><name>").append(escape(ride.presetName)).append(" ")
            .append(fmt.format(Date(ride.startedAtMs))).append("</name><trkseg>\n")
        ride.points.forEach { p ->
            sb.append("    <trkpt lat=\"").append(p.latitude).append("\" lon=\"")
                .append(p.longitude).append("\"><ele>0</ele><time>")
                .append(fmt.format(Date(p.timestampMs))).append("</time></trkpt>\n")
        }
        sb.append("  </trkseg></trk>\n</gpx>\n")
        return sb.toString()
    }

    private fun escape(text: String): String =
        text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}
