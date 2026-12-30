package com.airoadtrip.domain.model

/**
 * Progress through the POIs of an active tour.
 */
data class TourProgress(
    val totalPois: Int = 0,
    val narratedPois: Int = 0,
    val finishedPois: Int = 0, // arrived at or driven past
    val isComplete: Boolean = false
)
