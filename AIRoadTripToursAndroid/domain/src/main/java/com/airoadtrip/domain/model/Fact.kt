package com.airoadtrip.domain.model

/**
 * An interesting fact about a POI.
 */
data class Fact(
    val text: String,
    val category: String? = null,
    val label: String,
    val value: String
)
