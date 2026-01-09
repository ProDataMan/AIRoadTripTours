package com.airoadtrip.auto

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import com.airoadtrip.domain.usecase.GetActiveTourUseCase
import com.airoadtrip.domain.usecase.GetPOIsNearbyUseCase
import javax.inject.Inject

/**
 * Factory for creating Car App Sessions.
 */
class CarSessionFactory @Inject constructor(
    private val screenFactory: CarScreenFactory
) {
    fun create(): Session {
        return AIRoadTripCarSession(screenFactory)
    }
}

/**
 * Factory for creating Car App Screens.
 */
class CarScreenFactory @Inject constructor(
    private val getActiveTourUseCase: GetActiveTourUseCase,
    private val getPOIsNearbyUseCase: GetPOIsNearbyUseCase
) {
    fun createMainScreen(carContext: CarContext): Screen {
        return MainMenuScreen(
            carContext = carContext,
            getActiveTourUseCase = getActiveTourUseCase,
            getPOIsNearbyUseCase = getPOIsNearbyUseCase,
            screenFactory = this
        )
    }

    fun createTourNavigationScreen(carContext: CarContext): Screen {
        return TourNavigationScreen(
            carContext = carContext,
            getActiveTourUseCase = getActiveTourUseCase
        )
    }

    fun createDiscoverScreen(carContext: CarContext): Screen {
        return DiscoverAutoScreen(
            carContext = carContext,
            getPOIsNearbyUseCase = getPOIsNearbyUseCase
        )
    }
}
