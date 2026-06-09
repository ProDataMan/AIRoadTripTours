package com.airoadtrip.domain.model

import com.airoadtrip.core.models.POI

/**
 * Represents an active narration session.
 */
data class NarrationSession(
    val poi: POI,
    val poiId: String,
    val narrationText: String,
    val audioFilePath: String? = null,
    val isPlaying: Boolean = false,
    val currentPosition: Long = 0L,
    val duration: Long = 0L,
    val distanceToPOI: Double = 0.0
)
