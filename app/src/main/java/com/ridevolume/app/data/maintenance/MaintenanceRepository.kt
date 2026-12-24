package com.ridevolume.app.data.maintenance

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.maintenanceStore: DataStore<Preferences> by preferencesDataStore(name = "motorcycle_maintenance")

class MaintenanceRepository(private val context: Context) {
    private object Keys {
        val json = stringPreferencesKey("bikes_json")
    }

    val bikes: Flow<Map<String, BikeMaintenanceState>> = context.maintenanceStore.data.map { prefs ->
        prefs[Keys.json]?.let { decode(it) } ?: defaultStates()
    }

    suspend fun setOdometer(bikeId: String, km: Int) {
        mutate { map ->
            val cur = map[bikeId] ?: BikeMaintenanceState(bikeId)
            map + (bikeId to cur.copy(currentOdometerKm = km.coerceAtLeast(0)))
        }
    }

    suspend fun addRideDistance(bikeId: String, distanceKm: Double) {
        val add = distanceKm.toInt().coerceAtLeast(0)
        if (add <= 0) return
        mutate { map ->
            val cur = map[bikeId] ?: BikeMaintenanceState(bikeId)
            map + (bikeId to cur.copy(currentOdometerKm = cur.currentOdometerKm + add))
        }
    }

    suspend fun addCustomPart(bikeId: String, name: String, intervalKm: Int) {
        val cleanName = name.trim().ifBlank { return }
        val km = intervalKm.coerceAtLeast(1)
        mutate { map ->
            val cur = map[bikeId] ?: BikeMaintenanceState(bikeId)
            val part = PartDefinition(
                id = "custom_${UUID.randomUUID()}",
                name = cleanName,
                category = PartCategory.Other,
                intervalKm = km,
                isCustom = true,
            )
            map + (bikeId to cur.copy(
                customParts = cur.customParts + part,
                hiddenPartIds = cur.hiddenPartIds.filterNot { it == part.id },
            ))
        }
    }

    /** Soft-hide: remove from active list but keep history + definition. */
    suspend fun hidePart(bikeId: String, partId: String) {
        mutate { map ->
            val cur = map[bikeId] ?: return@mutate map
            if (partId in cur.hiddenPartIds) return@mutate map
            map + (bikeId to cur.copy(hiddenPartIds = cur.hiddenPartIds + partId))
        }
    }

    suspend fun restorePart(bikeId: String, partId: String) {
        mutate { map ->
            val cur = map[bikeId] ?: return@mutate map
            map + (bikeId to cur.copy(hiddenPartIds = cur.hiddenPartIds.filterNot { it == partId }))
        }
    }

    suspend fun addService(
        bikeId: String,
        partId: String,
        dateMs: Long,
        odometerKm: Int,
        notes: String,
        cost: String,
    ) {
        mutate { map ->
            val cur = map[bikeId] ?: BikeMaintenanceState(bikeId)
            val record = ServiceRecord(
                id = "svc_${UUID.randomUUID()}",
                partId = partId,
                bikeId = bikeId,
                dateMs = dateMs,
                odometerKm = odometerKm.coerceAtLeast(0),
                notes = notes,
                cost = cost,
            )
            val updatedOdo = maxOf(cur.currentOdometerKm, odometerKm)
            map + (bikeId to cur.copy(
                currentOdometerKm = updatedOdo,
                records = listOf(record) + cur.records,
            ))
        }
    }

    suspend fun updateService(
        bikeId: String,
        recordId: String,
        dateMs: Long,
        odometerKm: Int,
        notes: String,
        cost: String,
    ) {
        mutate { map ->
            val cur = map[bikeId] ?: return@mutate map
            map + (bikeId to cur.copy(
                records = cur.records.map { r ->
                    if (r.id == recordId) {
                        r.copy(
                            dateMs = dateMs,
                            odometerKm = odometerKm.coerceAtLeast(0),
                            notes = notes,
                            cost = cost,
                        )
                    } else {
                        r
                    }
                },
                currentOdometerKm = maxOf(cur.currentOdometerKm, odometerKm),
            ))
        }
    }

