package com.airoadtrip.domain.repository

import com.airoadtrip.core.models.POI
import com.airoadtrip.core.models.Tour
import com.airoadtrip.core.utils.Result
import kotlinx.coroutines.flow.Flow

interface TourRepository {
    val activeTourFlow: Flow<Tour?>
    val savedToursFlow: Flow<List<Tour>>

    suspend fun createTour(
        name: String,
        pois: List<POI>,
        interests: List<String>
    ): Result<Tour>

    suspend fun getActiveTour(): Result<Tour>

    suspend fun setActiveTour(tour: Tour): Result<Unit>

    suspend fun clearActiveTour(): Result<Unit>

    suspend fun saveTour(tour: Tour): Result<Unit>

    suspend fun getSavedTours(): Result<List<Tour>>

    suspend fun deleteTour(tourId: String): Result<Unit>

    suspend fun addPOIToActiveTour(poi: POI): Result<Unit>

    suspend fun removePOIFromActiveTour(poiId: String): Result<Unit>
}
