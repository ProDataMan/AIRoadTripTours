package com.airoadtrip.domain.service

import com.airoadtrip.core.models.APIService
import com.airoadtrip.core.models.ApiUsageEvent

/**
 * Records every external API call (and every cache hit that avoided one) into the
 * usage ledger used for cost reporting.
 *
 * Implemented in the data layer; recording is fire-and-forget and never throws.
 */
interface UsageTracker {

    /**
     * Records a usage event. Events without a tour attribution are tagged with the
     * active tour (see [setActiveTour]).
     */
    fun record(event: ApiUsageEvent)

    /**
     * Attributes subsequent events to a tour run, or clears the attribution with nulls.
     */
    fun setActiveTour(tourId: String?, tourRunId: String?)

    /**
     * Total spend since [sinceMillis], optionally limited to one service.
     */
    suspend fun costSince(sinceMillis: Long, service: APIService? = null): Double
}

/**
 * Spend limits for optional, non-user-facing paid calls (prefetching, enrichment).
 * Required calls (narration the user is waiting to hear) are never blocked.
 */
object CostLimits {
    /** Daily AI spend above which optional AI work (POI description enrichment) is skipped. */
    const val DAILY_OPTIONAL_AI_BUDGET_USD = 1.00

    fun startOfToday(): Long {
        val calendar = java.util.Calendar.getInstance()
        calendar.set(java.util.Calendar.HOUR_OF_DAY, 0)
        calendar.set(java.util.Calendar.MINUTE, 0)
        calendar.set(java.util.Calendar.SECOND, 0)
        calendar.set(java.util.Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }
}
