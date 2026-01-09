package com.airoadtrip.data.cache

/**
 * Cache strategy defining how data flows through cache layers.
 *
 * Flow: Memory → Disk → Network
 * - Memory: Fast, limited size, volatile
 * - Disk: Persistent, larger size, slower than memory
 * - Network: Always fresh, slowest, requires connectivity
 */
sealed class CacheStrategy {

    /**
     * Always fetch from network, update caches.
     */
    object NetworkOnly : CacheStrategy()

    /**
     * Try cache first, fallback to network if miss.
     * Default strategy for most operations.
     */
    object CacheFirst : CacheStrategy()

    /**
     * Use cache only, never fetch from network.
     * Useful for offline mode.
     */
    object CacheOnly : CacheStrategy()

    /**
     * Fetch from network, but show cached data while loading.
     * Best user experience for frequently changing data.
     */
    object CacheThenNetwork : CacheStrategy()
}

/**
 * Result of a cache lookup.
 */
sealed class CacheResult<out T> {
    /**
     * Cache hit with data.
     */
    data class Hit<T>(val data: T, val source: CacheSource) : CacheResult<T>()

    /**
     * Cache miss, need to fetch from network.
     */
    object Miss : CacheResult<Nothing>()

    /**
     * Cache error (e.g., disk I/O error).
     */
    data class Error(val exception: Exception) : CacheResult<Nothing>()
}

/**
 * Source of cached data.
 */
enum class CacheSource {
    MEMORY,
    DISK,
    NETWORK
}

/**
 * Cache key builder for consistent cache keys.
 */
object CacheKeyBuilder {

    /**
     * Build key for POI by ID.
     */
    fun poiById(id: String): String = "poi:$id"

    /**
     * Build key for POIs by location.
     */
    fun poisByLocation(lat: Double, lon: Double, radius: Int): String {
        return "pois:location:${lat.format()}:${lon.format()}:$radius"
    }

    /**
     * Build key for weather by location.
     */
    fun weatherByLocation(lat: Double, lon: Double): String {
        return "weather:${lat.format()}:${lon.format()}"
    }

    private fun Double.format(): String = "%.4f".format(this)
}
