package com.airoadtrip.data.cache

import android.util.LruCache
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Memory cache using LRU eviction strategy.
 * Provides fast in-memory caching for frequently accessed data.
 */
@Singleton
class MemoryCache @Inject constructor() {

    // Public visibility required for public inline reified functions
    val cache = LruCache<String, Any>(MAX_CACHE_SIZE)

    /**
     * Get value from cache.
     */
    inline fun <reified T> get(key: String): T? {
        return cache.get(key) as? T
    }

    /**
     * Put value into cache.
     */
    fun <T : Any> put(key: String, value: T) {
        cache.put(key, value)
    }

    /**
     * Remove value from cache.
     */
    fun remove(key: String) {
        cache.remove(key)
    }

    /**
     * Clear all cached values.
     */
    fun clear() {
        cache.evictAll()
    }

    /**
     * Get current cache size.
     */
    fun size(): Int {
        return cache.size()
    }

    /**
     * Check if key exists in cache.
     */
    fun contains(key: String): Boolean {
        return cache.get(key) != null
    }

    companion object {
        /**
         * Maximum number of items in cache.
         * Adjust based on memory constraints.
         */
        private const val MAX_CACHE_SIZE = 100
    }
}
