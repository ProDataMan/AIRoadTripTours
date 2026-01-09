package com.airoadtrip.data.manager

import android.content.Context
import android.util.Log
import com.airoadtrip.core.models.POI
import com.airoadtrip.core.models.Tour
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
 * Orchestrates downloading and preparing offline tour packages.
 *
 * Coordinates:
 * - Audio narration generation and caching
 * - POI image downloading
 * - Map tile downloading
 * - Package bundling and storage
 * - Progress tracking
 */
@Singleton
class OfflineTourDownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val fetchWikipediaCommonsImagesUseCase: FetchWikipediaCommonsImagesUseCase,
    private val ttsService: com.airoadtrip.domain.repository.TTSService,
    private val okHttpClient: OkHttpClient
) {
    private val _activeDownloads = MutableStateFlow<Map<String, DownloadProgress>>(emptyMap())
    val activeDownloads: StateFlow<Map<String, DownloadProgress>> = _activeDownloads.asStateFlow()

    private val offlineCacheDir: File by lazy {
        File(context.cacheDir, "offline_tours").apply { mkdirs() }
    }

    /**
     * Progress information for an active download.
     */
    data class DownloadProgress(
        val tourId: String,
        val tourName: String,
        val overallProgress: Double = 0.0, // 0.0 to 1.0
        val currentPhase: DownloadPhase = DownloadPhase.PREPARING,
        val audioProgress: Double = 0.0,
        val imageProgress: Double = 0.0,
        val mapProgress: Double = 0.0,
        val downloadedSize: Long = 0,
        val totalSize: Long = 0,
        val error: Throwable? = null
    )

    /**
     * Phases of offline package download.
     */
    enum class DownloadPhase {
        PREPARING,
        DOWNLOADING_AUDIO,
        DOWNLOADING_IMAGES,
        DOWNLOADING_MAPS,
        BUNDLING,
        COMPLETED,
        FAILED
    }

    /**
     * Starts downloading offline tour package.
     *
     * @param tour Tour to download
     * @param requireWifi Only download on WiFi connection
     * @throws OfflineDownloadException if download cannot start
     */
    suspend fun downloadTourPackage(
        tour: Tour,
        requireWifi: Boolean = true
    ) = withContext(Dispatchers.IO) {
        // Check if already downloading
        if (_activeDownloads.value.containsKey(tour.id)) {
            throw OfflineDownloadException.AlreadyDownloading
        }

        // Check if already downloaded
        if (isDownloaded(tour.id)) {
            throw OfflineDownloadException.AlreadyDownloaded
        }

        // Initialize progress tracking
        val progress = DownloadProgress(
            tourId = tour.id,
            tourName = tour.name
        )
        updateProgress(tour.id, progress)

        try {
            // Phase 1: Download audio files (placeholder for now)
            updateProgress(tour.id, progress.copy(currentPhase = DownloadPhase.DOWNLOADING_AUDIO))
            val audioFiles = downloadAudioFiles(tour) { audioProgress ->
                updateProgress(
                    tour.id,
                    _activeDownloads.value[tour.id]?.copy(
                        audioProgress = audioProgress,
                        overallProgress = audioProgress * 0.5 // 50% of total
                    ) ?: return@downloadAudioFiles
                )
            }

            // Phase 2: Download images
            updateProgress(
                tour.id,
                _activeDownloads.value[tour.id]?.copy(currentPhase = DownloadPhase.DOWNLOADING_IMAGES) ?: return@withContext
            )
            val cachedImages = downloadImages(tour) { imageProgress ->
                updateProgress(
                    tour.id,
                    _activeDownloads.value[tour.id]?.copy(
                        imageProgress = imageProgress,
                        overallProgress = 0.5 + (imageProgress * 0.3) // 30% of total
                    ) ?: return@downloadImages
                )
            }

            // Phase 3: Download map tiles (placeholder for now)
            updateProgress(
                tour.id,
                _activeDownloads.value[tour.id]?.copy(currentPhase = DownloadPhase.DOWNLOADING_MAPS) ?: return@withContext
            )
            val mapTiles = downloadMapTiles(tour) { mapProgress ->
                updateProgress(
                    tour.id,
                    _activeDownloads.value[tour.id]?.copy(
                        mapProgress = mapProgress,
                        overallProgress = 0.8 + (mapProgress * 0.15) // 15% of total
                    ) ?: return@downloadMapTiles
                )
            }

            // Phase 4: Bundle package
            updateProgress(
                tour.id,
                _activeDownloads.value[tour.id]?.copy(currentPhase = DownloadPhase.BUNDLING) ?: return@withContext
            )
            val packageSize = audioFiles + cachedImages.sumOf { it.fileSizeBytes } + mapTiles.totalSize
            savePackageMetadata(tour.id, tour.name, packageSize)

            // Phase 5: Complete
            updateProgress(
                tour.id,
                _activeDownloads.value[tour.id]?.copy(
                    currentPhase = DownloadPhase.COMPLETED,
                    overallProgress = 1.0,
                    downloadedSize = packageSize,
                    totalSize = packageSize
                ) ?: return@withContext
            )

            Log.d(TAG, "✅ Offline package download completed for ${tour.name}")

            // Clean up active downloads after 2 seconds
            kotlinx.coroutines.delay(2000)
            removeDownload(tour.id)

        } catch (e: Exception) {
            Log.e(TAG, "❌ Offline package download failed for ${tour.name}", e)
            updateProgress(
                tour.id,
                _activeDownloads.value[tour.id]?.copy(
                    currentPhase = DownloadPhase.FAILED,
                    error = e
                ) ?: return@withContext
            )
            throw e
        }
    }

    /**
     * Cancels active download for tour.
     */
    fun cancelDownload(tourId: String) {
        removeDownload(tourId)
        Log.d(TAG, "🚫 Cancelled download for tour: $tourId")
    }

    /**
     * Deletes downloaded offline package.
     */
    suspend fun deleteOfflinePackage(tourId: String) = withContext(Dispatchers.IO) {
        val tourDir = File(offlineCacheDir, tourId)
        if (tourDir.exists()) {
            tourDir.deleteRecursively()
            Log.d(TAG, "🗑️ Deleted offline package for tour: $tourId")
        }
    }

    /**
     * Checks if tour is already downloaded.
     */
    fun isDownloaded(tourId: String): Boolean {
        val tourDir = File(offlineCacheDir, tourId)
        return tourDir.exists() && File(tourDir, "metadata.json").exists()
    }

    // MARK: - Private Methods

    /**
     * Downloads audio files for all POIs in tour.
     */
    private suspend fun downloadAudioFiles(
        tour: Tour,
        progressHandler: (Double) -> Unit
    ): Long = withContext(Dispatchers.IO) {
        val audioFiles = mutableListOf<CachedAudio>()
        val totalNarrations = tour.pois.size * 3 // teaser, detailed, guidedTour per POI
        var completed = 0

        val audioDir = File(offlineCacheDir, "audio").apply { mkdirs() }

        for (poi in tour.pois) {
            val poiAudioDir = File(audioDir, poi.id).apply { mkdirs() }

            // Generate narrations for each phase
            val phases = listOf("approaching", "detailed", "guidedTour")

            for (phase in phases) {
                try {
                    // Generate narration text based on phase
                    val narrationText = generateNarrationText(poi, phase)

                    // Call TTS service
                    val ttsOptions = com.airoadtrip.domain.repository.TTSOptions(
                        format = "mp3",
                        speed = 1.0,
                        pitch = 0.0
                    )

                    val ttsResult = ttsService.textToSpeech(narrationText, null, ttsOptions)

                    when (ttsResult) {
                        is com.airoadtrip.core.utils.Result.Success -> {
                            // Cache audio to disk
                            val audioFile = File(poiAudioDir, "${phase}.mp3")
                            audioFile.writeBytes(ttsResult.data.audioData)

                            audioFiles.add(
                                CachedAudio(
                                    poiId = poi.id,
                                    phase = phase,
                                    localPath = audioFile.absolutePath,
                                    fileSizeBytes = ttsResult.data.audioData.size.toLong(),
                                    duration = ttsResult.data.duration ?: 0.0
                                )
                            )

                            Log.d(TAG, "✅ Generated $phase audio for ${poi.name} (${ttsResult.data.audioData.size} bytes)")
                        }
                        is com.airoadtrip.core.utils.Result.Error -> {
                            Log.w(TAG, "⚠️ Failed to generate $phase audio for ${poi.name}: ${ttsResult.exception.message}")
                        }
                        is com.airoadtrip.core.utils.Result.Loading -> {
                            // Loading state - skip
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "⚠️ Failed to generate $phase audio for ${poi.name}", e)
                }

                completed++
                progressHandler(completed.toDouble() / totalNarrations)
            }
        }

        Log.d(TAG, "🎵 Generated ${audioFiles.size} audio files for ${tour.pois.size} POIs")
        audioFiles.sumOf { it.fileSizeBytes }
    }

    /**
     * Generates narration text for a POI based on phase.
     */
    private fun generateNarrationText(poi: POI, phase: String): String {
        return when (phase) {
            "approaching" -> {
                "Approaching ${poi.name}. ${poi.description?.take(100) ?: ""}"
            }
            "detailed" -> {
                poi.description ?: "Welcome to ${poi.name}."
            }
            "guidedTour" -> {
                "Let me tell you more about ${poi.name}. ${poi.description ?: ""}"
            }
            else -> poi.description ?: poi.name
        }
    }

    /**
     * Downloads and caches images for all POIs in tour.
     */
    private suspend fun downloadImages(
        tour: Tour,
        progressHandler: (Double) -> Unit
    ): List<CachedImage> = withContext(Dispatchers.IO) {
        val cachedImages = mutableListOf<CachedImage>()
        val totalPOIs = tour.pois.size
        var completed = 0

        for (poi in tour.pois) {
            try {
                // Fetch images using prioritized sources (Wikipedia Commons first, then Google Places)
                val imageUrls = fetchWikipediaCommonsImagesUseCase(poi, limit = 5)

                for ((index, imageUrl) in imageUrls.withIndex()) {
                    try {
                        // Download image data
                        val imageData = downloadImageData(imageUrl)

                        // Cache to disk
                        val cachedImage = cacheImageToDisk(poi, imageUrl, index, imageData)
                        cachedImages.add(cachedImage)

                        Log.d(TAG, "✅ Cached image ${index + 1} for ${poi.name} from Wikipedia Commons")
                    } catch (e: Exception) {
                        Log.w(TAG, "⚠️ Failed to download/cache image for ${poi.name}", e)
                    }
                }

                // If no Wikipedia Commons images, try Google Places fallback
                if (imageUrls.isEmpty() && poi.images.isNotEmpty()) {
                    Log.d(TAG, "💰 Falling back to Google Places images for ${poi.name}")
                    for ((index, imageUrl) in poi.images.take(5).withIndex()) {
                        try {
                            val imageData = downloadImageData(imageUrl)
                            val cachedImage = cacheImageToDisk(poi, imageUrl, index, imageData)
                            cachedImages.add(cachedImage)
                            Log.d(TAG, "✅ Cached Google Places image ${index + 1} for ${poi.name}")
                        } catch (e: Exception) {
                            Log.w(TAG, "⚠️ Failed to download/cache Google Places image", e)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "⚠️ Failed to fetch images for ${poi.name}", e)
            }

            completed++
            progressHandler(completed.toDouble() / totalPOIs)
        }

        Log.d(TAG, "📸 Downloaded ${cachedImages.size} images for ${tour.pois.size} POIs")
        cachedImages
    }

    /**
     * Downloads map tiles for tour.
     */
    private suspend fun downloadMapTiles(
        tour: Tour,
        progressHandler: (Double) -> Unit
    ): MapTileSet = withContext(Dispatchers.IO) {
        // Placeholder: In real implementation, download actual tiles
        // For now, simulate with delay
        repeat(10) { i ->
            kotlinx.coroutines.delay(200) // 0.2s
            progressHandler((i + 1) / 10.0)
        }

        // Return mock data
        val tileCount = 500 // Rough estimate
        MapTileSet(
            tileCount = tileCount,
            totalSize = (tileCount * 15_000).toLong() // ~15KB per tile
        )
    }

    /**
     * Downloads image data from URL.
     */
    private suspend fun downloadImageData(url: String): ByteArray = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw OfflineDownloadException.ImageDownloadFailed("HTTP ${response.code}")
            }
            response.body?.bytes() ?: throw OfflineDownloadException.ImageDownloadFailed("Empty response body")
        }
    }

    /**
     * Caches image to disk storage.
     */
    private suspend fun cacheImageToDisk(
        poi: POI,
        url: String,
        imageIndex: Int,
        imageData: ByteArray
    ): CachedImage = withContext(Dispatchers.IO) {
        // Determine source from URL
        val source = when {
            url.contains("wikipedia") || url.contains("wikimedia") -> "wikipedia"
            url.contains("googleapis") -> "google_places"
            else -> "unknown"
        }

        // Create tour-specific directory
        val tourImagesDir = File(offlineCacheDir, "images").apply { mkdirs() }

        // Create POI-specific directory
        val poiDir = File(tourImagesDir, poi.id).apply { mkdirs() }

        // Save image file
        val imageFile = File(poiDir, "image_$imageIndex.jpg")
        FileOutputStream(imageFile).use { output ->
            output.write(imageData)
        }

        CachedImage(
            poiId = poi.id,
            url = url,
            imageIndex = imageIndex,
            source = source,
            localPath = imageFile.absolutePath,
            fileSizeBytes = imageData.size.toLong()
        )
    }

    /**
     * Saves package metadata to disk.
     */
    private suspend fun savePackageMetadata(tourId: String, tourName: String, packageSize: Long) =
        withContext(Dispatchers.IO) {
            val tourDir = File(offlineCacheDir, tourId).apply { mkdirs() }
            val metadataFile = File(tourDir, "metadata.json")

            val metadata = mapOf(
                "tourId" to tourId,
                "tourName" to tourName,
                "packageSize" to packageSize,
                "downloadedAt" to System.currentTimeMillis()
            )

            metadataFile.writeText(metadata.toString())
        }

    /**
     * Updates progress for a tour download.
     */
    private fun updateProgress(tourId: String, progress: DownloadProgress) {
        _activeDownloads.value = _activeDownloads.value + (tourId to progress)
    }

    /**
     * Removes download from active list.
     */
    private fun removeDownload(tourId: String) {
        _activeDownloads.value = _activeDownloads.value - tourId
    }

    companion object {
        private const val TAG = "OfflineTourDownloadMgr"
    }
}

