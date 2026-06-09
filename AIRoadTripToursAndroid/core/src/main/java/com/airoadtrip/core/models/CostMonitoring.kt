package com.airoadtrip.core.models

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * Represents a cost threshold for monitoring.
 */
@JsonClass(generateAdapter = true)
data class CostThreshold(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String,
    @Json(name = "category") val category: String, // AI, Places, Navigation, Total
    @Json(name = "threshold") val threshold: Double,
    @Json(name = "period") val period: Period,
    @Json(name = "enabled") val enabled: Boolean = true
) {
    enum class Period {
        DAILY,
        WEEKLY,
        MONTHLY
    }
}

/**
 * Represents a cost alert triggered when a threshold is exceeded.
 */
@JsonClass(generateAdapter = true)
data class CostAlert(
    @Json(name = "id") val id: String,
    @Json(name = "thresholdId") val thresholdId: String,
    @Json(name = "thresholdName") val thresholdName: String,
    @Json(name = "category") val category: String,
    @Json(name = "threshold") val threshold: Double,
    @Json(name = "actualCost") val actualCost: Double,
    @Json(name = "percentOver") val percentOver: Double,
    @Json(name = "triggeredAt") val triggeredAt: Long,
    @Json(name = "severity") val severity: Severity = Severity.MEDIUM
) {
    enum class Severity {
        LOW,
        MEDIUM,
        HIGH,
        CRITICAL
    }

    /**
     * Returns a formatted message for the alert.
     */
    fun message(): String {
        val currencyFormat = java.text.NumberFormat.getCurrencyInstance(java.util.Locale.US)
        return "$thresholdName exceeded: ${currencyFormat.format(actualCost)} (${String.format("%.1f", percentOver)}% over ${currencyFormat.format(threshold)} limit)"
    }

    /**
     * Returns a color for the severity level.
     */
    fun severityColor(): String {
        return when (severity) {
            Severity.LOW -> "#FFC107" // Amber
            Severity.MEDIUM -> "#FF9800" // Orange
            Severity.HIGH -> "#FF5722" // Deep Orange
            Severity.CRITICAL -> "#F44336" // Red
        }
    }
}
