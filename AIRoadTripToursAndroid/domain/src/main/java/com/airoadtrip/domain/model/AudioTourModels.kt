package com.airoadtrip.domain.model

/**
 * Represents a narration session for a POI during an audio tour.
 *
 * @property poiId ID of the POI
 * @property poiName Name of the POI
 * @property title Title of the narration
 * @property introText Brief introduction text
 * @property detailText Detailed narration text
 * @property durationSeconds Estimated narration duration in seconds
 * @property hasBeenPlayed Whether this narration has been played
 * @property isNearby Whether the POI is nearby (for location-based triggers)
 * @property distanceMeters Distance to POI in meters (if tracking location)
 */
data class AudioNarrationSession(
    val poiId: String,
    val poiName: String,
    val title: String,
    val introText: String,
    val detailText: String,
    val durationSeconds: Int = 0,
    val hasBeenPlayed: Boolean = false,
    val isNearby: Boolean = false,
    val distanceMeters: Double? = null
) {
    /**
     * Returns the full narration text (intro + detail).
     */
    fun getFullNarrationText(): String {
        return "$introText\n\n$detailText"
    }

    /**
     * Returns a copy marked as played.
     */
    fun markAsPlayed(): AudioNarrationSession {
        return copy(hasBeenPlayed = true)
    }

    /**
     * Returns a copy with updated proximity information.
     */
    fun updateProximity(isNearby: Boolean, distanceMeters: Double?): AudioNarrationSession {
        return copy(isNearby = isNearby, distanceMeters = distanceMeters)
    }
}

/**
 * Represents the state of an active audio tour.
 *
 * @property sessions List of narration sessions for the tour
 * @property currentSessionIndex Index of the currently playing/active session
 * @property playbackState Current playback state
 * @property totalDurationSeconds Total estimated duration of the tour
 * @property elapsedSeconds Seconds elapsed in current session
 * @property isLocationBased Whether the tour uses location-based triggers
 */
data class AudioTourState(
    val sessions: List<AudioNarrationSession> = emptyList(),
    val currentSessionIndex: Int = 0,
    val playbackState: PlaybackState = PlaybackState.IDLE,
    val totalDurationSeconds: Int = 0,
    val elapsedSeconds: Int = 0,
    val isLocationBased: Boolean = false
) {
    /**
     * Returns the current session, or null if tour is not active.
     */
    fun getCurrentSession(): AudioNarrationSession? {
        return sessions.getOrNull(currentSessionIndex)
    }

    /**
     * Returns the next session, or null if at end.
     */
    fun getNextSession(): AudioNarrationSession? {
        return sessions.getOrNull(currentSessionIndex + 1)
    }

    /**
     * Returns the previous session, or null if at beginning.
     */
    fun getPreviousSession(): AudioNarrationSession? {
        return if (currentSessionIndex > 0) {
            sessions.getOrNull(currentSessionIndex - 1)
        } else {
            null
        }
    }

    /**
     * Returns true if tour has more sessions to play.
     */
    fun hasMoreSessions(): Boolean {
        return currentSessionIndex < sessions.size - 1
    }

    /**
     * Returns completion percentage (0-100).
     */
    fun getCompletionPercentage(): Int {
        if (sessions.isEmpty()) return 0
        return ((currentSessionIndex + 1) * 100) / sessions.size
    }

    /**
     * Returns a copy with the next session as current.
     */
    fun moveToNextSession(): AudioTourState {
        return if (hasMoreSessions()) {
            copy(currentSessionIndex = currentSessionIndex + 1, elapsedSeconds = 0)
        } else {
            this
        }
    }

    /**
     * Returns a copy with the previous session as current.
     */
    fun moveToPreviousSession(): AudioTourState {
        return if (currentSessionIndex > 0) {
            copy(currentSessionIndex = currentSessionIndex - 1, elapsedSeconds = 0)
        } else {
            this
        }
    }

    /**
     * Returns a copy with updated playback state.
     */
    fun updatePlaybackState(newState: PlaybackState): AudioTourState {
        return copy(playbackState = newState)
    }

    /**
     * Returns a copy with updated elapsed time.
     */
    fun updateElapsedTime(seconds: Int): AudioTourState {
        return copy(elapsedSeconds = seconds)
    }
}
