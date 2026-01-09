package com.airoadtrip.data.manager

import android.content.Context
import android.util.Log
import com.airoadtrip.core.models.POI
import com.airoadtrip.core.utils.Result
import com.airoadtrip.data.usecase.FetchWikipediaCommonsImagesUseCase
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Automatically caches tour content as it's played during online tours.
 *
 * This manager intercepts tour playback and automatically caches:
 * - Audio narrations as they're generated/played
 * - POI images as they're viewed
 * - POI data and descriptions
 *
 * This reduces future costs and network requirements by building an offline
 * cache during online playback, making tours available offline without
 * explicit download requests.
 */
@Singleton
class AutoCachingTourPlaybackManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val fetchWikipediaCommonsImagesUseCase: FetchWikipediaCommonsImagesUseCase,
    private val ttsService: com.airoadtrip.domain.repository.TTSService,
    private val okHttpClient: OkHttpClient
) {
    private val _cachedTours = MutableStateFlow<Set<String>>(emptySet())
    val cachedTours: StateFlow<Set<String>> = _cachedTours.asStateFlow()

    private val _statistics = MutableStateFlow(CacheStatistics())
    val statistics: StateFlow<CacheStatistics> = _statistics.asStateFlow()

    private val audioCacheDir: File by lazy {
        File(context.cacheDir, "auto_cached_audio").apply { mkdirs() }
    }

    private val imageCacheDir: File by lazy {
        File(context.cacheDir, "auto_cached_images").apply { mkdirs() }
    }

    /**
     * Statistics about automatic caching.
     */
    data class CacheStatistics(
        val audioFilesCached: Int = 0,
        val imagesCached: Int = 0,
        val totalBytesCached: Long = 0
    )

    // MARK: - Auto-Caching Methods

    /**
     * Caches narration audio for a POI during online playback.
     *
     * Called automatically when narration is played. Generates audio via TTS
     * and caches it for offline use.
     *
     * @param narrationText Narration text to synthesize
     * @param tourId ID of the tour being played
     * @param poiId ID of the POI
     * @param phase Narration phase ("approaching", "detailed", "guidedTour")
     */
    suspend fun cacheNarration(
        narrationText: String,
        tourId: String,
        poiId: String,
        phase: String
    ): Unit = withContext(Dispatchers.IO) {
        try {
            // Generate audio via TTS
            val ttsOptions = com.airoadtrip.domain.repository.TTSOptions(
                format = "mp3",
                speed = 1.0,
                pitch = 0.0
            )

            val ttsResult = ttsService.textToSpeech(narrationText, null, ttsOptions)

            when (ttsResult) {
                is Result.Success -> {
                    // Cache the audio
                    val tourAudioDir = File(audioCacheDir, tourId).apply { mkdirs() }
                    val poiAudioDir = File(tourAudioDir, poiId).apply { mkdirs() }
                    val audioFile = File(poiAudioDir, "$phase.mp3")

                    audioFile.writeBytes(ttsResult.data.audioData)

                    // Update statistics
                    _statistics.value = _statistics.value.copy(
                        audioFilesCached = _statistics.value.audioFilesCached + 1,
                        totalBytesCached = _statistics.value.totalBytesCached + ttsResult.data.audioData.size
                    )

                    Log.d(TAG, "✅ Auto-cached $phase narration for POI $poiId (${ttsResult.data.audioData.size} bytes)")
                }
                is Result.Error -> {
                    Log.w(TAG, "⚠️ Failed to auto-cache narration: ${ttsResult.exception.message}")
                }
                is Result.Loading -> {
                    // Loading state - skip caching
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "⚠️ Failed to auto-cache narration", e)
        }
    }

    /**
     * Caches images for a POI during online viewing.
     *
     * Called automatically when POI details are viewed. Fetches and caches
     * images for offline use.
     *
     * @param poi POI whose images should be cached
     * @param tourId ID of the tour being played
     */
    suspend fun cachePOIImages(
        poi: POI,
        tourId: String
    ): Unit = withContext(Dispatchers.IO) {
        try {
            // Fetch images using prioritized sources (Wikipedia Commons first)
            val imageUrls = fetchWikipediaCommonsImagesUseCase(poi, limit = 5)

            for ((index, imageUrl) in imageUrls.withIndex()) {
                try {
                    // Download image data
                    val imageData = downloadImageData(imageUrl)

                    // Cache to disk
                    val tourImagesDir = File(imageCacheDir, tourId).apply { mkdirs() }
                    val poiDir = File(tourImagesDir, poi.id).apply { mkdirs() }
                    val imageFile = File(poiDir, "image_$index.jpg")

                    FileOutputStream(imageFile).use { output ->
                        output.write(imageData)
                    }

                    // Update statistics
                    _statistics.value = _statistics.value.copy(
                        imagesCached = _statistics.value.imagesCached + 1,
                        totalBytesCached = _statistics.value.totalBytesCached + imageData.size
                    )

                    Log.d(TAG, "✅ Auto-cached image ${index + 1} for ${poi.name} (${imageData.size} bytes)")

                } catch (e: Exception) {
                    Log.w(TAG, "⚠️ Failed to auto-cache image ${index + 1}", e)
                }
            }

            // If no Wikipedia Commons images, try Google Places fallback
            if (imageUrls.isEmpty() && poi.images.isNotEmpty()) {
                Log.d(TAG, "💰 Auto-caching Google Places images for ${poi.name} (Wikipedia unavailable)")
                for ((index, imageUrl) in poi.images.take(5).withIndex()) {
                    try {
                        val imageData = downloadImageData(imageUrl)

                        val tourImagesDir = File(imageCacheDir, tourId).apply { mkdirs() }
                        val poiDir = File(tourImagesDir, poi.id).apply { mkdirs() }
                        val imageFile = File(poiDir, "image_$index.jpg")

                        FileOutputStream(imageFile).use { output ->
                            output.write(imageData)
                        }

                        _statistics.value = _statistics.value.copy(
                            imagesCached = _statistics.value.imagesCached + 1,
                            totalBytesCached = _statistics.value.totalBytesCached + imageData.size
                        )

                        Log.d(TAG, "✅ Auto-cached Google Places image ${index + 1} for ${poi.name}")

                    } catch (e: Exception) {
                        Log.w(TAG, "⚠️ Failed to auto-cache Google Places image", e)
                    }
                }
            }

        } catch (e: Exception) {
            Log.w(TAG, "⚠️ Failed to fetch images for auto-caching", e)
        }
    }

    /**
     * Marks a tour as having cached content available.
     *
     * Called after sufficient content has been cached during playback
     * to make the tour usable offline.
     *
     * @param tourId ID of the tour to mark as cached
     */
    fun markTourAsCached(tourId: String) {
        _cachedTours.value = _cachedTours.value + tourId
        Log.d(TAG, "📦 Marked tour $tourId as auto-cached")
    }

    /**
     * Checks if a tour has been auto-cached during playback.
     *
     * @param tourId Tour ID to check
     * @return True if the tour has cached content
     */
    fun isTourCached(tourId: String): Boolean {
        return _cachedTours.value.contains(tourId)
    }

    /**
     * Resets caching statistics.
     */
    fun resetStatistics() {
        _statistics.value = CacheStatistics()
    }

    /**
     * Auto-caches all three narration phases for a POI.
     *
     * @param poi POI to cache narrations for
     * @param tourId ID of the tour being played
     * @param narrations Map of phases to narration text
     */
    suspend fun cacheAllNarrationsForPOI(
        poi: POI,
        tourId: String,
        narrations: Map<String, String>
    ): Unit = withContext(Dispatchers.IO) {
        for ((phase, narrationText) in narrations) {
            cacheNarration(
                narrationText = narrationText,
                tourId = tourId,
                poiId = poi.id,
                phase = phase
            )
        }
    }

    /**
     * Auto-caches complete POI content (images + narrations).
     *
     * @param poi POI to cache
     * @param tourId ID of the tour being played
     * @param narrations Map of phases to narration text
     */
    suspend fun cachePOIContent(
        poi: POI,
        tourId: String,
        narrations: Map<String, String>
    ): Unit = withContext(Dispatchers.IO) {
        // Cache images and narrations sequentially
        cachePOIImages(poi, tourId)
        cacheAllNarrationsForPOI(poi, tourId, narrations)
    }

    // MARK: - Private Methods

    /**
     * Downloads image data from URL.
     */
    private suspend fun downloadImageData(url: String): ByteArray = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw Exception("HTTP ${response.code}")
            }
            response.body?.bytes() ?: throw Exception("Empty response body")
        }
    }

    companion object {
        private const val TAG = "AutoCachingTourPlayback"
    }
}
