package com.airoadtrip.domain.model

/**
 * Represents an active narration session.
 */
data class NarrationSession(
    val poiId: String,
    val narrationText: String,
    val audioFilePath: String? = null,
    val isPlaying: Boolean = false,
    val currentPosition: Long = 0L,
    val duration: Long = 0L
)
