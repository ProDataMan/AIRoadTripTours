package com.airoadtrip.domain.model

import com.airoadtrip.core.models.POI

/**
 * Detailed information about a POI.
 */
data class POIDetail(
    val poi: POI,
    val facts: List<Fact> = emptyList(),
    val narration: String? = null,
    val teaser: String? = null
)
