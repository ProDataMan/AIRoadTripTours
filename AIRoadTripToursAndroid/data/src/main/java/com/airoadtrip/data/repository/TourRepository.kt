package com.airoadtrip.data.repository

import com.airoadtrip.core.models.POI
import com.airoadtrip.core.models.Tour
import com.airoadtrip.core.models.TourHistory
import com.airoadtrip.core.models.UserInterest
import com.airoadtrip.core.utils.Result
import com.airoadtrip.data.cache.MemoryCache
import com.airoadtrip.data.db.dao.POIDao
import com.airoadtrip.data.db.dao.ApiUsageDao
import com.airoadtrip.data.db.dao.TourDao
import com.airoadtrip.data.db.dao.TourRunDao
import com.airoadtrip.data.db.entity.TourEntity
import com.airoadtrip.data.db.entity.TourRunEntity
import com.airoadtrip.domain.repository.TourRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repository for tour data.
 * Manages tour creation, persistence, and active tour state.
 * Active tour is kept in memory cache, saved tours persist in Room database.
 */
@Singleton
class TourRepositoryImpl @Inject constructor(
    private val memoryCache: MemoryCache,
    private val tourDao: TourDao,
    private val poiDao: POIDao,
    private val tourRunDao: TourRunDao,
    private val apiUsageDao: ApiUsageDao
) : TourRepository {

    private val _activeTourFlow = MutableStateFlow<Tour?>(null)
    override val activeTourFlow: Flow<Tour?> = _activeTourFlow.asStateFlow()

    // Saved tours flow from database - map entities to domain models with POIs
    override val savedToursFlow: Flow<List<Tour>> = tourDao.getAllToursFlow().map { tourEntities ->
        tourEntities.mapNotNull { entity ->
            try {
                // Fetch POIs for this tour
                val pois = entity.poiIds.mapNotNull { poiId ->
                    poiDao.getById(poiId)?.toDomain()
                }

                // Only return tour if we found all POIs
                if (pois.size == entity.poiIds.size) {
                    entity.toDomain(pois)
                } else {
                    null
                }
            } catch (e: Exception) {
                null
            }
        }
    }

    /**
     * Create a new tour.
     */
    override suspend fun createTour(
        name: String,
        pois: List<POI>,
        interests: List<String>
    ): Result<Tour> = withContext(Dispatchers.IO) {
        try {
            val userInterests = interests.mapNotNull { interestString ->
                try {
                    UserInterest.valueOf(interestString.uppercase().replace(" ", "_"))
                } catch (e: IllegalArgumentException) {
                    null
                }
            }.toSet()

            val tour = Tour(
                id = UUID.randomUUID().toString(),
                name = name,
                pois = pois,
                userInterests = userInterests,
                createdAt = System.currentTimeMillis()
            )

            Result.Success(tour)
        } catch (e: Exception) {
            Result.error(Exception("Failed to create tour: ${e.message}", e))
        }
    }

    /**
     * Get active tour.
     */
    override suspend fun getActiveTour(): Result<Tour> = withContext(Dispatchers.IO) {
        _activeTourFlow.value?.let {
            return@withContext Result.Success(it)
        }

        memoryCache.get<Tour>(ACTIVE_TOUR_KEY)?.let {
            _activeTourFlow.value = it
            return@withContext Result.Success(it)
        }

        Result.error(Exception("No active tour"))
    }

    /**
     * Set active tour.
     */
    override suspend fun setActiveTour(tour: Tour): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            _activeTourFlow.value = tour
            memoryCache.put(ACTIVE_TOUR_KEY, tour)
            Result.Success(Unit)
        } catch (e: Exception) {
            Result.error(Exception("Failed to set active tour: ${e.message}", e))
        }
    }

    /**
     * Clear active tour.
     */
    override suspend fun clearActiveTour(): Result<Unit> = withContext(Dispatchers.IO) {
        _activeTourFlow.value = null
        memoryCache.remove(ACTIVE_TOUR_KEY)
        Result.Success(Unit)
    }

    /**
     * Save a tour to database.
     */
    override suspend fun saveTour(tour: Tour): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            // Convert domain model to entity and save to database
            val tourEntity = TourEntity.fromDomain(tour)
            tourDao.insert(tourEntity)
            Result.Success(Unit)
        } catch (e: Exception) {
            Result.error(Exception("Failed to save tour: ${e.message}", e))
        }
    }

    /**
     * Get all saved tours from database.
     */
    override suspend fun getSavedTours(): Result<List<Tour>> = withContext(Dispatchers.IO) {
        try {
            val tourEntities = tourDao.getAllTours()

            val tours = tourEntities.mapNotNull { entity ->
                try {
                    // Fetch POIs for this tour
                    val pois = entity.poiIds.mapNotNull { poiId ->
                        poiDao.getById(poiId)?.toDomain()
                    }

                    // Only return tour if we found all POIs
                    if (pois.size == entity.poiIds.size) {
                        entity.toDomain(pois)
                    } else {
                        null
                    }
                } catch (e: Exception) {
                    null
                }
            }

            Result.Success(tours)
        } catch (e: Exception) {
            Result.error(Exception("Failed to fetch saved tours: ${e.message}", e))
        }
    }

    /**
     * Delete a saved tour from database.
     */
    override suspend fun deleteTour(tourId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            tourDao.deleteById(tourId)
            Result.Success(Unit)
        } catch (e: Exception) {
            Result.error(Exception("Failed to delete tour: ${e.message}", e))
        }
    }

    /**
     * Add POI to active tour.
     */
    override suspend fun addPOIToActiveTour(poi: POI): Result<Unit> = withContext(Dispatchers.IO) {
        val activeTour = _activeTourFlow.value
            ?: return@withContext Result.error(Exception("No active tour"))

        val updatedPOIs = activeTour.pois.toMutableList().apply { add(poi) }
        val updatedTour = activeTour.copy(pois = updatedPOIs)

        setActiveTour(updatedTour)
    }

    /**
     * Remove POI from active tour.
     */
    override suspend fun removePOIFromActiveTour(poiId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val activeTour = _activeTourFlow.value
            ?: return@withContext Result.error(Exception("No active tour"))

        val updatedPOIs = activeTour.pois.filterNot { it.id == poiId }
        val updatedTour = activeTour.copy(pois = updatedPOIs)

        setActiveTour(updatedTour)
    }

    // MARK: - Tour runs

    override suspend fun startTourRun(
        tourId: String,
        tourName: String,
        poiCount: Int
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val runId = UUID.randomUUID().toString()
            tourRunDao.insert(
                TourRunEntity(
                    id = runId,
                    tourId = tourId,
                    tourName = tourName,
                    startedAt = System.currentTimeMillis(),
                    endedAt = null,
                    completed = false,
                    poisTotal = poiCount,
                    poisNarrated = 0,
                    distanceMiles = 0.0
                )
            )
            Result.Success(runId)
        } catch (e: Exception) {
            Result.error(Exception("Failed to start tour run: ${e.message}", e))
        }
    }

    override suspend fun finishTourRun(
        runId: String,
        completed: Boolean,
        poisNarrated: Int,
        distanceMiles: Double
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            tourRunDao.finish(runId, System.currentTimeMillis(), completed, poisNarrated, distanceMiles)
            Result.Success(Unit)
        } catch (e: Exception) {
            Result.error(Exception("Failed to finish tour run: ${e.message}", e))
        }
    }

    override suspend fun getTourRuns(): Result<List<TourHistory>> = withContext(Dispatchers.IO) {
        try {
            val runs = tourRunDao.getAll().map { run ->
                run.toDomain().copy(costUsd = apiUsageDao.getCostForTourRun(run.id))
            }
            Result.Success(runs)
        } catch (e: Exception) {
            Result.error(Exception("Failed to load tour history: ${e.message}", e))
        }
    }

    override suspend fun deleteTourRun(runId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            tourRunDao.deleteById(runId)
            Result.Success(Unit)
        } catch (e: Exception) {
            Result.error(Exception("Failed to delete tour run: ${e.message}", e))
        }
    }

    companion object {
        private const val ACTIVE_TOUR_KEY = "active_tour"
    }
}
