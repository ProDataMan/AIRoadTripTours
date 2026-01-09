package com.airoadtrip.domain.model

import com.airoadtrip.core.models.POI

/**
 * Narration content for a POI.
 */
data class Narration(
    val poi: POI,
    val text: String,
    val audioFilePath: String? = null,
    val duration: Long = 0L,  // in milliseconds
    val teaserPlayed: Boolean = false,
    val userWantsMore: Boolean = false
)
