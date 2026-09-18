package com.ridevolume.app.data.maintenance

enum class MaintenanceBikeId(
    val displayName: String,
    val presetId: String,
    val drawableName: String,
) {
    HondaSmart125("Honda Smart 125", "preset_moped", "bike_honda_smart_125"),
    KawasakiNinja400("Kawasaki Ninja 400", "preset_kawasaki", "bike_kawasaki_ninja_400"),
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
    val kmRemaining: Int?,
    val daysRemaining: Int?,
)

fun defaultPartsFor(bike: MaintenanceBikeId): List<PartDefinition> {
    val sport = bike == MaintenanceBikeId.KawasakiNinja400
    return listOf(
        PartDefinition("engine_oil", "Engine oil", PartCategory.Fluids, if (sport) 3000 else 2000),
        PartDefinition("brake_fluid", "Brake fluid", PartCategory.Fluids, if (sport) 24000 else 20000, intervalDays = 730),
        PartDefinition("brakes", "Brakes", PartCategory.Brakes, if (sport) 12000 else 8000),
        PartDefinition("chain_lube", "Chain lube", PartCategory.Drivetrain, if (sport) 500 else 400, intervalDays = 14),
        PartDefinition("chain_change", "Chain change", PartCategory.Drivetrain, if (sport) 15000 else 12000),
    )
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

    val overdue = (kmRemaining != null && kmRemaining <= 0) ||
        (daysRemaining != null && daysRemaining <= 0)

    val dueSoon = !overdue && (
        (kmRemaining != null && kmRemaining <= (def.intervalKm * 0.15f).toInt().coerceAtLeast(100)) ||
            (daysRemaining != null && daysRemaining <= 30) ||
            last == null
        )

    return PartStatus(
        definition = def,
        lastRecord = last,
        dueSoon = dueSoon,
        overdue = overdue,
        kmRemaining = kmRemaining,
        daysRemaining = daysRemaining,
    )
}
