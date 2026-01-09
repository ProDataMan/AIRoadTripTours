package com.airoadtrip.domain.model

import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI

/**
 * Result of creating a tour.
 */
data class TourResult(
    val tourName: String,
    val pois: List<POI>,
    val startLocation: Location?,
    val radiusMiles: Double,
    val interests: List<String>,
    val sessions: List<NarrationSession> = emptyList(),
    val totalDistanceMiles: Double = 0.0,
    val estimatedDurationMinutes: Int = 0
)
