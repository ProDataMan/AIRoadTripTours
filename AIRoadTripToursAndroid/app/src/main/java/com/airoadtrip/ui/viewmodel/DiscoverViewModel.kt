package com.airoadtrip.ui.viewmodel

import android.content.Context
import android.location.Geocoder
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI
import com.airoadtrip.domain.usecase.CreateTourUseCase
import com.airoadtrip.domain.usecase.GetPOIsNearbyUseCase
import com.airoadtrip.core.models.Tour
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject

/**
 * ViewModel for POI discovery and tour creation.
 *
 * Manages:
 * - Fetching nearby POIs
 * - Filtering by interests
 * - Tour creation
 * - Selected POIs
 */
@HiltViewModel
class DiscoverViewModel @Inject constructor(
    private val getPOIsNearbyUseCase: GetPOIsNearbyUseCase,
    private val createTourUseCase: CreateTourUseCase,
    private val tourRepository: com.airoadtrip.domain.repository.TourRepository,
    private val locationService: com.airoadtrip.domain.service.LocationService,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(DiscoverUiState())
    val uiState: StateFlow<DiscoverUiState> = _uiState.asStateFlow()

    /**
     * Initializes the discover screen by getting current location and fetching nearby POIs.
     */
    fun initialize() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }

            val location = locationService.getCurrentLocation()
            if (location == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = "Unable to get current location. Please check location services."
                    )
                }
                return@launch
            }

            val locationName = getLocationName(location)
            _uiState.update {
                it.copy(
                    currentLocation = location,
                    searchLocation = locationName
                )
            }
            fetchNearbyPOIs(location)
        }
    }

    /**
     * Sets a custom location to search for POIs.
     * Pass null to use current location.
     */
    fun setSearchLocation(location: Location?) {
        viewModelScope.launch {
            val targetLocation = location ?: locationService.getCurrentLocation()
            if (targetLocation == null) {
                _uiState.update {
                    it.copy(error = "Unable to get location")
                }
                return@launch
            }

            val locationName = getLocationName(targetLocation)
            _uiState.update {
                it.copy(
                    currentLocation = targetLocation,
                    searchLocation = locationName
                )
            }
            fetchNearbyPOIs(targetLocation)
        }
    }

    /**
     * Searches for POIs in a specific location by geocoding the location name.
     */
    fun searchLocation(locationQuery: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }

            try {
                val location = geocodeLocation(locationQuery)
                if (location != null) {
                    val locationName = getLocationName(location)
                    _uiState.update {
                        it.copy(
                            currentLocation = location,
                            searchLocation = locationName
                        )
                    }
                    fetchNearbyPOIs(location)
                } else {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = "Location not found: $locationQuery"
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e("DiscoverViewModel", "Location search failed", e)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = "Failed to search location: ${e.message}"
                    )
                }
            }
        }
    }

    /**
     * Geocodes a location name to coordinates.
     */
    private suspend fun geocodeLocation(locationQuery: String): Location? = withContext(Dispatchers.IO) {
        try {
            val geocoder = Geocoder(context, Locale.getDefault())
            val addresses = geocoder.getFromLocationName(locationQuery, 1)

            if (!addresses.isNullOrEmpty()) {
                val address = addresses[0]
                return@withContext Location(
                    latitude = address.latitude,
                    longitude = address.longitude
                )
            }
        } catch (e: Exception) {
            Log.e("DiscoverViewModel", "Geocoding location name failed", e)
        }

        return@withContext null
    }

    /**
     * Gets a human-readable location name from coordinates using reverse geocoding.
     */
    private suspend fun getLocationName(location: Location): String = withContext(Dispatchers.IO) {
        try {
            val geocoder = Geocoder(context, Locale.getDefault())
            val addresses = geocoder.getFromLocation(location.latitude, location.longitude, 1)

            if (!addresses.isNullOrEmpty()) {
                val address = addresses[0]
                val city = address.locality ?: address.subAdminArea
                val state = address.adminArea

                return@withContext when {
                    city != null && state != null -> "$city, $state"
                    city != null -> city
                    state != null -> state
                    else -> "Current Location"
                }
            }
        } catch (e: Exception) {
            Log.e("DiscoverViewModel", "Geocoding failed", e)
        }

        return@withContext "Current Location"
    }

    /**
     * Fetches POIs near the given location.
     */
    fun fetchNearbyPOIs(
        location: Location,
        radiusMiles: Double = 50.0,
        interests: List<String>? = null
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }

            // Convert miles to meters (1 mile = 1609.34 meters)
            val radiusMeters = (radiusMiles * 1609.34).toInt()

            getPOIsNearbyUseCase(
                location = location,
                radius = radiusMeters
            ).fold(
                onSuccess = { pois ->
                    // Sort by distance before storing
                    val sortedPOIs = pois.sortedBy { it.distance ?: Double.MAX_VALUE }
                    _uiState.update {
                        it.copy(
                            pois = sortedPOIs,
                            filteredPOIs = sortedPOIs, // Initialize filteredPOIs with sorted POIs
                            isLoading = false,
                            currentLocation = location
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = error.message ?: "Failed to fetch POIs"
                        )
                    }
                }
            )
        }
    }

    /**
     * Toggles POI selection for tour creation.
     */
    fun togglePOISelection(poi: POI) {
        _uiState.update { state ->
            val selectedPOIs = state.selectedPOIs.toMutableList()
            if (selectedPOIs.contains(poi)) {
                selectedPOIs.remove(poi)
            } else {
                selectedPOIs.add(poi)
            }
            state.copy(selectedPOIs = selectedPOIs)
        }
    }

    /**
     * Creates a tour from selected POIs and saves it to the repository.
     */
    fun createTour(tourName: String? = null, interests: List<String> = emptyList()) {
        viewModelScope.launch {
            val state = _uiState.value

            if (state.selectedPOIs.isEmpty()) {
                _uiState.update { it.copy(error = "Please select at least one POI") }
                return@launch
            }

            _uiState.update { it.copy(isCreatingTour = true, error = null) }

            createTourUseCase(
                name = tourName ?: "My Tour",
                pois = state.selectedPOIs,
                interests = interests
            ).fold(
                onSuccess = { tour ->
                    // Save the tour to the repository
                    tourRepository.saveTour(tour).fold(
                    onSuccess = {
                        _uiState.update {
                            it.copy(
                                isCreatingTour = false,
                                selectedPOIs = emptyList(), // Clear selection
                                createdTourId = tour.id // Set created tour ID for navigation
                            )
                        }
                    },
                        onFailure = { error ->
                            _uiState.update {
                                it.copy(
                                    isCreatingTour = false,
                                    error = error.message ?: "Failed to save tour"
                                )
                            }
                        }
                    )
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isCreatingTour = false,
                            error = error.message ?: "Failed to create tour"
                        )
                    }
                }
            )
        }
    }

    /**
     * Filters POIs by search query.
     */
    fun searchPOIs(query: String) {
        _uiState.update { state ->
            state.copy(searchQuery = query)
        }
        applyFiltersAndSort()
    }

    /**
     * Filters POIs by category.
     */
    fun filterByCategory(category: com.airoadtrip.core.models.POICategory?) {
        _uiState.update { state ->
            state.copy(selectedCategory = category)
        }
        applyFiltersAndSort()
    }

    /**
     * Sorts POIs by the specified criteria.
     */
    fun sortPOIs(sortBy: SortBy) {
        _uiState.update { state ->
            state.copy(sortBy = sortBy)
        }
        applyFiltersAndSort()
    }

    /**
     * Clears all filters and sort.
     */
    fun clearFilters() {
        _uiState.update { state ->
            state.copy(
                searchQuery = "",
                selectedCategory = null,
                sortBy = SortBy.DISTANCE,
                filteredPOIs = state.pois
            )
        }
    }

    /**
     * Applies all active filters and sorting.
     */
    private fun applyFiltersAndSort() {
        _uiState.update { state ->
            var filtered = state.pois

            // Apply search filter
            if (state.searchQuery.isNotBlank()) {
                filtered = filtered.filter { poi ->
                    poi.name.contains(state.searchQuery, ignoreCase = true) ||
                    poi.description?.contains(state.searchQuery, ignoreCase = true) == true ||
                    poi.category.displayName.contains(state.searchQuery, ignoreCase = true)
                }
            }

            // Apply category filter
            state.selectedCategory?.let { category ->
                filtered = filtered.filter { poi -> poi.category == category }
            }

            // Apply sorting
            filtered = when (state.sortBy) {
                SortBy.DISTANCE -> filtered.sortedBy { it.distance ?: Double.MAX_VALUE }
                SortBy.NAME -> filtered.sortedBy { it.name }
                SortBy.CATEGORY -> filtered.sortedBy { it.category.displayName }
            }

            state.copy(filteredPOIs = filtered)
        }
    }

    /**
     * Sets a tour as active in the repository (called before navigating to TourScreen).
     */
    fun setActiveTourAndNavigate(tour: Tour) {
        viewModelScope.launch {
            tourRepository.setActiveTour(tour)
        }
    }

    /**
     * Starts a tour by setting it as active and preparing for navigation.
     */
    fun startTour(tour: Tour) {
        viewModelScope.launch {
            tourRepository.setActiveTour(tour)
            _uiState.update { it.copy(tourToStart = tour) }
        }
    }

    /**
     * Clears the created tour ID after navigation completes.
     */
    fun clearCreatedTourId() {
        _uiState.update { it.copy(createdTourId = null) }
    }

    /**
     * Loads a tour by ID and sets it as the tour to start.
     */
    fun loadAndStartTour(tourId: String) {
        viewModelScope.launch {
            tourRepository.getSavedTours().fold(
                onSuccess = { tours ->
                    val tour = tours.find { it.id == tourId }
                    if (tour != null) {
                        startTour(tour)
                    }
                },
                onFailure = {
                    // Handle error
                }
            )
        }
    }

    /**
     * Clears the tour to start after navigation completes.
     */
    fun clearTourToStart() {
        _uiState.update { it.copy(tourToStart = null) }
    }

    /**
     * Clears error state.
     */
    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }
}

