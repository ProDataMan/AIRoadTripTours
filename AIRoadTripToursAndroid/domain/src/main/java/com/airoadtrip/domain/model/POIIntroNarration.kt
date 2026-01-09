package com.airoadtrip.domain.model

import com.airoadtrip.core.models.POI

/**
 * Introduction narration for a POI in a tour.
 */
data class POIIntroNarration(
    val poi: POI,
    val introText: String,
    val audioFilePath: String? = null
) {
    /**
     * Alias for introText for backward compatibility.
     */
    val narration: String get() = introText
}
