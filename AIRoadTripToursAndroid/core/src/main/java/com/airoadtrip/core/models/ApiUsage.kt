package com.airoadtrip.core.models

/**
 * One external API call, or one cache hit that avoided a call.
 *
 * Every cost report is built from these rows, so each paid call site records exactly
 * one event: the HTTP interceptor for Google/free REST APIs, the AI services for
 * token-priced calls, and the caches for hits (with [savedUsd] = what the call would
 * have cost).
 */
data class ApiUsageEvent(
    val timestamp: Long = System.currentTimeMillis(),
    val service: APIService,
    val operation: String,
    val costUsd: Double = 0.0,
    val cacheHit: Boolean = false,
    val savedUsd: Double = 0.0,
    val requestCount: Int = 1,
    val inputTokens: Int = 0,
    val outputTokens: Int = 0,
    val characters: Int = 0,
    val model: String? = null,
    val poiId: String? = null,
    val tourId: String? = null,
    val tourRunId: String? = null,
    val success: Boolean = true,
    val durationMs: Long = 0,
    val detail: String? = null
)

/**
 * Operation names used in the usage ledger. Reports group by these, so keep them stable.
 */
object UsageOperation {
    // AI
    const val AI_POI_DESCRIPTION = "ai.poi_description"
    const val AI_POI_NARRATION = "ai.poi_narration"
    const val AI_POI_NARRATION_FULL = "ai.poi_narration_full"
    const val AI_POI_SUMMARY = "ai.poi_summary"
    const val AI_POI_TEASER = "ai.poi_teaser"
    const val AI_POI_FACTS = "ai.poi_facts"
    const val AI_TOUR_INTRO = "ai.tour_intro"
    const val AI_COMPLETION = "ai.completion"

    // Cache layers (cache hits are recorded with these operations)
    const val CACHE_NARRATION = "cache.narration"
    const val CACHE_AI_PROMPT = "cache.ai_prompt"
    const val CACHE_POI_SEARCH = "cache.poi_search"
    const val CACHE_DIRECTIONS = "cache.directions"

    // Google
    const val PLACES_NEARBY = "places.nearby_search"
    const val PLACES_TEXT = "places.text_search"
    const val PLACES_DETAILS = "places.details"
    const val PLACES_PHOTO = "places.photo"
    const val PLACES_AUTOCOMPLETE = "places.autocomplete"
    const val GEOCODING = "maps.geocoding"
    const val DIRECTIONS = "maps.directions"
    const val DISTANCE_MATRIX = "maps.distance_matrix"
    const val TTS_GOOGLE = "tts.google_cloud"
}

/**
 * One row of an aggregated usage breakdown (by service, operation, POI or tour run).
 */
data class UsageBreakdownRow(
    val key: String,
    val label: String,
    val calls: Int,
    val costUsd: Double,
    val cacheHits: Int,
    val savedUsd: Double
) {
    /** Share of lookups served from cache (0.0 - 1.0). */
    val cacheHitRate: Double
        get() = if (calls + cacheHits > 0) cacheHits.toDouble() / (calls + cacheHits) else 0.0
}

/**
 * Spend for one calendar day.
 */
data class DailyUsageRow(
    val day: String, // yyyy-MM-dd
    val costUsd: Double,
    val savedUsd: Double,
    val calls: Int
)

/**
 * Complete usage report for a period, built from the usage ledger.
 */
data class UsageReport(
    val periodStart: Long?,
    val periodEnd: Long?,
    val totalCostUsd: Double,
    val totalSavedUsd: Double,
    val totalCalls: Int,
    val totalCacheHits: Int,
    val byGroup: List<UsageBreakdownRow>,
    val byService: List<UsageBreakdownRow>,
    val byOperation: List<UsageBreakdownRow>,
    val byDay: List<DailyUsageRow>,
    val topPois: List<UsageBreakdownRow>,
    val byTourRun: List<UsageBreakdownRow>
) {
    val cacheHitRate: Double
        get() = if (totalCalls + totalCacheHits > 0) {
            totalCacheHits.toDouble() / (totalCalls + totalCacheHits)
        } else 0.0

    /** Cost per group (AI, Places, Navigation, TTS, Storage, Free). */
    fun costForGroup(group: String): Double = byGroup.firstOrNull { it.key == group }?.costUsd ?: 0.0

    /** Cost per individual operation key. */
    fun costForOperation(operation: String): Double =
        byOperation.firstOrNull { it.key == operation }?.costUsd ?: 0.0

    companion object {
        val EMPTY = UsageReport(
            periodStart = null,
            periodEnd = null,
            totalCostUsd = 0.0,
            totalSavedUsd = 0.0,
            totalCalls = 0,
            totalCacheHits = 0,
            byGroup = emptyList(),
            byService = emptyList(),
            byOperation = emptyList(),
            byDay = emptyList(),
            topPois = emptyList(),
            byTourRun = emptyList()
        )
    }
}
