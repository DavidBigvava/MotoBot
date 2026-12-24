package com.ridevolume.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ridevolume.app.data.maintenance.BikeMaintenanceState
import com.ridevolume.app.data.maintenance.MaintenanceBikeId
import com.ridevolume.app.data.maintenance.PartCategory
import com.ridevolume.app.data.maintenance.ServiceRecord
import com.ridevolume.app.data.maintenance.allPartsFor
import com.ridevolume.app.data.maintenance.evaluatePart
import com.ridevolume.app.data.maintenance.hiddenPartsFor
import com.ridevolume.app.data.maintenance.partSortKey
import com.ridevolume.app.ui.components.LargeStopButton
import com.ridevolume.app.ui.components.TabHeaderBar
import com.ridevolume.app.ui.maintenance.BikePhoto
import com.ridevolume.app.ui.theme.Accent
import com.ridevolume.app.ui.theme.Bg
import com.ridevolume.app.ui.theme.Danger
import com.ridevolume.app.ui.theme.Fg
import com.ridevolume.app.ui.theme.Muted
import com.ridevolume.app.ui.theme.Ok
import com.ridevolume.app.ui.theme.Panel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaintenanceScreen(
    bikes: Map<String, BikeMaintenanceState>,
    activePresetId: String,
    showKawasaki: Boolean,
    rideRunning: Boolean,
    lastRideKmAdded: Int,
    onSelectBike: (MaintenanceBikeId) -> Unit,
    onSetOdometer: (bikeId: String, km: Int) -> Unit,
    onAddCustomPart: (bikeId: String, name: String, intervalKm: Int) -> Unit,
    onHidePart: (bikeId: String, partId: String) -> Unit,
    onRestorePart: (bikeId: String, partId: String) -> Unit,
    onAddService: (
        bikeId: String,
        partId: String,
        dateMs: Long,
        odometerKm: Int,
        notes: String,
        cost: String,
    ) -> Unit,
    onUpdateService: (
        bikeId: String,
        recordId: String,
        dateMs: Long,
        odometerKm: Int,
        notes: String,
        cost: String,
    ) -> Unit,
    onDeleteService: (bikeId: String, recordId: String) -> Unit,
    onStopRide: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val visibleBikes = MaintenanceBikeId.entries.filter { bike ->
        bike != MaintenanceBikeId.KawasakiNinja400 ||
            showKawasaki ||
            bike.presetId == activePresetId
    }
    var selectedBike by remember {
        mutableStateOf(
            MaintenanceBikeId.fromPresetId(activePresetId) ?: MaintenanceBikeId.HondaSmart125,
        )
    }
    LaunchedEffect(activePresetId) {
        MaintenanceBikeId.fromPresetId(activePresetId)?.let { selectedBike = it }
    }

    val state = bikes[selectedBike.name] ?: BikeMaintenanceState(selectedBike.name)
    val parts = remember(selectedBike, state) {
        allPartsFor(selectedBike, state)
            .map { evaluatePart(it, state) }
            .sortedWith(compareBy({ partSortKey(it) }, { it.definition.name }))
    }
    val hiddenParts = remember(selectedBike, state) { hiddenPartsFor(selectedBike, state) }
    var selectedPartId by remember(selectedBike) { mutableStateOf<String?>(null) }
    LaunchedEffect(selectedBike, parts.map { it.definition.id to partSortKey(it) }) {
        if (selectedPartId == null || parts.none { it.definition.id == selectedPartId }) {
            selectedPartId = parts.firstOrNull()?.definition?.id
        }
    }
    val selected = parts.firstOrNull { it.definition.id == selectedPartId } ?: parts.firstOrNull()

    var odoInput by remember(selectedBike, state.currentOdometerKm) {
        mutableStateOf(state.currentOdometerKm.toString())
    }
    var notes by remember { mutableStateOf("") }
    var cost by remember { mutableStateOf("") }
    var serviceOdo by remember(state.currentOdometerKm) {
        mutableStateOf(state.currentOdometerKm.toString())
    }
    var showAddPart by remember { mutableStateOf(false) }
    var newPartName by remember { mutableStateOf("") }
    var newPartKm by remember { mutableStateOf("") }
    var partToHide by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingDeleteRecord by remember { mutableStateOf<ServiceRecord?>(null) }
    var editingRecord by remember { mutableStateOf<ServiceRecord?>(null) }
    var showPhoto by remember { mutableStateOf(false) }
    var showDetails by remember { mutableStateOf(false) }
    var logDateMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var showLogDatePicker by remember { mutableStateOf(false) }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TabHeaderBar(title = "CARE", onOpenSettings = onOpenSettings)
        if (rideRunning) {
            LargeStopButton(onStop = onStopRide)
        }
        if (lastRideKmAdded > 0) {
            Text(
                "Last ride added $lastRideKmAdded km to the odometer.",
                style = MaterialTheme.typography.bodyMedium,
                color = Ok,
            )
        }

        if (visibleBikes.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                visibleBikes.forEach { bike ->
                    FilterChip(
                        selected = selectedBike == bike,
                        onClick = {
                            selectedBike = bike
                            onSelectBike(bike)
                        },
                        label = { Text(bike.displayName) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Accent,
                            selectedLabelColor = Bg,
                            containerColor = Panel,
                            labelColor = Fg,
                        ),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Panel)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Odometer", style = MaterialTheme.typography.titleLarge, color = Accent)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = odoInput,
                    onValueChange = { odoInput = it.filter { ch -> ch.isDigit() }.take(7) },
                    label = { Text("Current km") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    colors = fieldColors(),
                    singleLine = true,
                )
                Button(
                    onClick = { onSetOdometer(selectedBike.name, odoInput.toIntOrNull() ?: 0) },
                    modifier = Modifier.height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg),
                ) {
                    Text("Save")
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Due parts", style = MaterialTheme.typography.titleLarge, color = Accent)
            IconButton(onClick = { showAddPart = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add custom part", tint = Accent)
            }
        }

        val grouped = parts.groupBy { it.definition.category }
        PartCategory.entries.forEach { category ->
            val group = grouped[category].orEmpty()
            if (group.isEmpty()) return@forEach
            Text(category.name, style = MaterialTheme.typography.labelLarge, color = Muted)
            group.forEach { status ->
                val active = status.definition.id == selectedPartId
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) Accent.copy(alpha = 0.14f) else Panel)
                        .border(
                            width = 1.dp,
                            color = when {
                                status.overdue -> Danger
                                status.dueSoon -> Accent
                                else -> Fg.copy(alpha = 0.08f)
                            },
                            shape = RoundedCornerShape(14.dp),
                        )
                        .clickable {
                            selectedPartId = status.definition.id
                            showDetails = true
                        }
                        .padding(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(status.definition.name, style = MaterialTheme.typography.bodyLarge, color = Fg)
                        Text(
                            when {
                                status.needsBaseline -> "SET BASELINE"
                                status.overdue -> "OVERDUE"
                                status.dueSoon -> "DUE SOON"
                                else -> "OK"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = when {
                                status.needsBaseline -> Accent
                                status.overdue -> Danger
                                status.dueSoon -> Accent
                                else -> Ok
                            },
                        )
                    }
                    status.kmRemaining?.let {
                        Text(
                            if (it >= 0) "$it km remaining" else "${-it} km overdue",
                            style = MaterialTheme.typography.labelLarge,
                            color = Fg,
                        )
                    }
                    status.daysRemaining?.let {
                        Text(
                            if (it >= 0) "$it days remaining" else "${-it} days overdue",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Muted,
                        )
                    }
                    if (status.needsBaseline) {
                        Text(
                            "Log the last service to start the reminder.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Accent,
                        )
                    }
                }
            }
        }

        if (selected != null) {
            Button(
                onClick = {
                    onAddService(
                        selectedBike.name,
                        selected.definition.id,
                        System.currentTimeMillis(),
                        state.currentOdometerKm,
                        "",
                        "",
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg),
            ) {
                Text("Serviced now · ${selected.definition.name}")
            }
        }

        TextButton(onClick = { showPhoto = !showPhoto }) {
            Text(if (showPhoto) "Hide bike photo" else "Show bike photo", color = Accent)
        }
        if (showPhoto) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Panel)
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(selectedBike.displayName, style = MaterialTheme.typography.titleLarge, color = Fg)
                Spacer(Modifier.height(8.dp))
                BikePhoto(bike = selectedBike)
            }
        }

        if (hiddenParts.isNotEmpty()) {
            Text("Hidden parts (data saved)", style = MaterialTheme.typography.titleLarge, color = Muted)
            hiddenParts.forEach { part ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Panel)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(part.name, style = MaterialTheme.typography.bodyLarge, color = Fg)
                        Text("History kept · tap Restore", style = MaterialTheme.typography.bodyMedium, color = Muted)
                    }
                    TextButton(onClick = { onRestorePart(selectedBike.name, part.id) }) {
                        Text("Restore", color = Accent)
                    }
                }
            }
        }

        if (selected != null && showDetails) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Panel)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Part details · ${selected.definition.name}",
                    style = MaterialTheme.typography.titleLarge,
                    color = Accent,
                )
                Text(
                    "Every ${selected.definition.intervalKm} km" +
                        if (selected.definition.intervalDays > 0) {
                            " · or every ${selected.definition.intervalDays} days"
                        } else {
                            ""
                        },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                )
                selected.lastRecord?.let { last ->
                    Text(
                        "Last: ${dateFmt.format(Date(last.dateMs))} @ ${last.odometerKm} km",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Muted,
                    )
                }
                TextButton(onClick = {
                    partToHide = selected.definition.id to selected.definition.name
                }) {
                    Text("Hide this part", color = Danger)
                }

                Text("Log with notes", style = MaterialTheme.typography.titleLarge, color = Accent)
                TextButton(onClick = { showLogDatePicker = true }) {
                    Text("Date: ${dateFmt.format(Date(logDateMs))}", color = Accent)
                }
                OutlinedTextField(
                    value = serviceOdo,
                    onValueChange = { serviceOdo = it.filter { ch -> ch.isDigit() }.take(7) },
                    label = { Text("Odometer at service (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (shop, brand, etc.)") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors(),
                )
                OutlinedTextField(
                    value = cost,
                    onValueChange = { cost = it },
                    label = { Text("Cost (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors(),
                    singleLine = true,
                )
                Button(
                    onClick = {
                        onAddService(
                            selectedBike.name,
                            selected.definition.id,
                            logDateMs,
                            serviceOdo.toIntOrNull() ?: state.currentOdometerKm,
                            notes,
                            cost,
                        )
                        notes = ""
                        cost = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg),
                ) {
                    Text("Save service record")
                }
            }

            val history = state.records.filter { it.partId == selected.definition.id }
            if (history.isNotEmpty()) {
                Text("History", style = MaterialTheme.typography.titleLarge, color = Accent)
                history.forEach { record ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Panel)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${dateFmt.format(Date(record.dateMs))} · ${record.odometerKm} km",
                                style = MaterialTheme.typography.bodyLarge,
                                color = Fg,
                            )
                            if (record.notes.isNotBlank()) {
                                Text(record.notes, style = MaterialTheme.typography.bodyMedium, color = Muted)
                            }
                            if (record.cost.isNotBlank()) {
                                Text(record.cost, style = MaterialTheme.typography.labelLarge, color = Accent)
                            }
                        }
                        IconButton(onClick = { editingRecord = record }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Accent)
                        }
                        TextButton(onClick = { pendingDeleteRecord = record }) {
                            Text("Delete", color = Danger)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    if (showAddPart) {
        AlertDialog(
            onDismissRequest = { showAddPart = false },
            title = { Text("Add custom reminder", color = Fg) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newPartName,
                        onValueChange = { newPartName = it },
                        label = { Text("Part name") },
                        singleLine = true,
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = newPartKm,
                        onValueChange = { newPartKm = it.filter { ch -> ch.isDigit() }.take(6) },
                        label = { Text("Maintain every (km)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val km = newPartKm.toIntOrNull() ?: return@TextButton
                        onAddCustomPart(selectedBike.name, newPartName, km)
                        newPartName = ""
                        newPartKm = ""
                        showAddPart = false
                    },
                ) { Text("Add", color = Accent) }
            },
            dismissButton = {
                TextButton(onClick = { showAddPart = false }) { Text("Cancel", color = Muted) }
            },
            containerColor = Panel,
        )
    }

    partToHide?.let { (partId, partName) ->
        AlertDialog(
            onDismissRequest = { partToHide = null },
            title = { Text("Hide “$partName”?", color = Fg) },
            text = {
                Text(
                    "This part will be hidden from reminders. History stays saved and you can restore it later.",
                    color = Muted,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onHidePart(selectedBike.name, partId)
                        if (selectedPartId == partId) {
                            selectedPartId = parts.firstOrNull { it.definition.id != partId }?.definition?.id
                        }
                        partToHide = null
                    },
                ) { Text("Hide", color = Danger) }
            },
            dismissButton = {
                TextButton(onClick = { partToHide = null }) { Text("Cancel", color = Muted) }
            },
            containerColor = Panel,
        )
    }

    pendingDeleteRecord?.let { record ->
        AlertDialog(
            onDismissRequest = { pendingDeleteRecord = null },
            title = { Text("Delete this service record?", color = Fg) },
            text = { Text("This cannot be undone.", color = Muted) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteService(selectedBike.name, record.id)
                    pendingDeleteRecord = null
                }) { Text("Delete", color = Danger) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteRecord = null }) { Text("Cancel", color = Muted) }
            },
            containerColor = Panel,
        )
    }

    if (showLogDatePicker) {
        val picker = rememberDatePickerState(initialSelectedDateMillis = logDateMs)
        DatePickerDialog(
            onDismissRequest = { showLogDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { logDateMs = it }
                    showLogDatePicker = false
                }) { Text("OK", color = Accent) }
            },
            dismissButton = {
                TextButton(onClick = { showLogDatePicker = false }) { Text("Cancel", color = Muted) }
            },
        ) {
            DatePicker(state = picker)
        }
    }

    editingRecord?.let { record ->
        var editOdo by remember(record.id) { mutableStateOf(record.odometerKm.toString()) }
        var editNotes by remember(record.id) { mutableStateOf(record.notes) }
        var editCost by remember(record.id) { mutableStateOf(record.cost) }
        var editDateMs by remember(record.id) { mutableStateOf(record.dateMs) }
        var showEditDate by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { editingRecord = null },
            title = { Text("Edit history", color = Fg) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(onClick = { showEditDate = true }) {
                        Text("Date: ${dateFmt.format(Date(editDateMs))}", color = Accent)
                    }
                    OutlinedTextField(
                        value = editOdo,
                        onValueChange = { editOdo = it.filter { ch -> ch.isDigit() }.take(7) },
                        label = { Text("Odometer (km)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = editNotes,
                        onValueChange = { editNotes = it },
                        label = { Text("Notes") },
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = editCost,
                        onValueChange = { editCost = it },
                        label = { Text("Cost") },
                        singleLine = true,
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateService(
                            selectedBike.name,
                            record.id,
                            editDateMs,
                            editOdo.toIntOrNull() ?: record.odometerKm,
                            editNotes,
                            editCost,
                        )
                        editingRecord = null
                    },
                ) { Text("Save", color = Accent) }
            },
            dismissButton = {
                TextButton(onClick = { editingRecord = null }) { Text("Cancel", color = Muted) }
            },
            containerColor = Panel,
        )
        if (showEditDate) {
            val picker = rememberDatePickerState(initialSelectedDateMillis = editDateMs)
            DatePickerDialog(
                onDismissRequest = { showEditDate = false },
                confirmButton = {
                    TextButton(onClick = {
                        picker.selectedDateMillis?.let { editDateMs = it }
                        showEditDate = false
                    }) { Text("OK", color = Accent) }
                },
                dismissButton = {
                    TextButton(onClick = { showEditDate = false }) { Text("Cancel", color = Muted) }
                },
            ) {
                DatePicker(state = picker)
            }
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Accent,
    unfocusedBorderColor = Muted.copy(alpha = 0.4f),
    focusedLabelColor = Accent,
    unfocusedLabelColor = Muted,
    cursorColor = Accent,
    focusedTextColor = Fg,
    unfocusedTextColor = Fg,
)
