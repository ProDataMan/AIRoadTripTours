package com.airoadtrip.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.airoadtrip.domain.model.ChargingPortType
import com.airoadtrip.domain.model.Vehicle
import com.airoadtrip.ui.viewmodels.VehicleManagerViewModel

/**
 * Lists the user's EVs; add, edit, delete, and choose the active vehicle.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VehicleManagerScreen(
    onNavigateBack: () -> Unit,
    viewModel: VehicleManagerViewModel = hiltViewModel()
) {
    val vehicles by viewModel.vehicles.collectAsStateWithLifecycle()
    val activeVehicle by viewModel.activeVehicle.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val showAddEditDialog by viewModel.showAddEditDialog.collectAsStateWithLifecycle()
    val editingVehicle by viewModel.editingVehicle.collectAsStateWithLifecycle()
    val showDeleteConfirmation by viewModel.showDeleteConfirmation.collectAsStateWithLifecycle()
    val vehicleToDelete by viewModel.vehicleToDelete.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Vehicles") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { viewModel.showAddVehicleDialog() }) {
                Icon(Icons.Default.Add, contentDescription = "Add vehicle")
            }
        }
    ) { padding ->
        if (vehicles.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.ElectricCar,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text("No vehicles yet", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Add your EV so tours can account for its range and charging ports.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(vehicles, key = { it.id.toString() }) { vehicle ->
                    VehicleCard(
                        vehicle = vehicle,
                        isActive = vehicle.id == activeVehicle?.id,
                        onSetActive = { viewModel.setActiveVehicle(vehicle) },
                        onEdit = { viewModel.showEditVehicleDialog(vehicle) },
                        onDelete = { viewModel.showDeleteConfirmation(vehicle) }
                    )
                }
            }
        }
    }

    if (showAddEditDialog) {
        VehicleDialog(
            vehicle = editingVehicle,
            onDismiss = { viewModel.hideAddEditDialog() },
            onSave = { make, model, year, battery, ports, range, consumption ->
                val existing = editingVehicle
                if (existing != null) {
                    viewModel.updateVehicle(
                        existing.copy(
                            make = make,
                            model = model,
                            year = year,
                            batteryCapacityKWh = battery,
                            chargingPorts = ports,
                            estimatedRangeMiles = range,
                            consumptionRateKWhPerMile = consumption
                        )
                    )
                } else {
                    viewModel.addVehicle(make, model, year, battery, ports, range, consumption)
                }
            }
        )
    }

    val pendingDelete = vehicleToDelete
    if (showDeleteConfirmation && pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { viewModel.hideDeleteConfirmation() },
            title = { Text("Delete vehicle?") },
            text = { Text("Remove ${pendingDelete.displayName()} from your vehicles?") },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteVehicle(pendingDelete) }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.hideDeleteConfirmation() }) { Text("Cancel") }
            }
        )
    }

    error?.let { message ->
        AlertDialog(
            onDismissRequest = { viewModel.clearError() },
            title = { Text("Something went wrong") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { viewModel.clearError() }) { Text("OK") } }
        )
    }
}

@Composable
private fun VehicleCard(
    vehicle: Vehicle,
    isActive: Boolean,
    onSetActive: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSetActive),
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = isActive, onClick = onSetActive)
            Column(modifier = Modifier.weight(1f)) {
                Text(vehicle.displayName(), style = MaterialTheme.typography.titleMedium)
                Text(
                    "${vehicle.formattedRange()} • ${vehicle.formattedBatteryCapacity()}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    vehicle.chargingPorts.joinToString(", ") { it.name },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, contentDescription = "Edit ${vehicle.displayName()}")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete ${vehicle.displayName()}")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun VehicleDialog(
    vehicle: Vehicle?,
    onDismiss: () -> Unit,
    onSave: (
        make: String,
        model: String,
        year: Int,
        batteryKWh: Double,
        ports: Set<ChargingPortType>,
        rangeMiles: Double,
        consumptionKWhPerMile: Double
    ) -> Unit
) {
    var make by remember(vehicle) { mutableStateOf(vehicle?.make ?: "") }
    var model by remember(vehicle) { mutableStateOf(vehicle?.model ?: "") }
    var year by remember(vehicle) { mutableStateOf(vehicle?.year?.toString() ?: "") }
    var battery by remember(vehicle) { mutableStateOf(vehicle?.batteryCapacityKWh?.toString() ?: "") }
    var range by remember(vehicle) { mutableStateOf(vehicle?.estimatedRangeMiles?.toString() ?: "") }
    var ports by remember(vehicle) { mutableStateOf(vehicle?.chargingPorts ?: emptySet()) }

    val yearValue = year.toIntOrNull()
    val batteryValue = battery.toDoubleOrNull()
    val rangeValue = range.toDoubleOrNull()
    val isValid = make.isNotBlank() && model.isNotBlank() &&
        yearValue != null && yearValue in 1990..2100 &&
        batteryValue != null && batteryValue > 0 &&
        rangeValue != null && rangeValue > 0 &&
        ports.isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (vehicle == null) "Add Vehicle" else "Edit Vehicle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = make, onValueChange = { make = it }, label = { Text("Make") }, singleLine = true)
                OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Model") }, singleLine = true)
                OutlinedTextField(
                    value = year,
                    onValueChange = { year = it },
                    label = { Text("Year") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = battery,
                    onValueChange = { battery = it },
                    label = { Text("Battery (kWh)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                OutlinedTextField(
                    value = range,
                    onValueChange = { range = it },
                    label = { Text("EPA range (miles)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                Text("Charging ports", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChargingPortType.values().forEach { port ->
                        FilterChip(
                            selected = port in ports,
                            onClick = { ports = if (port in ports) ports - port else ports + port },
                            label = { Text(port.name) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = isValid,
                onClick = {
                    if (yearValue != null && batteryValue != null && rangeValue != null) {
                        onSave(
                            make,
                            model,
                            yearValue,
                            batteryValue,
                            ports,
                            rangeValue,
                            batteryValue / rangeValue // kWh per mile
                        )
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
