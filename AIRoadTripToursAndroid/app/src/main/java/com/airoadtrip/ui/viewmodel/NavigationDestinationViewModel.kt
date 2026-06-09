package com.airoadtrip.ui.viewmodel

import android.content.Context
import android.location.Geocoder
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.airoadtrip.core.models.*
import com.airoadtrip.core.utils.Result
import com.airoadtrip.domain.service.LocationService
import com.airoadtrip.domain.service.RoutePOIDiscoveryService
import com.airoadtrip.domain.service.RouteTourPlan
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class NavigationDestinationViewModel @Inject constructor(
    private val routePOIDiscoveryService: RoutePOIDiscoveryService,
    private val locationService: LocationService,
    private val userProfileRepository: com.airoadtrip.domain.repository.UserProfileRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(NavigationDestinationUiState())
    val uiState: StateFlow<NavigationDestinationUiState> = _uiState.asStateFlow()

    init {
        loadCurrentLocation()
        loadUserProfile()
    }

    private fun loadCurrentLocation() {
        viewModelScope.launch {
            val location = locationService.getCurrentLocation()
            if (location != null) {
                _uiState.update { it.copy(currentLocation = location) }
            } else {
                Log.e(TAG, "Failed to get current location")
            }
        }
    }

    private fun loadUserProfile() {
        viewModelScope.launch {
            when (val result = userProfileRepository.getProfile()) {
                is Result.Success -> {
                    result.data?.let { profile ->
                        _uiState.update {
                            it.copy(userInterests = profile.interests)
                        }
                    }
                }
                is Result.Error -> {
                    Log.e(TAG, "Failed to load user profile", result.exception)
                }
                is Result.Loading -> {
                    // Ignore loading state
                }
            }
        }
    }

    fun updateDestination(destination: String) {
        _uiState.update { it.copy(destinationQuery = destination) }
    }

    fun updateRouteType(routeType: RouteType) {
        _uiState.update {
            it.copy(
                preferences = it.preferences.copy(routeType = routeType)
            )
        }
    }

    fun updateMaxDetourMinutes(minutes: Int) {
        _uiState.update {
            it.copy(
                preferences = it.preferences.copy(maxDetourMinutes = minutes)
            )
        }
    }

    fun updateCategoryDetourTime(category: POICategory, minutes: Int?) {
        _uiState.update { state ->
            val updatedMap = state.preferences.detourWorthyCategories.toMutableMap()
            if (minutes != null) {
                updatedMap[category] = minutes
            } else {
                updatedMap.remove(category)
            }
            state.copy(
                preferences = state.preferences.copy(detourWorthyCategories = updatedMap)
            )
        }
    }

    fun geocodeDestination() {
        val query = _uiState.value.destinationQuery.trim()
        if (query.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Please enter a destination") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isGeocoding = true, errorMessage = null) }

            try {
                val location = withContext(Dispatchers.IO) {
                    val geocoder = Geocoder(context)
                    val addresses = geocoder.getFromLocationName(query, 1)

                    if (addresses.isNullOrEmpty()) {
                        throw Exception("Could not find location: $query")
                    }

                    val address = addresses.first()
                    Location(
                        latitude = address.latitude,
                        longitude = address.longitude
                    )
                }

                _uiState.update {
                    it.copy(
                        destinationLocation = location,
                        destinationName = query,
                        isGeocoding = false
                    )
                }

                Log.d(TAG, "Geocoded '$query' to: ${location.latitude}, ${location.longitude}")

            } catch (e: Exception) {
                Log.e(TAG, "Geocoding failed", e)
                _uiState.update {
                    it.copy(
                        isGeocoding = false,
                        errorMessage = "Could not find location: ${e.message}"
                    )
                }
            }
        }
    }

    fun createRouteTour() {
        val state = _uiState.value
        val currentLocation = state.currentLocation
        val destinationLocation = state.destinationLocation

        if (currentLocation == null) {
            _uiState.update { it.copy(errorMessage = "Current location not available") }
            return
        }

        if (destinationLocation == null) {
            _uiState.update { it.copy(errorMessage = "Please search for a destination first") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isCreatingTour = true, errorMessage = null) }

            try {
                val destination = TripDestination(
                    name = state.destinationName,
                    location = destinationLocation,
                    preferences = state.preferences
                )

                val result = routePOIDiscoveryService.discoverPOIsAlongRoute(
                    origin = currentLocation,
                    destination = destination,
                    userInterests = state.userInterests
                )

                when (result) {
                    is Result.Success -> {
                        _uiState.update {
                            it.copy(
                                isCreatingTour = false,
                                routeTourPlan = result.data
                            )
                        }
                        Log.d(TAG, "Route tour created: ${result.data.routePOIs.size} on-route POIs, ${result.data.detourSuggestions.size} detours")
                    }
                    is Result.Error -> {
                        _uiState.update {
                            it.copy(
                                isCreatingTour = false,
                                errorMessage = "Failed to create tour: ${result.exception.message}"
                            )
                        }
                    }
                    is Result.Loading -> {
                        // Already in loading state, no action needed
                    }
                }

            } catch (e: Exception) {
                Log.e(TAG, "Failed to create route tour", e)
                _uiState.update {
                    it.copy(
                        isCreatingTour = false,
                        errorMessage = "Failed to create tour: ${e.message}"
                    )
                }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    companion object {
        private const val TAG = "NavigationDestinationVM"
    }
}

data class NavigationDestinationUiState(
    val currentLocation: Location? = null,
    val destinationQuery: String = "",
    val destinationName: String = "",
    val destinationLocation: Location? = null,
    val preferences: RoutePreferences = RoutePreferences(),
    val userInterests: Set<UserInterest> = emptySet(),
    val isGeocoding: Boolean = false,
    val isCreatingTour: Boolean = false,
    val errorMessage: String? = null,
    val routeTourPlan: RouteTourPlan? = null
)
