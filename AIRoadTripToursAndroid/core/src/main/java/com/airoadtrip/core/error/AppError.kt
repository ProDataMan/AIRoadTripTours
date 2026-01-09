package com.airoadtrip.core.error

/**
 * Comprehensive error handling for the application.
 *
 * Provides:
 * - Typed error hierarchy
 * - User-friendly error messages
 * - Error recovery suggestions
 * - Error logging integration
 */

/**
 * Base class for all application errors.
 */
sealed class AppError(
    open val message: String,
    open val cause: Throwable? = null,
    open val recoverable: Boolean = true
) {
    /**
     * Returns a user-friendly error message.
     */
    abstract fun userMessage(): String

    /**
     * Returns optional recovery suggestions.
     */
    open fun recoverySuggestion(): String? = null
}

/**
 * Network-related errors.
 */
sealed class NetworkError(
    message: String,
    cause: Throwable? = null
) : AppError(message, cause) {

    data class NoConnection(
        override val cause: Throwable? = null
    ) : NetworkError("No network connection", cause) {
        override fun userMessage() = "No internet connection available"
        override fun recoverySuggestion() = "Check your internet connection and try again"
    }

    data class Timeout(
        override val cause: Throwable? = null
    ) : NetworkError("Network request timed out", cause) {
        override fun userMessage() = "Request timed out"
        override fun recoverySuggestion() = "Try again or check your connection"
    }

    data class ServerError(
        val statusCode: Int,
        override val cause: Throwable? = null
    ) : NetworkError("Server error: $statusCode", cause) {
        override fun userMessage() = "Server is having issues (Error $statusCode)"
        override fun recoverySuggestion() = "Please try again later"
    }

    data class Unknown(
        override val message: String,
        override val cause: Throwable? = null
    ) : NetworkError(message, cause) {
        override fun userMessage() = "Network error occurred"
        override fun recoverySuggestion() = "Please try again"
    }
}

/**
 * Location-related errors.
 */
sealed class LocationError(
    message: String,
    cause: Throwable? = null
) : AppError(message, cause) {

    object PermissionDenied : LocationError("Location permission denied") {
        override fun userMessage() = "Location permission is required"
        override fun recoverySuggestion() = "Grant location permission in app settings"
    }

    object LocationDisabled : LocationError("Location services disabled") {
        override fun userMessage() = "Location services are turned off"
        override fun recoverySuggestion() = "Enable location services in device settings"
    }

    object LocationUnavailable : LocationError("Location unavailable") {
        override fun userMessage() = "Unable to determine your location"
        override fun recoverySuggestion() = "Make sure you're outdoors with clear sky view"
    }

    data class Unknown(
        override val message: String,
        override val cause: Throwable? = null
    ) : LocationError(message, cause) {
        override fun userMessage() = "Location error occurred"
        override fun recoverySuggestion() = "Try restarting the app"
    }
}

/**
 * Audio/TTS-related errors.
 */
sealed class AudioError(
    message: String,
    cause: Throwable? = null
) : AppError(message, cause) {

    object InitializationFailed : AudioError("TTS initialization failed") {
        override fun userMessage() = "Failed to initialize text-to-speech"
        override fun recoverySuggestion() = "Check that TTS is installed on your device"
    }

    object LanguageNotSupported : AudioError("TTS language not supported") {
        override fun userMessage() = "Text-to-speech language not available"
        override fun recoverySuggestion() = "Install English language pack for TTS"
    }

    data class PlaybackFailed(
        override val message: String,
        override val cause: Throwable? = null
    ) : AudioError(message, cause) {
        override fun userMessage() = "Audio playback failed"
        override fun recoverySuggestion() = "Try skipping to the next narration"
    }
}

/**
 * Data/Repository errors.
 */
sealed class DataError(
    message: String,
    cause: Throwable? = null
) : AppError(message, cause) {

    object NotFound : DataError("Resource not found") {
        override fun userMessage() = "Requested data not found"
        override fun recoverySuggestion() = null
    }

    object CacheError : DataError("Cache operation failed") {
        override fun userMessage() = "Failed to access cached data"
        override fun recoverySuggestion() = "Clear app cache and try again"
    }

    data class ParseError(
        override val message: String,
        override val cause: Throwable? = null
    ) : DataError(message, cause) {
        override fun userMessage() = "Failed to process data"
        override fun recoverySuggestion() = "Try again or update the app"
    }

    data class DatabaseError(
        override val message: String,
        override val cause: Throwable? = null
    ) : DataError(message, cause) {
        override fun userMessage() = "Database error occurred"
        override fun recoverySuggestion() = "Try restarting the app"
    }
}

/**
 * Tour/Business logic errors.
 */
sealed class TourError(
    message: String,
    cause: Throwable? = null
) : AppError(message, cause) {

    object NoPOIsFound : TourError("No POIs found") {
        override fun userMessage() = "No points of interest found nearby"
        override fun recoverySuggestion() = "Try a different location or increase search radius"
    }

    object TourNotPrepared : TourError("Tour not prepared") {
        override fun userMessage() = "Tour is not ready to start"
        override fun recoverySuggestion() = "Please create a tour first"
    }

    data class NarrationGenerationFailed(
        override val cause: Throwable? = null
    ) : TourError("Narration generation failed", cause) {
        override fun userMessage() = "Failed to generate tour narration"
        override fun recoverySuggestion() = "Try again or use a different POI"
    }

    data class InvalidTourConfiguration(
        override val message: String
    ) : TourError(message) {
        override fun userMessage() = "Invalid tour configuration"
        override fun recoverySuggestion() = "Select at least one point of interest"
    }
}

/**
 * Converts exceptions to typed AppError.
 */
fun Throwable.toAppError(): AppError {
    return when (this) {
        is java.net.UnknownHostException -> NetworkError.NoConnection(this)
        is java.net.SocketTimeoutException -> NetworkError.Timeout(this)
        is TTSException.InitializationFailed -> AudioError.InitializationFailed
        is TTSException.LanguageNotSupported -> AudioError.LanguageNotSupported
        else -> NetworkError.Unknown(
            message = this.message ?: "An unexpected error occurred",
            cause = this
        )
    }
}

/**
 * Error logger for tracking errors.
 */
object ErrorLogger {
    fun log(error: AppError) {
        // Log to analytics/crash reporting
        android.util.Log.e(
            "AppError",
            "[${error::class.simpleName}] ${error.message}",
            error.cause
        )

        // TODO: Send to Firebase Crashlytics or similar
    }

    fun logException(throwable: Throwable) {
        android.util.Log.e(
            "AppException",
            "Uncaught exception",
            throwable
        )

        // TODO: Send to crash reporting service
    }
}
