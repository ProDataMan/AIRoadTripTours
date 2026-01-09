package com.airoadtrip.domain.usecase

import com.airoadtrip.core.models.POI
import com.airoadtrip.core.utils.Result
import com.airoadtrip.domain.repository.POIRepository
import javax.inject.Inject

/**
 * Use case for getting POI details by ID.
 */
class GetPOIDetailUseCase @Inject constructor(
    private val poiRepository: POIRepository
) {
    suspend operator fun invoke(poiId: String): Result<POI> {
        return poiRepository.getPOIById(poiId)
    }
}
