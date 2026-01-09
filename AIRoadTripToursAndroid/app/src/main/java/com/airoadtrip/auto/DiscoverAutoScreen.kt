package com.airoadtrip.auto

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.*
import androidx.lifecycle.lifecycleScope
import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI
import com.airoadtrip.domain.usecase.GetPOIsNearbyUseCase
import kotlinx.coroutines.launch

/**
 * Discover screen for Android Auto.
 *
 * Shows nearby POIs with:
 * - POI list with categories
 * - Distance information
 * - Quick actions (add to tour, navigate)
 */
class DiscoverAutoScreen(
    carContext: CarContext,
    private val getPOIsNearbyUseCase: GetPOIsNearbyUseCase
) : Screen(carContext) {

    private var pois: List<POI> = emptyList()
    private var isLoading = true
    private var errorMessage: String? = null

    init {
        lifecycleScope.launch {
            loadNearbyPOIs()
        }
    }

    override fun onGetTemplate(): Template {
        // TODO: Implement Android Auto template support
        return MessageTemplate.Builder("Android Auto Support Coming Soon")
            .setHeaderAction(Action.BACK)
            .build()
    }

    private fun showPOIDetails(poi: POI) {
        // TODO: Navigate to POI detail screen or add to tour
    }

    private suspend fun loadNearbyPOIs() {
        isLoading = true
        errorMessage = null
        invalidate()

        // Get user's current location (mock for now)
        val location = Location(latitude = 37.7749, longitude = -122.4194) // San Francisco
        val radiusMeters = (50.0 * 1609.34).toInt()

        getPOIsNearbyUseCase(
            location = location,
            radius = radiusMeters
        ).fold(
            onSuccess = { poiList ->
                pois = poiList
                isLoading = false
                invalidate()
            },
            onFailure = { error ->
                errorMessage = error.message ?: "Failed to load POIs"
                isLoading = false
                invalidate()
            }
        )
    }
}
