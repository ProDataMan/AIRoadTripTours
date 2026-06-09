package com.airoadtrip.domain.model

/**
 * Audio playback state for tour narration.
 */
enum class PlaybackState {
    IDLE,           // No tour active
    PREPARING,      // Loading and preparing tour
    READY,          // Ready to start
    PLAYING,        // Currently playing narration
    PAUSED,         // Playback paused
    BUFFERING,      // Loading audio
    COMPLETED,      // Tour completed
    ERROR           // Error occurred
}