/**
 * Sorting options for POI list.
 */
enum class SortBy {
    DISTANCE,
    NAME,
    CATEGORY
}

/**
 * UI state for Discover screen.
 */
data class DiscoverUiState(
    val pois: List<POI> = emptyList(),
    val filteredPOIs: List<POI> = emptyList(),
    val selectedPOIs: List<POI> = emptyList(),
    val currentLocation: Location? = null,
    val searchLocation: String = "Current Location",
    val isLoading: Boolean = false,
    val isCreatingTour: Boolean = false,
    val createdTourId: String? = null, // ID of newly created tour for navigation
    val tourToStart: Tour? = null, // Tour that user wants to start
    val searchQuery: String = "",
    val selectedCategory: com.airoadtrip.core.models.POICategory? = null,
    val sortBy: SortBy = SortBy.DISTANCE,
    val error: String? = null
) {
    /**
     * Returns the POIs to display (filtered and sorted).
     * filteredPOIs is always kept in sync with current filters and sorting.
     */
    val displayPOIs: List<POI> get() = filteredPOIs

    /**
     * Returns true if a POI is selected.
     */
    fun isPOISelected(poi: POI): Boolean = selectedPOIs.contains(poi)

    /**
     * Returns the number of selected POIs.
     */
    val selectedCount: Int get() = selectedPOIs.size
}
