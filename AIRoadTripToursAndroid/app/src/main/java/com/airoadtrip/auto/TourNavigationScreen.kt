package com.airoadtrip.auto

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.*
import androidx.lifecycle.lifecycleScope
import com.airoadtrip.domain.model.ActiveTour
import com.airoadtrip.domain.usecase.GetActiveTourUseCase
import kotlinx.coroutines.launch

/**
 * Tour navigation screen for Android Auto.
 *
 * Displays:
 * - Current POI information
 * - Next POI preview
 * - Distance and ETA
 * - Tour progress
 * - Navigation controls
 */
class TourNavigationScreen(
    carContext: CarContext,
    private val getActiveTourUseCase: GetActiveTourUseCase
) : Screen(carContext) {

    private var activeTour: ActiveTour? = null
    private var isLoading = true
    private val voiceCommandHandler = VoiceCommandHandler(carContext)

    init {
        lifecycleScope.launch {
            loadActiveTour()
        }
    }

    override fun onGetTemplate(): Template {
        // TODO: Implement Android Auto template support
        return MessageTemplate.Builder("Android Auto Support Coming Soon")
            .setHeaderAction(Action.BACK)
            .build()
    }

    private fun handleVoiceCommand(voiceInput: String) {
        // TODO: Implement voice command handling
    }

    private suspend fun loadActiveTour() {
        isLoading = true
        invalidate()

        getActiveTourUseCase().fold(
            onSuccess = { tour ->
                activeTour = tour
                isLoading = false
                invalidate()
            },
            onFailure = { _ ->
                activeTour = null
                isLoading = false
                invalidate()
            }
        )
    }
}
