package com.airoadtrip.domain.service

import com.airoadtrip.core.models.CostAlert
import com.airoadtrip.core.models.CostThreshold
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Service for monitoring API costs and triggering alerts when thresholds are exceeded.
 */
@Singleton
class CostMonitoringService @Inject constructor() {

    private val _costAlerts = MutableStateFlow<List<CostAlert>>(emptyList())
    val costAlerts: StateFlow<List<CostAlert>> = _costAlerts.asStateFlow()

    private val _costThresholds = MutableStateFlow<List<CostThreshold>>(
        listOf(
            CostThreshold(
                id = "ai_daily",
                name = "Daily AI Cost",
                category = "AI",
                threshold = 10.0,
                period = CostThreshold.Period.DAILY,
                enabled = true
            ),
            CostThreshold(
                id = "places_daily",
                name = "Daily Places API Cost",
                category = "Places",
                threshold = 5.0,
                period = CostThreshold.Period.DAILY,
                enabled = true
            ),
            CostThreshold(
                id = "navigation_daily",
                name = "Daily Navigation Cost",
                category = "Navigation",
                threshold = 5.0,
                period = CostThreshold.Period.DAILY,
                enabled = true
            ),
            CostThreshold(
                id = "total_daily",
                name = "Daily Total Cost",
                category = "Total",
                threshold = 20.0,
                period = CostThreshold.Period.DAILY,
                enabled = true
            ),
            CostThreshold(
                id = "total_weekly",
                name = "Weekly Total Cost",
                category = "Total",
                threshold = 100.0,
                period = CostThreshold.Period.WEEKLY,
                enabled = true
            ),
            CostThreshold(
                id = "total_monthly",
                name = "Monthly Total Cost",
                category = "Total",
                threshold = 400.0,
                period = CostThreshold.Period.MONTHLY,
                enabled = true
            )
        )
    )
    val costThresholds: StateFlow<List<CostThreshold>> = _costThresholds.asStateFlow()

    /**
     * Checks if costs exceed thresholds and generates alerts.
     */
    fun checkCosts(
        aiCost: Double,
        placesCost: Double,
        navigationCost: Double,
        totalCost: Double
    ) {
        val newAlerts = mutableListOf<CostAlert>()
        val now = System.currentTimeMillis()

        _costThresholds.value.filter { it.enabled }.forEach { threshold ->
            val currentCost = when (threshold.category) {
                "AI" -> aiCost
                "Places" -> placesCost
                "Navigation" -> navigationCost
                "Total" -> totalCost
                else -> 0.0
            }

            if (currentCost > threshold.threshold) {
                val percentOver = ((currentCost - threshold.threshold) / threshold.threshold) * 100
                newAlerts.add(
                    CostAlert(
                        id = "${threshold.id}_${now}",
                        thresholdId = threshold.id,
                        thresholdName = threshold.name,
                        category = threshold.category,
                        threshold = threshold.threshold,
                        actualCost = currentCost,
                        percentOver = percentOver,
                        triggeredAt = now,
                        severity = when {
                            percentOver >= 50 -> CostAlert.Severity.CRITICAL
                            percentOver >= 20 -> CostAlert.Severity.HIGH
                            else -> CostAlert.Severity.MEDIUM
                        }
                    )
                )
            }
        }

        _costAlerts.value = newAlerts
    }

    /**
     * Updates a cost threshold.
     */
    fun updateThreshold(thresholdId: String, newThreshold: Double? = null, enabled: Boolean? = null) {
        _costThresholds.value = _costThresholds.value.map { threshold ->
            if (threshold.id == thresholdId) {
                threshold.copy(
                    threshold = newThreshold ?: threshold.threshold,
                    enabled = enabled ?: threshold.enabled
                )
            } else {
                threshold
            }
        }
    }

    /**
     * Adds a custom threshold.
     */
    fun addThreshold(threshold: CostThreshold) {
        _costThresholds.value = _costThresholds.value + threshold
    }

    /**
     * Removes a threshold.
     */
    fun removeThreshold(thresholdId: String) {
        _costThresholds.value = _costThresholds.value.filter { it.id != thresholdId }
    }

    /**
     * Clears all alerts.
     */
    fun clearAlerts() {
        _costAlerts.value = emptyList()
    }

    /**
     * Dismisses a specific alert.
     */
    fun dismissAlert(alertId: String) {
        _costAlerts.value = _costAlerts.value.filter { it.id != alertId }
    }
}
