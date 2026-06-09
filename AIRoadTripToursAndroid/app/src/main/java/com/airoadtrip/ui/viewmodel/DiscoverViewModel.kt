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
    private val userProfileRepository: com.airoadtrip.domain.repository.UserProfileRepository,
    private val locationService: com.airoadtrip.domain.service.LocationService,
    private val aiService: com.airoadtrip.domain.repository.AIService,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(DiscoverUiState())
    val uiState: StateFlow<DiscoverUiState> = _uiState.asStateFlow()

    /**
     * Initializes the discover screen by getting current location and loading user preferences.
     * Does NOT automatically search - user must trigger search explicitly.
     */
    fun initialize() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }

            // Load user profile to get preferred categories
            val preferredCategories = mutableSetOf<com.airoadtrip.core.models.POICategory>()
            var homeLocation: Location? = null

            userProfileRepository.getProfile().fold(
                onSuccess = { profile ->
                    preferredCategories.addAll(profile.getPreferredPOICategories())
                    homeLocation = profile.homeLocation
                    Log.d("DiscoverViewModel", "Loaded ${preferredCategories.size} preferred categories from profile")
                },
                onFailure = { error ->
                    Log.w("DiscoverViewModel", "Failed to load profile: ${error.message}")
                }
            )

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
                    searchLocation = locationName,
                    profileCategories = preferredCategories,
                    selectedCategories = preferredCategories, // Auto-select saved categories
                    isLoading = false
                )
            }
            // DO NOT call fetchNearbyPOIs - user must press search button

            // Pre-warm cache for home location if set and different from current location
            if (homeLocation != null && preferredCategories.isNotEmpty()) {
                val savedHomeLocation = homeLocation // Create immutable reference for closure
                val distanceToHome = location.distanceTo(savedHomeLocation)
                if (distanceToHome > 5.0) { // More than 5 miles away from home
                    prewarmCacheForLocation(savedHomeLocation, preferredCategories)
                }
            }
        }
    }

    /**
     * Pre-warms the cache by fetching POIs for a location in the background.
     * This runs with low priority and doesn't affect UI.
     */
    private fun prewarmCacheForLocation(location: Location, categories: Set<com.airoadtrip.core.models.POICategory>) {
        viewModelScope.launch(Dispatchers.IO) {
            Log.d("DiscoverViewModel", "Pre-warming cache for home location...")
            try {
                getPOIsNearbyUseCase(
                    location = location,
                    radius = 40234, // 25 miles in meters
                    categories = categories,
                    strategy = com.airoadtrip.domain.repository.CacheStrategy.NetworkOnly
                )
                Log.d("DiscoverViewModel", "✅ Cache pre-warmed successfully")
            } catch (e: Exception) {
                Log.w("DiscoverViewModel", "Cache pre-warming failed (non-critical)", e)
            }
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
        radiusMiles: Double = 25.0,
        interests: List<String>? = null,
        categories: Set<com.airoadtrip.core.models.POICategory>? = null
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }

            // Convert miles to meters (1 mile = 1609.34 meters)
            val radiusMeters = (radiusMiles * 1609.34).toInt()

            getPOIsNearbyUseCase(
                location = location,
                radius = radiusMeters,
                categories = categories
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
     * Automatically generates tour summary narration when first POI is selected.
     */
    fun togglePOISelection(poi: POI) {
        val previousCount = _uiState.value.selectedPOIs.size

        _uiState.update { state ->
            val selectedPOIs = state.selectedPOIs.toMutableList()
            if (selectedPOIs.contains(poi)) {
                selectedPOIs.remove(poi)
            } else {
                selectedPOIs.add(poi)
            }
            state.copy(selectedPOIs = selectedPOIs)
        }

        // Generate tour summary narration when first POI is selected
        val newCount = _uiState.value.selectedPOIs.size
        if (previousCount == 0 && newCount == 1) {
            generateTourSummaryNarration()
        }
    }

    /**
     * Generates tour summary narration in the background.
     * Called automatically when the first POI is selected.
     */
    private fun generateTourSummaryNarration() {
        viewModelScope.launch(Dispatchers.IO) {
            val selectedPOIs = _uiState.value.selectedPOIs
            if (selectedPOIs.isEmpty()) return@launch

            Log.d("DiscoverViewModel", "Generating tour summary narration for ${selectedPOIs.size} POI(s)...")

            // Get user interests for narration context
            val userInterests = mutableListOf<String>()
            userProfileRepository.getProfile().fold(
                onSuccess = { profile ->
                    userInterests.addAll(profile.interests.map { it.name })
                },
                onFailure = { /* Continue without interests */ }
            )

            // Generate tour introduction narration
            when (val result = aiService.generateTourIntroduction(
                tourName = null,
                pois = selectedPOIs,
                userInterests = userInterests.ifEmpty { null }
            )) {
                is com.airoadtrip.core.utils.Result.Success -> {
                    Log.d("DiscoverViewModel", "Tour summary narration generated successfully")
                    // Store in tour repository cache or state for later use
                }
                is com.airoadtrip.core.utils.Result.Error -> {
                    Log.e("DiscoverViewModel", "Failed to generate tour summary narration", result.exception)
                }
                is com.airoadtrip.core.utils.Result.Loading -> { /* Ignore */ }
            }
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
     * Generates detail narrations for all POIs in the background.
     */
    fun setActiveTourAndNavigate(tour: Tour) {
        viewModelScope.launch {
            tourRepository.setActiveTour(tour)
            // Generate detail narrations in background
            generateDetailNarrationsInBackground(tour)
        }
    }

    /**
     * Starts a tour by setting it as active and preparing for navigation.
     * Generates detail narrations for all POIs in the background.
     */
    fun startTour(tour: Tour) {
        viewModelScope.launch {
            tourRepository.setActiveTour(tour)
            _uiState.update { it.copy(tourToStart = tour) }
            // Generate detail narrations in background
            generateDetailNarrationsInBackground(tour)
        }
    }

    /**
     * Generates detail narrations for all POIs in the tour in the background.
     * This runs concurrently and doesn't block UI or navigation.
     */
    private fun generateDetailNarrationsInBackground(tour: Tour) {
        viewModelScope.launch(Dispatchers.IO) {
            Log.d("DiscoverViewModel", "Generating detail narrations for ${tour.pois.size} POIs in background...")

            // Get user interests for narration context
            val userInterests = mutableListOf<String>()
            userProfileRepository.getProfile().fold(
                onSuccess = { profile ->
                    userInterests.addAll(profile.interests.map { it.name })
                },
                onFailure = { /* Continue without interests */ }
            )

            // Generate narrations for each POI in parallel
            tour.pois.forEachIndexed { index, poi ->
                launch {
                    val previousPOIs = if (index > 0) tour.pois.subList(0, index) else emptyList()
                    val distanceFromPrevious = if (index > 0) {
                        calculateDistance(tour.pois[index - 1].location, poi.location)
                    } else null

                    when (val result = aiService.generatePOINarration(
                        poi = poi,
                        context = com.airoadtrip.domain.repository.AIContext(
                            previousPOIs = previousPOIs,
                            userInterests = userInterests.ifEmpty { null },
                            distanceFromPrevious = distanceFromPrevious
                        ),
                        style = com.airoadtrip.domain.repository.AIStyle.EDUCATIONAL
                    )) {
                        is com.airoadtrip.core.utils.Result.Success -> {
                            Log.d("DiscoverViewModel", "Detail narration generated for ${poi.name}")
                            // Store in narration cache or tour repository
                        }
                        is com.airoadtrip.core.utils.Result.Error -> {
                            Log.e("DiscoverViewModel", "Failed to generate detail narration for ${poi.name}", result.exception)
                        }
                        is com.airoadtrip.core.utils.Result.Loading -> { /* Ignore */ }
                    }
                }
            }
        }
    }

    /**
     * Calculates distance in miles between two locations.
     */
    private fun calculateDistance(from: com.airoadtrip.core.models.Location, to: com.airoadtrip.core.models.Location): Double {
        val earthRadius = 3958.8 // Earth radius in miles

        val lat1 = Math.toRadians(from.latitude)
        val lat2 = Math.toRadians(to.latitude)
        val deltaLat = Math.toRadians(to.latitude - from.latitude)
        val deltaLon = Math.toRadians(to.longitude - from.longitude)

        val a = Math.sin(deltaLat / 2) * Math.sin(deltaLat / 2) +
                Math.cos(lat1) * Math.cos(lat2) *
                Math.sin(deltaLon / 2) * Math.sin(deltaLon / 2)

        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))

        return earthRadius * c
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
     * Toggles category selection for POI search filtering.
     */
    fun toggleCategorySelection(category: com.airoadtrip.core.models.POICategory) {
        _uiState.update { state ->
            val selectedCategories = state.selectedCategories.toMutableSet()
            if (selectedCategories.contains(category)) {
                selectedCategories.remove(category)
            } else {
                selectedCategories.add(category)
            }
            state.copy(selectedCategories = selectedCategories)
        }
    }

    /**
     * Saves current category selections to user profile.
     */
    fun saveCategoryPreferences() {
        viewModelScope.launch {
            val selectedCategories = _uiState.value.selectedCategories
            userProfileRepository.getProfile().fold(
                onSuccess = { profile ->
                    val updatedProfile = profile.copy(preferredCategories = selectedCategories)
                    userProfileRepository.saveProfile(updatedProfile)
                    Log.d("DiscoverViewModel", "Saved ${selectedCategories.size} category preferences to profile")
                },
                onFailure = { error ->
                    Log.e("DiscoverViewModel", "Failed to save category preferences", error)
                }
            )
        }
    }

    /**
     * Triggers POI search with currently selected categories.
     * User must call this explicitly via search button.
     */
    fun searchWithSelectedCategories() {
        val location = _uiState.value.currentLocation
        if (location == null) {
            _uiState.update { it.copy(error = "Location not available") }
            return
        }

        val selectedCategories = _uiState.value.selectedCategories
        if (selectedCategories.isEmpty()) {
            _uiState.update { it.copy(error = "Please select at least one category") }
            return
        }

        // Save preferences for next time
        saveCategoryPreferences()

        // Trigger search with selected categories
        fetchNearbyPOIs(location, categories = selectedCategories)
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
    val profileCategories: Set<com.airoadtrip.core.models.POICategory> = emptySet(), // Categories from user profile
    val selectedCategories: Set<com.airoadtrip.core.models.POICategory> = emptySet(), // Currently selected categories for search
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
