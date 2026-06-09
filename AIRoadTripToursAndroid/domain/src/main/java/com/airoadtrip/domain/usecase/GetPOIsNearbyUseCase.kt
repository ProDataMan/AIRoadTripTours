package com.airoadtrip.domain.usecase

import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI
import com.airoadtrip.core.models.POICategory
import com.airoadtrip.core.utils.Result
import com.airoadtrip.domain.repository.CacheStrategy
import com.airoadtrip.domain.repository.POIRepository
import javax.inject.Inject

/**
 * Use case for getting nearby POIs.
 */
class GetPOIsNearbyUseCase @Inject constructor(
    private val poiRepository: POIRepository
) {
    suspend operator fun invoke(
        location: Location,
        radius: Int = 5000,
        categories: Set<POICategory>? = null,
        strategy: CacheStrategy = CacheStrategy.CacheFirst
    ): Result<List<POI>> {
        return poiRepository.getPOIsNear(location, radius, categories, strategy)
    }
}
