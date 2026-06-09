package com.airoadtrip.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.airoadtrip.domain.model.ChargingPortType
import com.airoadtrip.domain.model.Vehicle
import com.airoadtrip.domain.repository.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for managing user's electric vehicles.
 * Handles CRUD operations and active vehicle selection.
 */
@HiltViewModel
class VehicleManagerViewModel @Inject constructor(
    private val vehicleRepository: VehicleRepository
) : ViewModel() {

    // State flows from repository
    val vehicles: StateFlow<List<Vehicle>> = vehicleRepository.vehiclesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val activeVehicle: StateFlow<Vehicle?> = vehicleRepository.activeVehicleFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    // UI state
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _showAddEditDialog = MutableStateFlow(false)
    val showAddEditDialog: StateFlow<Boolean> = _showAddEditDialog.asStateFlow()

    private val _editingVehicle = MutableStateFlow<Vehicle?>(null)
    val editingVehicle: StateFlow<Vehicle?> = _editingVehicle.asStateFlow()

    private val _showDeleteConfirmation = MutableStateFlow(false)
    val showDeleteConfirmation: StateFlow<Boolean> = _showDeleteConfirmation.asStateFlow()

    private val _vehicleToDelete = MutableStateFlow<Vehicle?>(null)
    val vehicleToDelete: StateFlow<Vehicle?> = _vehicleToDelete.asStateFlow()

    /**
     * Adds a new vehicle to the fleet.
     */
    fun addVehicle(
        make: String,
        model: String,
        year: Int,
        batteryCapacityKWh: Double,
        chargingPorts: Set<ChargingPortType>,
        estimatedRangeMiles: Double,
        consumptionRateKWhPerMile: Double
    ) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _error.value = null

                val vehicle = Vehicle(
                    make = make.trim(),
                    model = model.trim(),
                    year = year,
                    batteryCapacityKWh = batteryCapacityKWh,
                    chargingPorts = chargingPorts,
                    estimatedRangeMiles = estimatedRangeMiles,
                    consumptionRateKWhPerMile = consumptionRateKWhPerMile
                )

                vehicleRepository.addVehicle(vehicle)
                _showAddEditDialog.value = false
            } catch (e: Exception) {
                _error.value = "Failed to add vehicle: ${e.message}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Updates an existing vehicle.
     */
    fun updateVehicle(vehicle: Vehicle) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _error.value = null

                vehicleRepository.updateVehicle(vehicle)
                _editingVehicle.value = null
                _showAddEditDialog.value = false
            } catch (e: Exception) {
                _error.value = "Failed to update vehicle: ${e.message}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Deletes a vehicle from the fleet.
     */
    fun deleteVehicle(vehicle: Vehicle) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _error.value = null

                vehicleRepository.deleteVehicle(vehicle.id.toString())
                _vehicleToDelete.value = null
                _showDeleteConfirmation.value = false
            } catch (e: Exception) {
                _error.value = "Failed to delete vehicle: ${e.message}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Sets a vehicle as the active vehicle for tour planning.
     */
    fun setActiveVehicle(vehicle: Vehicle) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _error.value = null

                vehicleRepository.setActiveVehicle(vehicle.id.toString())
            } catch (e: Exception) {
                _error.value = "Failed to set active vehicle: ${e.message}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    // Dialog management

    fun showAddVehicleDialog() {
        _editingVehicle.value = null
        _showAddEditDialog.value = true
    }

    fun showEditVehicleDialog(vehicle: Vehicle) {
        _editingVehicle.value = vehicle
        _showAddEditDialog.value = true
    }

    fun hideAddEditDialog() {
        _showAddEditDialog.value = false
        _editingVehicle.value = null
    }

    fun showDeleteConfirmation(vehicle: Vehicle) {
        _vehicleToDelete.value = vehicle
        _showDeleteConfirmation.value = true
    }

    fun hideDeleteConfirmation() {
        _showDeleteConfirmation.value = false
        _vehicleToDelete.value = null
    }

    fun clearError() {
        _error.value = null
    }
}
