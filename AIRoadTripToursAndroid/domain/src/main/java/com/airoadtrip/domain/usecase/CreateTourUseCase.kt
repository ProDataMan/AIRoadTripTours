package com.airoadtrip.domain.usecase

import com.airoadtrip.core.models.POI
import com.airoadtrip.core.models.Tour
import com.airoadtrip.core.utils.Result
import com.airoadtrip.domain.repository.TourRepository
import javax.inject.Inject

/**
 * Use case for creating a new tour.
 */
class CreateTourUseCase @Inject constructor(
    private val tourRepository: TourRepository
) {
    suspend operator fun invoke(
        name: String,
        pois: List<POI>,
        interests: List<String>
    ): Result<Tour> {
        return tourRepository.createTour(name, pois, interests)
    }
}
