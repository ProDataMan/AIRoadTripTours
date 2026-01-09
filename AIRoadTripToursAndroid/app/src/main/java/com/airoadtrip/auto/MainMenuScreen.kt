package com.airoadtrip.auto

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.*
import androidx.lifecycle.lifecycleScope
import com.airoadtrip.domain.usecase.GetActiveTourUseCase
import com.airoadtrip.domain.usecase.GetPOIsNearbyUseCase
import kotlinx.coroutines.launch

/**
 * Main menu screen for Android Auto.
 *
 * Provides the main entry point with options for:
 * - Continuing active tour
 * - Discovering nearby POIs
 * - Accessing saved tours
 */
class MainMenuScreen(
    carContext: CarContext,
    private val getActiveTourUseCase: GetActiveTourUseCase,
    private val getPOIsNearbyUseCase: GetPOIsNearbyUseCase,
    private val screenFactory: CarScreenFactory
) : Screen(carContext) {

    private var hasActiveTour = false
    private val voiceCommandHandler = VoiceCommandHandler(carContext)

    init {
        lifecycleScope.launch {
            checkForActiveTour()
        }
    }

    override fun onGetTemplate(): Template {
        return ListTemplate.Builder().apply {
            setTitle("AI Road Trip Tours")
            setHeaderAction(Action.APP_ICON)

            // Add voice search action
            setActionStrip(
                ActionStrip.Builder()
                    .addAction(
                        voiceCommandHandler.createVoiceSearchAction { voiceInput ->
                            handleVoiceCommand(voiceInput)
                        }
                    )
                    .build()
            )

            // Build menu items
            val itemListBuilder = ItemList.Builder()

            // Active tour option (if available)
            if (hasActiveTour) {
                itemListBuilder.addItem(
                    Row.Builder()
                        .setTitle("Continue Tour")
                        .setBrowsable(true)
                        .setOnClickListener {
                            screenManager.push(
                                screenFactory.createTourNavigationScreen(carContext)
                            )
                        }
                        .build()
                )
            }

            // Discover nearby POIs
            itemListBuilder.addItem(
                Row.Builder()
                    .setTitle("Discover Nearby")
                    .setOnClickListener {
                        screenManager.push(
                            screenFactory.createDiscoverScreen(carContext)
                        )
                    }
                    .build()
            )

            // Settings/Help
            itemListBuilder.addItem(
                Row.Builder()
                    .setTitle("About")
                    .setOnClickListener {
                        // Show about dialog
                    }
                    .build()
            )

            setSingleList(itemListBuilder.build())
        }.build()
    }

    private fun handleVoiceCommand(voiceInput: String) {
        when (val command = voiceCommandHandler.processCommand(voiceInput)) {
            is VoiceCommand.StartTour -> {
                if (hasActiveTour) {
                    screenManager.push(
                        screenFactory.createTourNavigationScreen(carContext)
                    )
                }
            }
            is VoiceCommand.SearchPOIs -> {
                screenManager.push(
                    screenFactory.createDiscoverScreen(carContext)
                )
            }
            else -> {
                // Command not applicable on main menu
            }
        }
    }

    private suspend fun checkForActiveTour() {
        getActiveTourUseCase().onSuccess { activeTour ->
            hasActiveTour = activeTour != null
            invalidate() // Refresh template
        }
    }
}