    suspend fun deleteService(bikeId: String, recordId: String) {
        mutate { map ->
            val cur = map[bikeId] ?: return@mutate map
            map + (bikeId to cur.copy(records = cur.records.filterNot { it.id == recordId }))
        }
    }

    private suspend fun mutate(transform: (Map<String, BikeMaintenanceState>) -> Map<String, BikeMaintenanceState>) {
        context.maintenanceStore.edit { prefs ->
            val current = prefs[Keys.json]?.let { decode(it) } ?: defaultStates()
            prefs[Keys.json] = encode(transform(current))
        }
    }

    private fun defaultStates(): Map<String, BikeMaintenanceState> =
        MaintenanceBikeId.entries.associate { it.name to BikeMaintenanceState(bikeId = it.name) }

    private fun encode(map: Map<String, BikeMaintenanceState>): String {
        val root = JSONObject()
        map.forEach { (id, state) ->
            val records = JSONArray()
            state.records.forEach { r ->
                records.put(
                    JSONObject()
                        .put("id", r.id)
                        .put("partId", r.partId)
                        .put("bikeId", r.bikeId)
                        .put("dateMs", r.dateMs)
                        .put("odometerKm", r.odometerKm)
                        .put("notes", r.notes)
                        .put("cost", r.cost),
                )
            }
            val customs = JSONArray()
            state.customParts.forEach { p ->
                customs.put(
                    JSONObject()
                        .put("id", p.id)
                        .put("name", p.name)
                        .put("category", p.category.name)
                        .put("intervalKm", p.intervalKm)
                        .put("intervalDays", p.intervalDays)
                        .put("isCustom", true),
                )
            }
            val hidden = JSONArray()
            state.hiddenPartIds.forEach { hidden.put(it) }
            root.put(
                id,
                JSONObject()
                    .put("bikeId", state.bikeId)
                    .put("currentOdometerKm", state.currentOdometerKm)
                    .put("records", records)
                    .put("customParts", customs)
                    .put("hiddenPartIds", hidden),
            )
        }
        return root.toString()
    }

    private fun decode(json: String): Map<String, BikeMaintenanceState> {
        val root = JSONObject(json)
        val out = mutableMapOf<String, BikeMaintenanceState>()
        for (key in root.keys()) {
            val o = root.getJSONObject(key)
            val arr = o.optJSONArray("records") ?: JSONArray()
            val records = buildList {
                for (i in 0 until arr.length()) {
                    val r = arr.getJSONObject(i)
                    add(
                        ServiceRecord(
                            id = r.getString("id"),
                            partId = r.getString("partId"),
                            bikeId = r.getString("bikeId"),
                            dateMs = r.getLong("dateMs"),
                            odometerKm = r.getInt("odometerKm"),
                            notes = r.optString("notes", ""),
                            cost = r.optString("cost", ""),
                        ),
                    )
                }
            }
            val customsArr = o.optJSONArray("customParts") ?: JSONArray()
            val customs = buildList {
                for (i in 0 until customsArr.length()) {
                    val p = customsArr.getJSONObject(i)
                    add(
                        PartDefinition(
                            id = p.getString("id"),
                            name = p.getString("name"),
                            category = runCatching {
                                PartCategory.valueOf(p.optString("category", "Other"))
                            }.getOrDefault(PartCategory.Other),
                            intervalKm = p.getInt("intervalKm"),
                            intervalDays = p.optInt("intervalDays", 0),
                            isCustom = true,
                        ),
                    )
                }
            }
            val hiddenArr = o.optJSONArray("hiddenPartIds") ?: JSONArray()
            val hidden = buildList {
                for (i in 0 until hiddenArr.length()) add(hiddenArr.getString(i))
            }
            out[key] = BikeMaintenanceState(
                bikeId = o.optString("bikeId", key),
                currentOdometerKm = o.optInt("currentOdometerKm", 0),
                records = records,
                customParts = customs,
                hiddenPartIds = hidden,
            )
        }
        MaintenanceBikeId.entries.forEach { bike ->
            if (!out.containsKey(bike.name)) {
                out[bike.name] = BikeMaintenanceState(bike.name)
            }
        }
        return out
    }
}