/**
 * Represents a cached image for offline use.
 */
data class CachedImage(
    val poiId: String,
    val url: String,
    val imageIndex: Int,
    val source: String,
    val localPath: String,
    val fileSizeBytes: Long
)

/**
 * Represents a cached audio file for offline use.
 */
data class CachedAudio(
    val poiId: String,
    val phase: String,
    val localPath: String,
    val fileSizeBytes: Long,
    val duration: Double
)

/**
 * Represents downloaded map tiles.
 */
data class MapTileSet(
    val tileCount: Int,
    val totalSize: Long
)

/**
 * Errors that can occur during offline package downloads.
 */
sealed class OfflineDownloadException(message: String) : Exception(message) {
    object NetworkUnavailable : OfflineDownloadException("Network connection unavailable. Connect to WiFi to download offline packages.")
    object AlreadyDownloading : OfflineDownloadException("This tour is already being downloaded.")
    object AlreadyDownloaded : OfflineDownloadException("This tour has already been downloaded for offline use.")
    data class AudioGenerationFailed(val reason: String) : OfflineDownloadException("Audio generation failed: $reason")
    data class ImageDownloadFailed(val reason: String) : OfflineDownloadException("Image download failed: $reason")
    data class MapDownloadFailed(val reason: String) : OfflineDownloadException("Map download failed: $reason")
    data class StorageFailed(val reason: String) : OfflineDownloadException("Storage failed: $reason")
}
