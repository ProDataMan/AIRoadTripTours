package com.airoadtrip

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import com.airoadtrip.data.usage.UsageTrackingInterceptor
import dagger.hilt.android.HiltAndroidApp
import okhttp3.OkHttpClient
import javax.inject.Inject

@HiltAndroidApp
class AIRoadTripApp : Application(), ImageLoaderFactory {

    @Inject
    lateinit var usageTrackingInterceptor: UsageTrackingInterceptor

    /**
     * App-wide Coil image loader.
     *
     * - Requests go through the usage-tracking interceptor, so Google Place Photo
     *   loads ($0.007 each) appear in cost reports.
     * - A large persistent disk cache that ignores no-cache headers means each photo
     *   URL is downloaded (and paid for) once, not on every screen visit.
     */
    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient {
                OkHttpClient.Builder()
                    .addInterceptor(usageTrackingInterceptor)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(IMAGE_DISK_CACHE_BYTES)
                    .build()
            }
            .respectCacheHeaders(false)
            .build()
    }

    companion object {
        private const val IMAGE_DISK_CACHE_BYTES = 250L * 1024 * 1024
    }

    override fun onCreate() {
        super.onCreate()

        // Initialize any global dependencies
        initializeLogging()
        initializeAnalytics()
    }

    private fun initializeLogging() {
        // Set up logging framework (Timber, etc.)
    }

    private fun initializeAnalytics() {
        // Set up analytics if needed
    }
}
