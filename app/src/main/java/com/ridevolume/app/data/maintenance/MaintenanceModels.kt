package com.ridevolume.app.data.maintenance

enum class MaintenanceBikeId(
    val displayName: String,
    val presetId: String,
    val drawableName: String,
) {
    HondaSmart125("Honda Smart 125", "preset_moped", "bike_honda_smart_125"),
    KawasakiNinja400("Kawasaki Ninja 400", "preset_kawasaki", "bike_kawasaki_ninja_400");

    companion object {
        fun fromPresetId(presetId: String): MaintenanceBikeId? =
            entries.firstOrNull { it.presetId == presetId }
    }
}

enum class PartCategory {
    Fluids,
    Brakes,
    Drivetrain,
    Other,
}

data class PartDefinition(
    val id: String,
    val name: String,
    val category: PartCategory,
    val intervalKm: Int,
    val intervalDays: Int = 0,
    val isCustom: Boolean = false,
)

data class ServiceRecord(
    val id: String,
    val partId: String,
    val bikeId: String,
    val dateMs: Long,
    val odometerKm: Int,
    val notes: String = "",
    val cost: String = "",
)

data class BikeMaintenanceState(
    val bikeId: String,
    val currentOdometerKm: Int = 0,
    val records: List<ServiceRecord> = emptyList(),
    val customParts: List<PartDefinition> = emptyList(),
    /** Soft-hidden part ids — history & definitions are kept. */
    val hiddenPartIds: List<String> = emptyList(),
)

data class PartStatus(
    val definition: PartDefinition,
    val lastRecord: ServiceRecord?,
    val dueSoon: Boolean,
    val overdue: Boolean,
    val needsBaseline: Boolean,
    val kmRemaining: Int?,
    val daysRemaining: Int?,
)

fun defaultPartsFor(bike: MaintenanceBikeId): List<PartDefinition> {
    return if (bike == MaintenanceBikeId.KawasakiNinja400) {
        listOf(
            PartDefinition("engine_oil", "Engine oil", PartCategory.Fluids, 3000, intervalDays = 180),
            PartDefinition("brake_fluid", "Brake fluid", PartCategory.Fluids, 24000, intervalDays = 730),
            PartDefinition("brakes", "Brake pads", PartCategory.Brakes, 12000),
            PartDefinition("chain_lube", "Chain lube", PartCategory.Drivetrain, 500, intervalDays = 14),
            PartDefinition("chain_change", "Chain change", PartCategory.Drivetrain, 15000),
            PartDefinition("air_filter", "Air filter", PartCategory.Other, 12000),
            PartDefinition("spark_plug", "Spark plug", PartCategory.Other, 12000),
            PartDefinition("tires", "Tires", PartCategory.Other, 15000),
            PartDefinition("battery", "Battery", PartCategory.Other, 0, intervalDays = 365),
        )
    } else {
        // Honda Dio 125 / Smart 125 — belt CVT scooter, no chain.
        listOf(
            PartDefinition("engine_oil", "Engine oil", PartCategory.Fluids, 2000, intervalDays = 180),
            PartDefinition("gear_oil", "Final-drive gear oil", PartCategory.Fluids, 12000, intervalDays = 730),
            PartDefinition("cvt_belt", "CVT belt", PartCategory.Drivetrain, 8000, intervalDays = 365),
            PartDefinition("air_filter", "Air filter", PartCategory.Other, 8000, intervalDays = 365),
            PartDefinition("spark_plug", "Spark plug", PartCategory.Other, 8000),
            PartDefinition("brakes", "Brake pads / shoes", PartCategory.Brakes, 8000),
            PartDefinition("brake_fluid", "Brake fluid", PartCategory.Fluids, 20000, intervalDays = 730),
            PartDefinition("tires", "Tires", PartCategory.Other, 12000),
            PartDefinition("battery", "Battery", PartCategory.Other, 0, intervalDays = 365),
        )
    }
}

fun allPartsFor(bike: MaintenanceBikeId, state: BikeMaintenanceState): List<PartDefinition> =
    (defaultPartsFor(bike) + state.customParts)
        .filterNot { it.id in state.hiddenPartIds }

fun hiddenPartsFor(bike: MaintenanceBikeId, state: BikeMaintenanceState): List<PartDefinition> =
    (defaultPartsFor(bike) + state.customParts)
        .filter { it.id in state.hiddenPartIds }

fun evaluatePart(
    def: PartDefinition,
    state: BikeMaintenanceState,
    nowMs: Long = System.currentTimeMillis(),
): PartStatus {
    val last = state.records
        .filter { it.partId == def.id }
        .maxByOrNull { it.dateMs }

    val kmRemaining = if (def.intervalKm > 0 && last != null) {
        (last.odometerKm + def.intervalKm) - state.currentOdometerKm
    } else {
        null
    }

    val daysRemaining = if (def.intervalDays > 0 && last != null) {
        val due = last.dateMs + def.intervalDays * 24L * 3600_000L
        ((due - nowMs) / (24L * 3600_000L)).toInt()
    } else {
        null
    }

    val needsBaseline = last == null

    val overdue = !needsBaseline && (
        (kmRemaining != null && kmRemaining <= 0) ||
            (daysRemaining != null && daysRemaining <= 0)
        )

    val dueSoon = !needsBaseline && !overdue && (
        (kmRemaining != null && kmRemaining <= (def.intervalKm * 0.15f).toInt().coerceAtLeast(100)) ||
            (daysRemaining != null && daysRemaining <= 30)
        )

    return PartStatus(
        definition = def,
        lastRecord = last,
        dueSoon = dueSoon,
        overdue = overdue,
        needsBaseline = needsBaseline,
        kmRemaining = kmRemaining,
        daysRemaining = daysRemaining,
    )
}

fun partSortKey(status: PartStatus): Int = when {
    status.overdue -> 0
    status.dueSoon -> 1
    status.needsBaseline -> 2
    else -> 3
}

fun overdueCount(bike: MaintenanceBikeId, state: BikeMaintenanceState, nowMs: Long = System.currentTimeMillis()): Int =
    allPartsFor(bike, state).count { evaluatePart(it, state, nowMs).overdue }

fun dueAttentionCount(bike: MaintenanceBikeId, state: BikeMaintenanceState, nowMs: Long = System.currentTimeMillis()): Int =
    allPartsFor(bike, state).count {
        val s = evaluatePart(it, state, nowMs)
        s.overdue || s.dueSoon
    }
