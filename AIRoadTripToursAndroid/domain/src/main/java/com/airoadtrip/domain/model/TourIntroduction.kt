package com.airoadtrip.domain.model

import com.airoadtrip.core.models.POI

/**
 * Introduction for a tour.
 */
data class TourIntroduction(
    val tourName: String,
    val introText: String,
    val audioFilePath: String? = null,
    val welcomeNarration: String,
    val poiNarrations: List<POIIntroNarration> = emptyList(),
    val closingNarration: String? = null,
    val aiFailureCount: Int = 0 // Track how many AI calls failed
)
