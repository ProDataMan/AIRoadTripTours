package com.airoadtrip.data.repository

import android.util.Log
import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI
import com.airoadtrip.core.models.POICategory
import com.airoadtrip.core.models.POIRating
import com.airoadtrip.core.utils.Result
import com.airoadtrip.data.BuildConfig
import com.airoadtrip.data.api.*
import com.airoadtrip.data.cache.*
import com.airoadtrip.data.db.dao.POIDao
import com.airoadtrip.data.db.entity.POIEntity
import com.airoadtrip.domain.repository.CacheStrategy
import com.airoadtrip.domain.repository.POIRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class POIRepositoryImpl @Inject constructor(
    private val wikipediaApi: WikipediaApi,
    private val yelpApi: YelpApi,
    private val newsApi: NewsApi,
    private val placesApi: GooglePlacesApi,
    private val poiDao: POIDao,
    private val memoryCache: MemoryCache,
    private val enrichPOIDescriptionUseCase: com.airoadtrip.domain.usecase.EnrichPOIDescriptionUseCase,
    private val fetchWikipediaCommonsImagesUseCase: com.airoadtrip.data.usecase.FetchWikipediaCommonsImagesUseCase
) : POIRepository {

    override suspend fun getPOIsNear(
        location: Location,
        radius: Int,
        categories: Set<POICategory>?,
        strategy: CacheStrategy
    ): Result<List<POI>> = withContext(Dispatchers.IO) {
        val cacheKey = CacheKeyBuilder.poisByLocation(location.latitude, location.longitude, radius)

        when (strategy) {
            CacheStrategy.NetworkOnly -> fetchFromNetwork(location, radius, categories)
            CacheStrategy.CacheOnly -> fetchFromCache(cacheKey)
            CacheStrategy.CacheFirst -> {
                // Try memory cache with radius tolerance (1 mile)
                val nearbyCacheHit = findNearbyCachedResult(location, radius, toleranceMiles = 1.0)
                if (nearbyCacheHit != null) {
                    Log.d(TAG, "Cache hit for nearby location (tolerance: 1 mile)")
                    return@withContext Result.Success(nearbyCacheHit)
                }

                // Try disk cache
                val diskResult = fetchFromDisk(location, radius)
                if (diskResult is Result.Success && diskResult.data.isNotEmpty()) {
                    memoryCache.put(cacheKey, diskResult.data)
                    return@withContext diskResult
                }

                // Fallback to network
                val networkResult = fetchFromNetwork(location, radius, categories)
                if (networkResult is Result.Success) {
                    memoryCache.put(cacheKey, networkResult.data)
                    cacheToDisk(networkResult.data)
                }
                networkResult
            }
            CacheStrategy.CacheThenNetwork -> {
                // Return cached data immediately, then fetch fresh data
                val cached = memoryCache.get<List<POI>>(cacheKey)
                    ?: (fetchFromDisk(location, radius) as? Result.Success)?.data

                // Fetch fresh data in background
                val networkResult = fetchFromNetwork(location, radius, categories)
                if (networkResult is Result.Success) {
                    memoryCache.put(cacheKey, networkResult.data)
                    cacheToDisk(networkResult.data)
                }

                cached?.let { Result.Success(it) } ?: networkResult
            }
        }
    }

    override suspend fun getPOIById(id: String): Result<POI> = withContext(Dispatchers.IO) {
        val cacheKey = CacheKeyBuilder.poiById(id)

        // Try memory cache
        memoryCache.get<POI>(cacheKey)?.let {
            return@withContext Result.Success(it)
        }

        // Try disk cache
        try {
            poiDao.getById(id)?.let { entity ->
                val poi = entity.toDomain()
                memoryCache.put(cacheKey, poi)
                return@withContext Result.Success(poi)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching POI from disk", e)
        }

        Result.error(Exception("POI not found: $id"))
    }

    private suspend fun fetchFromNetwork(
        location: Location,
        radius: Int,
        categories: Set<POICategory>?
    ): Result<List<POI>> {
        val allPOIs = mutableListOf<POI>()

        // If categories specified, search only for those categories
        if (categories != null && categories.isNotEmpty()) {
            for (category in categories) {
                val googleResult = fetchFromGooglePlaces(location, radius, category)
                if (googleResult is Result.Success) {
                    allPOIs.addAll(googleResult.data)
                }
                // Rate limiting: delay between requests to avoid API throttling
                delay(150)
            }
        } else {
            // Fallback: Search only most popular categories if none specified
            // REDUCED from 18 to 6 to prevent API throttling
            val commonCategories = listOf(
                POICategory.LANDMARK,
                POICategory.MUSEUM,
                POICategory.PARK,
                POICategory.RESTAURANT,
                POICategory.HISTORIC,
                POICategory.VIEWPOINT
            )

            for (cat in commonCategories) {
                val result = fetchFromGooglePlaces(location, radius, cat)
                if (result is Result.Success) {
                    allPOIs.addAll(result.data)
                }
                // Rate limiting: delay between requests to avoid API throttling
                delay(150)
            }
        }

        // Also fetch from Wikipedia for additional attractions
        val wikipediaResult = fetchFromWikipedia(location, radius)
        if (wikipediaResult is Result.Success) {
            allPOIs.addAll(wikipediaResult.data)
        }

        // If we have any results, return them
        if (allPOIs.isNotEmpty()) {
            // Remove duplicates based on proximity (within 50 meters) and same name
            val uniquePOIs = removeDuplicates(allPOIs)

            // Enrich POIs with AI-generated descriptions for those that need it
            Log.d(TAG, "Enriching ${uniquePOIs.size} POIs with AI descriptions...")
            val enrichedPOIs = enrichPOIDescriptionUseCase.enrichMultiple(uniquePOIs)
            Log.d(TAG, "✅ POI enrichment complete")

            return Result.Success(enrichedPOIs)
        }

        return Result.error(Exception("No POIs found nearby"))
    }

    /**
     * Removes duplicate POIs based on location proximity and name similarity.
     */
    private fun removeDuplicates(pois: List<POI>): List<POI> {
        val unique = mutableListOf<POI>()

        for (poi in pois) {
            val isDuplicate = unique.any { existing ->
                // Consider duplicates if within 50 meters and same name
                val distance = existing.location.distanceTo(poi.location)
                distance < 0.031 && // 50 meters in miles
                existing.name.equals(poi.name, ignoreCase = true)
            }

            if (!isDuplicate) {
                unique.add(poi)
            }
        }

        return unique
    }

    private suspend fun fetchFromWikipedia(
        location: Location,
        radius: Int
    ): Result<List<POI>> {
        return try {
            val coordinates = "${location.latitude}|${location.longitude}"
            val response = wikipediaApi.searchNearby(
                coordinates = coordinates,
                radius = radius,
                limit = 10
            )

            val geoResults = response.query?.geosearch ?: emptyList()
            if (geoResults.isEmpty()) {
                return Result.error(Exception("No Wikipedia results found"))
            }

            val pageIds = geoResults.joinToString("|") { it.pageId.toString() }
            val pagesResponse = wikipediaApi.getPages(pageIds = pageIds)
            val pages = pagesResponse.query?.pages?.values ?: emptyList()

            val pois = pages.mapNotNull { page ->
                val geoResult = geoResults.find { it.pageId == page.pageId } ?: return@mapNotNull null

                // Categorize based on title and content
                val category = categorizeWikipediaPage(page.title, page.extract)

                // Extract image URL from thumbnail or original
                val imageUrl = page.thumbnail?.source ?: page.original?.source
                val imageUrls = if (imageUrl != null) listOf(imageUrl) else emptyList()

                POI(
                    id = "wiki_${page.pageId}",
                    name = page.title,
                    category = category,
                    location = Location(geoResult.lat, geoResult.lon),
                    description = page.extract,
                    tags = listOf("wikipedia"),
                    distance = location.distanceTo(Location(geoResult.lat, geoResult.lon)),
                    images = imageUrls, // Store image URLs in images list
                    enrichmentData = buildMap {
                        put("source", "wikipedia")
                        imageUrl?.let { put("imageUrl", it) }
                        put("pageId", page.pageId)
                    }
                )
            }

            Result.Success(pois)
        } catch (e: Exception) {
            Log.e(TAG, "Wikipedia API error", e)
            Result.error(Exception("Wikipedia API failed: ${e.message}", e))
        }
    }

    private suspend fun fetchFromYelp(
        location: Location,
        radius: Int,
        category: POICategory?
    ): Result<List<POI>> {
        return try {
            val yelpCategory = mapCategoryToYelp(category)
            val response = yelpApi.searchBusinesses(
                latitude = location.latitude,
                longitude = location.longitude,
                categories = yelpCategory,
                radius = radius,
                authorization = "Bearer ${BuildConfig.YELP_API_KEY}"
            )

            val pois = response.businesses.map { business ->
                val imageUrls = business.imageUrl?.let { listOf(it) } ?: emptyList()

                POI(
                    id = "yelp_${business.id}",
                    name = business.name,
                    category = mapYelpToCategory(business.categories),
                    location = Location(
                        business.coordinates?.latitude ?: location.latitude,
                        business.coordinates?.longitude ?: location.longitude
                    ),
                    description = business.location?.formattedAddress(),
                    tags = business.categories?.map { it.title } ?: emptyList(),
                    distance = business.distance?.times(0.000621371), // meters to miles
                    images = imageUrls, // Store image URLs in images list
                    enrichmentData = buildMap {
                        put("source", "yelp")
                        business.imageUrl?.let { put("imageUrl", it) }
                        business.rating?.let { put("rating", it) }
                        business.reviewCount?.let { put("reviewCount", it) }
                        business.price?.let { put("price", it) }
                    }
                )
            }

            Result.Success(pois)
        } catch (e: Exception) {
            Log.e(TAG, "Yelp API error", e)
            Result.error(Exception("Yelp API failed: ${e.message}", e))
        }
    }

    private suspend fun fetchFromGooglePlaces(
        location: Location,
        radius: Int,
        category: POICategory?
    ): Result<List<POI>> {
        return try {
            val locationString = "${location.latitude},${location.longitude}"
            val placeType = mapCategoryToGooglePlaces(category)

            val response = placesApi.searchNearby(
                location = locationString,
                radius = radius,
                type = placeType,
                key = GOOGLE_PLACES_API_KEY
            )

            if (response.status != "OK" && response.status != "ZERO_RESULTS") {
                return Result.error(Exception("Google Places API error: ${response.errorMessage}"))
            }

            val pois = (response.results ?: emptyList()).map { place ->
                val poiLocation = Location(
                    place.geometry?.location?.lat ?: location.latitude,
                    place.geometry?.location?.lng ?: location.longitude
                )

                // Create POIRating from Google Places data
                val poiRating = if (place.rating != null && place.userRatingsTotal != null) {
                    POIRating(
                        averageRating = place.rating,
                        totalRatings = place.userRatingsTotal,
                        priceLevel = place.priceLevel
                    )
                } else null

                // Create POI with basic info first
                val basicPoi = POI(
                    id = "google_${place.placeId}",
                    name = place.name,
                    category = mapGooglePlacesToCategory(place.types),
                    location = poiLocation,
                    description = place.formattedAddress,
                    tags = place.types ?: emptyList(),
                    distance = location.distanceTo(poiLocation),
                    rating = poiRating,
                    images = emptyList(), // Will be populated below
                    enrichmentData = buildMap {
                        put("source", "google_places")
                        put("placeId", place.placeId)
                        place.rating?.let { put("rating", it) }
                        place.userRatingsTotal?.let { put("userRatingsTotal", it) }
                    }
                )

                // Try Wikipedia Commons first (FREE)
                val wikipediaImages = try {
                    fetchWikipediaCommonsImagesUseCase(basicPoi, limit = 5)
                } catch (e: Exception) {
                    Log.w(TAG, "Wikipedia Commons fetch failed for ${place.name}", e)
                    emptyList()
                }

                // Use Wikipedia Commons images if available, otherwise fallback to Google Places (PAID)
                val imageUrls = if (wikipediaImages.isNotEmpty()) {
                    Log.d(TAG, "✅ Using ${wikipediaImages.size} Wikipedia Commons images for ${place.name}")
                    wikipediaImages
                } else {
                    val googleImages = place.photos?.take(5)?.map { photo ->
                        photo.getPhotoUrl(GOOGLE_PLACES_API_KEY, maxWidth = 800)
                    } ?: emptyList()

                    if (googleImages.isNotEmpty()) {
                        Log.d(TAG, "💰 Using ${googleImages.size} Google Places images for ${place.name} (Wikipedia unavailable)")
                    }
                    googleImages
                }

                // Return POI with prioritized images
                basicPoi.copy(
                    images = imageUrls,
                    enrichmentData = (basicPoi.enrichmentData ?: emptyMap()) + buildMap {
                        if (imageUrls.isNotEmpty()) {
                            put("imageUrl", imageUrls.first())
                            put("imageSource", if (wikipediaImages.isNotEmpty()) "wikipedia" else "google_places")
                        }
                    }
                )
            }

            Result.Success(pois)
        } catch (e: Exception) {
            Log.e(TAG, "Google Places API error", e)
            Result.error(Exception("Google Places API failed: ${e.message}", e))
        }
    }

    private suspend fun fetchFromCache(cacheKey: String): Result<List<POI>> {
        memoryCache.get<List<POI>>(cacheKey)?.let {
            return Result.Success(it)
        }
        return Result.error(Exception("Cache miss"))
    }

    private suspend fun fetchFromDisk(location: Location, radius: Int): Result<List<POI>> {
        return try {
            // Calculate bounding box from center point and radius
            val radiusMiles = radius * 0.000621371
            val latDelta = radiusMiles / 69.0
            val lonDelta = radiusMiles / (69.0 * Math.cos(Math.toRadians(location.latitude)))

            val pois = poiDao.getInBounds(
                minLat = location.latitude - latDelta,
                maxLat = location.latitude + latDelta,
                minLon = location.longitude - lonDelta,
                maxLon = location.longitude + lonDelta
            ).map { it.toDomain() }

            Result.Success(pois)
        } catch (e: Exception) {
            Log.e(TAG, "Disk cache error", e)
            Result.error(Exception("Disk cache failed: ${e.message}", e))
        }
    }

    private suspend fun cacheToDisk(pois: List<POI>) {
        try {
            val entities = pois.map { POIEntity.fromDomain(it) }
            poiDao.insertAll(entities)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to cache to disk", e)
        }
    }

    private fun mapCategoryToYelp(category: POICategory?): String? {
        return when (category) {
            POICategory.RESTAURANT -> "restaurants"
            POICategory.CAFE -> "cafes"
            POICategory.MUSEUM -> "museums"
            POICategory.PARK -> "parks"
            POICategory.BEACH -> "beaches"
            POICategory.HOTEL -> "hotels"
            POICategory.SHOPPING -> "shopping"
            else -> null
        }
    }

    private fun mapCategoryToGooglePlaces(category: POICategory?): String? {
        return when (category) {
            POICategory.RESTAURANT -> "restaurant"
            POICategory.CAFE -> "cafe"
            POICategory.MUSEUM -> "museum"
            POICategory.ART_GALLERY -> "art_gallery"
            POICategory.PARK -> "park"
            POICategory.HISTORIC -> "historical_landmark"
            POICategory.VIEWPOINT -> "scenic_viewpoint"
            POICategory.BEACH -> "natural_feature"
            POICategory.LAKE -> "natural_feature"
            POICategory.WATERFALL -> "natural_feature"
            POICategory.HIKING -> "hiking_trail"
            POICategory.HOTEL -> "lodging"
            POICategory.LAUNDROMAT -> "laundry"
            POICategory.SHOPPING -> "shopping_mall"
            POICategory.ENTERTAINMENT -> "entertainment_venue"
            POICategory.LANDMARK -> "landmark"
            POICategory.ZOO -> "zoo"
            POICategory.AQUARIUM -> "aquarium"
            POICategory.THEME_PARK -> "amusement_park"
            POICategory.GOVERNMENT -> "government_office"
            POICategory.ATTRACTION -> "tourist_attraction"
            POICategory.EV_CHARGER -> "electric_vehicle_charging_station"
            else -> "point_of_interest"
        }
    }

    private fun mapYelpToCategory(categories: List<com.airoadtrip.data.api.dto.YelpCategory>?): POICategory {
        val aliases = categories?.map { it.alias } ?: emptyList()
        return when {
            aliases.any { it.contains("restaurant") } -> POICategory.RESTAURANT
            aliases.any { it.contains("cafe") || it.contains("coffee") } -> POICategory.CAFE
            aliases.any { it.contains("museum") } -> POICategory.MUSEUM
            aliases.any { it.contains("park") } -> POICategory.PARK
            aliases.any { it.contains("beach") } -> POICategory.BEACH
            aliases.any { it.contains("hotel") || it.contains("lodging") } -> POICategory.HOTEL
            else -> POICategory.ATTRACTION
        }
    }

    private fun mapGooglePlacesToCategory(types: List<String>?): POICategory {
        return when {
            types == null -> POICategory.ATTRACTION
            // More specific categories first
            types.contains("laundry") -> POICategory.LAUNDROMAT
            types.contains("zoo") -> POICategory.ZOO
            types.contains("aquarium") -> POICategory.AQUARIUM
            types.contains("amusement_park") || types.contains("theme_park") -> POICategory.THEME_PARK
            types.contains("art_gallery") -> POICategory.ART_GALLERY
            types.contains("government_office") || types.contains("city_hall") || types.contains("courthouse") -> POICategory.GOVERNMENT
            types.contains("landmark") -> POICategory.LANDMARK
            // Then existing mappings
            types.contains("park") -> POICategory.PARK
            types.contains("restaurant") -> POICategory.RESTAURANT
            types.contains("cafe") -> POICategory.CAFE
            types.contains("museum") -> POICategory.MUSEUM
            types.contains("historical_landmark") || types.contains("landmark") -> POICategory.HISTORIC
            types.contains("scenic_viewpoint") || types.contains("viewpoint") -> POICategory.VIEWPOINT
            types.contains("natural_feature") -> POICategory.BEACH
            types.contains("beach") -> POICategory.BEACH
            types.contains("lake") -> POICategory.LAKE
            types.contains("waterfall") -> POICategory.WATERFALL
            types.contains("hiking_trail") || types.contains("trail") -> POICategory.HIKING
            types.contains("lodging") -> POICategory.HOTEL
            types.contains("hotel") -> POICategory.HOTEL
            types.contains("shopping_mall") -> POICategory.SHOPPING
            types.contains("store") -> POICategory.SHOPPING
            types.contains("entertainment_venue") || types.contains("theater") || types.contains("cinema") -> POICategory.ENTERTAINMENT
            types.contains("electric_vehicle_charging_station") -> POICategory.EV_CHARGER
            types.contains("tourist_attraction") -> POICategory.ATTRACTION
            types.contains("point_of_interest") -> POICategory.ATTRACTION
            else -> POICategory.ATTRACTION
        }
    }

    /**
     * Categorizes Wikipedia pages based on title and content.
     */
    private fun categorizeWikipediaPage(title: String, extract: String?): POICategory {
        val text = "$title ${extract ?: ""}".lowercase()

        return when {
            // Government buildings
            text.contains("city hall") ||
            text.contains("courthouse") ||
            text.contains("government") ||
            text.contains("capitol") -> POICategory.GOVERNMENT

            // Zoos and aquariums
            text.contains("zoo") ||
            text.contains("wildlife park") -> POICategory.ZOO

            text.contains("aquarium") ||
            text.contains("marine") -> POICategory.AQUARIUM

            // Theme parks
            text.contains("theme park") ||
            text.contains("amusement park") ||
            text.contains("water park") -> POICategory.THEME_PARK

            // Art galleries
            text.contains("art gallery") ||
            text.contains("gallery of art") -> POICategory.ART_GALLERY

            // Laundromats
            text.contains("laundromat") ||
            text.contains("laundry") ||
            text.contains("wash and fold") -> POICategory.LAUNDROMAT

            // Parks and natural features
            text.contains("park") ||
            text.contains("garden") ||
            text.contains("trail") ||
            text.contains("forest") ||
            text.contains("wildlife") -> POICategory.PARK

            // Beaches and water features
            text.contains("beach") ||
            text.contains("lake") ||
            text.contains("river") ||
            text.contains("waterfront") -> POICategory.BEACH

            // Museums and cultural sites
            text.contains("museum") ||
            text.contains("gallery") -> POICategory.MUSEUM

            // Historic landmarks
            text.contains("historic") ||
            text.contains("monument") ||
            text.contains("memorial") -> POICategory.HISTORIC

            // Landmarks (statues, towers, etc.)
            text.contains("statue") ||
            text.contains("tower") ||
            text.contains("bridge") ||
            text.contains("landmark") -> POICategory.LANDMARK

            // Hotels and lodging
            text.contains("hotel") ||
            text.contains("resort") ||
            text.contains("inn") ||
            text.contains("lodge") -> POICategory.HOTEL

            // Restaurants and dining
            text.contains("restaurant") ||
            text.contains("diner") ||
            text.contains("eatery") -> POICategory.RESTAURANT

            // Cafes
            text.contains("cafe") ||
            text.contains("coffee") ||
            text.contains("bakery") -> POICategory.CAFE

            // Shopping
            text.contains("mall") ||
            text.contains("market") ||
            text.contains("shopping") -> POICategory.SHOPPING

            // Default to landmark for Wikipedia entries (typically notable places)
            else -> POICategory.LANDMARK
        }
    }

    /**
     * Finds a cached result for a nearby location within the tolerance radius.
     * Returns null if no nearby cache hit is found.
     */
    private fun findNearbyCachedResult(
        location: Location,
        radius: Int,
        toleranceMiles: Double
    ): List<POI>? {
        // Check memory cache for nearby locations
        // Generate potential cache keys for locations within tolerance
        val latStep = toleranceMiles / 69.0 // Approximate degrees per mile latitude
        val lonStep = toleranceMiles / (69.0 * Math.cos(Math.toRadians(location.latitude)))

        // Check a 3x3 grid of nearby cache keys
        for (latOffset in -1..1) {
            for (lonOffset in -1..1) {
                val nearbyLat = location.latitude + (latOffset * latStep)
                val nearbyLon = location.longitude + (lonOffset * lonStep)
                val nearbyCacheKey = CacheKeyBuilder.poisByLocation(nearbyLat, nearbyLon, radius)

                memoryCache.get<List<POI>>(nearbyCacheKey)?.let { cachedPOIs ->
                    // Filter POIs to ensure they're actually within the original radius
                    val filteredPOIs = cachedPOIs.filter { poi ->
                        val distanceToLocation = poi.location.distanceTo(location)
                        distanceToLocation <= (radius * 0.000621371) // Convert meters to miles
                    }

                    if (filteredPOIs.isNotEmpty()) {
                        return filteredPOIs
                    }
                }
            }
        }

        return null
    }

    companion object {
        private const val TAG = "POIRepository"
        private const val DEFAULT_RADIUS = 5000 // meters (~3 miles)
        private val GOOGLE_PLACES_API_KEY: String get() = BuildConfig.GOOGLE_PLACES_API_KEY
    }
}
