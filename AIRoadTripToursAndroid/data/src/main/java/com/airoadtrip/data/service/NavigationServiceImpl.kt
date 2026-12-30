package com.airoadtrip.data.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI
import com.airoadtrip.core.utils.Result
import com.airoadtrip.domain.service.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import com.airoadtrip.core.models.APIService
import com.airoadtrip.core.models.APIServicePricing
import com.airoadtrip.core.models.ApiUsageEvent
import com.airoadtrip.core.models.UsageOperation
import com.airoadtrip.data.BuildConfig
import com.airoadtrip.domain.service.UsageTracker
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementation of NavigationService using Google Maps APIs.
 *
 * Provides navigation launch capabilities and route calculation using Google Maps Directions API.
 */
@Singleton
class NavigationServiceImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val usageTracker: UsageTracker
) : NavigationService {

    /**
     * Short-lived route cache. Routes depend on traffic, so entries expire quickly, but
     * re-entering the tour screen or retrying from the same spot shouldn't pay again.
     */
    private data class CachedRoute(val route: RouteInfo, val fetchedAt: Long)

    private val routeCache = object : LinkedHashMap<String, CachedRoute>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedRoute>?): Boolean =
            size > MAX_CACHED_ROUTES
    }

    override suspend fun navigateTo(
        poi: POI,
        travelMode: TravelMode
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val uri = buildGoogleMapsNavigationUri(
                latitude = poi.location.latitude,
                longitude = poi.location.longitude,
                label = poi.name,
                travelMode = travelMode
            )

            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage("com.google.android.apps.maps")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            // Check if Google Maps is installed
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                Result.Success(Unit)
            } else {
                // Fallback to web version if app not installed
                val webUri = buildGoogleMapsWebUri(
                    latitude = poi.location.latitude,
                    longitude = poi.location.longitude,
                    label = poi.name
                )
                val webIntent = Intent(Intent.ACTION_VIEW, webUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(webIntent)
                Result.Success(Unit)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch navigation", e)
            Result.error(NavigationException.NavigationUnavailable)
        }
    }

    override suspend fun navigateTo(
        location: Location,
        name: String?,
        travelMode: TravelMode
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val uri = buildGoogleMapsNavigationUri(
                latitude = location.latitude,
                longitude = location.longitude,
                label = name,
                travelMode = travelMode
            )

            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage("com.google.android.apps.maps")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                Result.Success(Unit)
            } else {
                val webUri = buildGoogleMapsWebUri(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    label = name
                )
                val webIntent = Intent(Intent.ACTION_VIEW, webUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(webIntent)
                Result.Success(Unit)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch navigation", e)
            Result.error(NavigationException.NavigationUnavailable)
        }
    }

    override suspend fun getRoute(
        from: Location,
        to: Location,
        travelMode: TravelMode
    ): Result<RouteInfo> = withContext(Dispatchers.IO) {
        try {
            val origin = "${from.latitude},${from.longitude}"
            val destination = "${to.latitude},${to.longitude}"
            val mode = travelMode.toDirectionsApiMode()

            // ~100 m precision: same start/end point within a few minutes reuses the route
            val cacheKey = "${"%.3f".format(from.latitude)},${"%.3f".format(from.longitude)}->" +
                "${"%.3f".format(to.latitude)},${"%.3f".format(to.longitude)}:$mode"
            synchronized(routeCache) { routeCache[cacheKey] }
                ?.takeIf { System.currentTimeMillis() - it.fetchedAt < ROUTE_CACHE_TTL_MILLIS }
                ?.let { cached ->
                    usageTracker.record(
                        ApiUsageEvent(
                            service = APIService.DIRECTIONS_API,
                            operation = UsageOperation.DIRECTIONS,
                            cacheHit = true,
                            savedUsd = APIServicePricing.GoogleMaps.DIRECTIONS_PER_REQUEST,
                            detail = UsageOperation.CACHE_DIRECTIONS
                        )
                    )
                    return@withContext Result.Success(cached.route)
                }

            // Build Directions API URL
            val url = buildDirectionsApiUrl(origin, destination, mode)

            val request = Request.Builder()
                .url(url)
                .build()

            val response = okHttpClient.newCall(request).execute()

            if (!response.isSuccessful) {
                return@withContext Result.error(
                    NavigationException.ApiError("HTTP ${response.code}")
                )
            }

            val responseBody = response.body?.string()
                ?: return@withContext Result.error(
                    NavigationException.ApiError("Empty response body")
                )

            val routeInfo = parseDirectionsResponse(responseBody)
            synchronized(routeCache) {
                routeCache[cacheKey] = CachedRoute(routeInfo, System.currentTimeMillis())
            }
            Result.Success(routeInfo)

        } catch (e: Exception) {
            Log.e(TAG, "Failed to get route", e)
            Result.error(NavigationException.ApiError(e.message ?: "Unknown error"))
        }
    }

    override suspend fun getMultiStopRoute(
        from: Location,
        waypoints: List<POI>,
        travelMode: TravelMode
    ): Result<List<RouteSegment>> = withContext(Dispatchers.IO) {
        try {
            val segments = mutableListOf<RouteSegment>()
            var currentLocation = from

            for (poi in waypoints) {
                val routeResult = getRoute(
                    from = currentLocation,
                    to = poi.location,
                    travelMode = travelMode
                )

                when (routeResult) {
                    is Result.Success -> {
                        segments.add(
                            RouteSegment(
                                toPOI = poi,
                                routeInfo = routeResult.data
                            )
                        )
                        currentLocation = poi.location
                    }
                    is Result.Error -> {
                        return@withContext Result.error(routeResult.exception)
                    }
                    is Result.Loading -> {
                        // Skip loading state
                    }
                }
            }

            Result.Success(segments)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get multi-stop route", e)
            Result.error(NavigationException.ApiError(e.message ?: "Unknown error"))
        }
    }

    // MARK: - Private Helpers

    private fun buildGoogleMapsNavigationUri(
        latitude: Double,
        longitude: Double,
        label: String?,
        travelMode: TravelMode
    ): Uri {
        val travelModeParam = when (travelMode) {
            TravelMode.DRIVING -> "d"
            TravelMode.WALKING -> "w"
            TravelMode.BICYCLING -> "b"
            TravelMode.TRANSIT -> "r"
        }

        return Uri.parse("google.navigation:q=$latitude,$longitude&mode=$travelModeParam")
    }

    private fun buildGoogleMapsWebUri(
        latitude: Double,
        longitude: Double,
        label: String?
    ): Uri {
        val labelParam = label?.let { "&query=$it" } ?: ""
        return Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude$labelParam")
    }

    private fun buildDirectionsApiUrl(
        origin: String,
        destination: String,
        mode: String
    ): String {
        return "https://maps.googleapis.com/maps/api/directions/json" +
                "?origin=$origin" +
                "&destination=$destination" +
                "&mode=$mode" +
                "&units=imperial" +
                "&key=$GOOGLE_API_KEY"
    }

    private fun parseDirectionsResponse(responseBody: String): RouteInfo {
        val json = JSONObject(responseBody)
        val status = json.getString("status")

        if (status != "OK") {
            throw NavigationException.NoRouteFound
        }

        val routes = json.getJSONArray("routes")
        if (routes.length() == 0) {
            throw NavigationException.NoRouteFound
        }

        val route = routes.getJSONObject(0)
        val legs = route.getJSONArray("legs")
        val leg = legs.getJSONObject(0)

        // Parse distance (returned in meters by API)
        val distanceMeters = leg.getJSONObject("distance").getInt("value")
        val distanceMiles = distanceMeters * 0.000621371

        // Parse duration (returned in seconds by API)
        val durationSeconds = leg.getJSONObject("duration").getLong("value")

        // Parse traffic duration if available
        val trafficDelaySeconds = if (leg.has("duration_in_traffic")) {
            val trafficDuration = leg.getJSONObject("duration_in_traffic").getLong("value")
            trafficDuration - durationSeconds
        } else {
            null
        }

        // Parse steps
        val stepsJson = leg.getJSONArray("steps")
        val steps = (0 until stepsJson.length()).map { index ->
            val step = stepsJson.getJSONObject(index)

            val stepDistanceMeters = step.getJSONObject("distance").getInt("value")
            val stepDurationSeconds = step.getJSONObject("duration").getLong("value")
            val instructions = step.getString("html_instructions")
                .replace(Regex("<[^>]*>"), "") // Strip HTML tags

            val startLoc = step.getJSONObject("start_location")
            val endLoc = step.getJSONObject("end_location")

            RouteStep(
                instructions = instructions,
                distanceMiles = stepDistanceMeters * 0.000621371,
                durationSeconds = stepDurationSeconds,
                startLocation = Location(
                    latitude = startLoc.getDouble("lat"),
                    longitude = startLoc.getDouble("lng")
                ),
                endLocation = Location(
                    latitude = endLoc.getDouble("lat"),
                    longitude = endLoc.getDouble("lng")
                )
            )
        }

        // Parse polyline
        val encodedPolyline = route.getJSONObject("overview_polyline").getString("points")

        return RouteInfo(
            distanceMiles = distanceMiles,
            durationSeconds = durationSeconds,
            steps = steps,
            encodedPolyline = encodedPolyline,
            trafficDelaySeconds = trafficDelaySeconds
        )
    }

    private fun TravelMode.toDirectionsApiMode(): String {
        return when (this) {
            TravelMode.DRIVING -> "driving"
            TravelMode.WALKING -> "walking"
            TravelMode.BICYCLING -> "bicycling"
            TravelMode.TRANSIT -> "transit"
        }
    }

    companion object {
        private const val TAG = "NavigationService"
        private val GOOGLE_API_KEY = BuildConfig.GOOGLE_PLACES_API_KEY
        private const val ROUTE_CACHE_TTL_MILLIS = 10 * 60 * 1000L
        private const val MAX_CACHED_ROUTES = 50
    }
}
