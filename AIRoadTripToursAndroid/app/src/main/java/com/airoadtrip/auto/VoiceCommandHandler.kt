package com.airoadtrip.auto

import androidx.car.app.CarContext
import androidx.car.app.model.Action
import androidx.car.app.model.CarIcon
import androidx.core.graphics.drawable.IconCompat
import com.airoadtrip.R

/**
 * Voice command handler for Android Auto.
 *
 * Processes voice commands such as:
 * - "Start tour"
 * - "Find nearby restaurants"
 * - "Next stop"
 * - "End tour"
 */
class VoiceCommandHandler(private val carContext: CarContext) {

    /**
     * Creates a voice search action button.
     */
    fun createVoiceSearchAction(onVoiceInput: (String) -> Unit): Action {
        return Action.Builder()
            .setTitle("Voice Search")
            .setIcon(
                CarIcon.Builder(
                    IconCompat.createWithResource(
                        carContext,
                        android.R.drawable.ic_btn_speak_now
                    )
                ).build()
            )
            .setOnClickListener {
                // Trigger voice input
                startVoiceRecognition(onVoiceInput)
            }
            .build()
    }

    /**
     * Processes voice command text.
     */
    fun processCommand(command: String): VoiceCommand? {
        val lowerCommand = command.lowercase()

        return when {
            lowerCommand.contains("start tour") -> VoiceCommand.StartTour
            lowerCommand.contains("end tour") || lowerCommand.contains("stop tour") -> VoiceCommand.EndTour
            lowerCommand.contains("next") || lowerCommand.contains("skip") -> VoiceCommand.NextPOI
            lowerCommand.contains("previous") || lowerCommand.contains("back") -> VoiceCommand.PreviousPOI
            lowerCommand.contains("find") || lowerCommand.contains("search") -> {
                // Extract search query
                val query = extractSearchQuery(lowerCommand)
                VoiceCommand.SearchPOIs(query)
            }
            lowerCommand.contains("navigate to") || lowerCommand.contains("go to") -> {
                val destination = extractDestination(lowerCommand)
                VoiceCommand.NavigateTo(destination)
            }
            else -> null
        }
    }

    private fun startVoiceRecognition(onResult: (String) -> Unit) {
        // Android Auto will handle voice recognition through the car's microphone
        // The result will be provided through the onVoiceInput callback
    }

    private fun extractSearchQuery(command: String): String {
        // Extract query after "find" or "search"
        val keywords = listOf("find", "search", "show me", "look for")
        for (keyword in keywords) {
            val index = command.indexOf(keyword)
            if (index != -1) {
                return command.substring(index + keyword.length).trim()
            }
        }
        return command
    }

    private fun extractDestination(command: String): String {
        // Extract destination after "navigate to" or "go to"
        val keywords = listOf("navigate to", "go to", "drive to")
        for (keyword in keywords) {
            val index = command.indexOf(keyword)
            if (index != -1) {
                return command.substring(index + keyword.length).trim()
            }
        }
        return command
    }
}

/**
 * Supported voice commands.
 */
sealed class VoiceCommand {
    object StartTour : VoiceCommand()
    object EndTour : VoiceCommand()
    object NextPOI : VoiceCommand()
    object PreviousPOI : VoiceCommand()
    data class SearchPOIs(val query: String) : VoiceCommand()
    data class NavigateTo(val destination: String) : VoiceCommand()
}
