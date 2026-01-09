package com.airoadtrip.domain.model

/**
 * Audio playback state.
 */
enum class PlaybackState {
    IDLE,
    LOADING,
    WAITING, // Tour prepared, waiting for user to reach first POI
    PLAYING,
    PAUSED,
    COMPLETED,
    ERROR
}
