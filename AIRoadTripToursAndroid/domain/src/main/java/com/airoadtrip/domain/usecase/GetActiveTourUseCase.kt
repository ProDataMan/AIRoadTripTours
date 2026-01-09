package com.airoadtrip.domain.usecase

import com.airoadtrip.core.utils.Result
import com.airoadtrip.domain.model.ActiveTour
import com.airoadtrip.domain.repository.TourRepository
import javax.inject.Inject

/**
 * Use case for getting the active tour.
 */
class GetActiveTourUseCase @Inject constructor(
    private val tourRepository: TourRepository
) {
    suspend operator fun invoke(): Result<ActiveTour> {
        return tourRepository.getActiveTour().fold(
            onSuccess = { tour ->
                // Convert Tour to ActiveTour
                Result.Success(
                    ActiveTour(
                        tourId = tour.id,
                        tourName = tour.name,
                        pois = tour.pois,
                        currentPOI = tour.pois.firstOrNull(),
                        currentPOIIndex = 0,
                        startLocation = null
                    )
                )
            },
            onFailure = { error ->
                Result.Error(error)
            }
        )
    }
}
