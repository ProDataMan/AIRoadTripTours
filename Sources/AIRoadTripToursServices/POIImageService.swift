import Foundation
import AIRoadTripToursCore

/// Service for fetching images for Points of Interest from Wikipedia Commons and Google Maps.
@available(iOS 17.0, macOS 14.0, *)
public actor POIImageService {

    private let urlSession: URLSession
    private let imageCache: NSCache<NSString, NSArray>  // Memory cache
    private let diskCache: ImageDiskCache?  // Persistent disk cache

    public init(urlSession: URLSession = .shared) {
        self.urlSession = urlSession
        self.imageCache = NSCache()
        self.imageCache.countLimit = 100

        // Initialize disk cache
        self.diskCache = try? ImageDiskCache()
    }

    /// Fetches images for a POI from Wikipedia Commons, falling back to Google Places if needed.
    /// Checks disk cache first to minimize API calls.
    /// - Parameters:
    ///   - poi: The point of interest to fetch images for
    ///   - limit: Maximum number of images to fetch (default: 10)
    /// - Returns: Array of POIImage objects
    public func fetchImages(for poi: POI, limit: Int = 10) async throws -> [POIImage] {
        // Check memory cache first
        let cacheKey = "\(poi.id.uuidString)" as NSString
        if let cached = imageCache.object(forKey: cacheKey) as? [POIImage] {
            print("✅ Retrieved \(cached.count) images from memory cache for \(poi.name)")
            return cached
        }

        // Check disk cache next (persistent across app sessions)
        if let diskCache = diskCache, await diskCache.exists(for: poi.id, imageIndex: 0) {
            print("💾 Found cached images on disk for \(poi.name)")
            // Get the actual file URL for the cached image
            if let cachedFileURL = await diskCache.fileURL(for: poi.id, imageIndex: 0) {
                let cachedImage = POIImage(
                    url: cachedFileURL.path,  // Use file path that can be loaded
                    thumbnailURL: nil,
                    caption: nil,
                    attribution: "Cached",
                    source: "disk-cache"
                )
                return [cachedImage]
            }
        }

        print("🌐 No cache found for \(poi.name), fetching from network...")

        // Multi-tier FREE fallback chain before hitting paid Google API:
        // 1. Wikipedia Commons (FREE, unlimited)
        // 2. Yelp (FREE, 5,000 calls/day)
        // 3. Google Places (PAID - last resort)

        // Try Wikipedia Commons first
        var images = try await fetchFromWikipedia(poi: poi, limit: limit)

        // If Wikipedia returns no images, try Yelp
        if images.isEmpty {
            print("📷 No Wikipedia images found for \(poi.name), trying Yelp...")
            images = try await fetchFromYelp(poi: poi, limit: limit)
        }

        // If Yelp returns no images, try Google Places as last resort
        if images.isEmpty {
            print("📷 No Yelp images found for \(poi.name), trying Google Places...")
            images = try await fetchFromGooglePlaces(poi: poi, limit: limit)
        }

        // Cache results in memory
        if !images.isEmpty {
            imageCache.setObject(images as NSArray, forKey: cacheKey)

            // Download and cache first image to disk for offline use
            if let firstImage = images.first, let urlString = firstImage.thumbnailURL ?? (firstImage.url.isEmpty ? nil : firstImage.url) {
                Task {
                    await cacheImageToDisk(urlString: urlString, poi: poi, imageIndex: 0)
                }
            }
        }

        return images
    }

    // MARK: - Wikipedia Commons

    private func fetchFromWikipedia(poi: POI, limit: Int) async throws -> [POIImage] {
        // Build search query from POI name
        let searchTerm = poi.name.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? poi.name

        // Wikipedia Commons API endpoint
        let urlString = """
        https://commons.wikimedia.org/w/api.php?\
        action=query&\
        generator=search&\
        gsrsearch=\(searchTerm)&\
        gsrnamespace=6&\
        gsrlimit=\(limit)&\
        prop=imageinfo&\
        iiprop=url|extmetadata&\
        format=json
        """

        guard let url = URL(string: urlString) else {
            throw ImageServiceError.invalidURL
        }

        let (data, response) = try await urlSession.data(from: url)

        guard let httpResponse = response as? HTTPURLResponse else {
            throw ImageServiceError.invalidResponse
        }

        guard (200...299).contains(httpResponse.statusCode) else {
            throw ImageServiceError.httpError(statusCode: httpResponse.statusCode)
        }

        return try parseWikimediaResponse(data)
    }

    private nonisolated func parseWikimediaResponse(_ data: Data) throws -> [POIImage] {
        guard let json = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let query = json["query"] as? [String: Any],
              let pages = query["pages"] as? [String: Any] else {
            return []
        }

        var images: [POIImage] = []

        for (_, pageData) in pages {
            guard let page = pageData as? [String: Any],
                  let imageInfo = page["imageinfo"] as? [[String: Any]],
                  let firstImage = imageInfo.first else {
                continue
            }

            // Extract URL
            guard let urlString = firstImage["url"] as? String else {
                continue
            }

            // Extract thumbnail URL (use 800px width for thumbnails)
            let thumbnailURL = firstImage["thumburl"] as? String

            // Extract metadata
            let extMetadata = firstImage["extmetadata"] as? [String: Any]
            let caption = extractMetadataValue(from: extMetadata, key: "ImageDescription")
            let attribution = extractMetadataValue(from: extMetadata, key: "Artist")
                ?? extractMetadataValue(from: extMetadata, key: "Credit")

            let poiImage = POIImage(
                url: urlString,
                thumbnailURL: thumbnailURL,
                caption: caption,
                attribution: attribution,
                source: "wikipedia"
            )

            images.append(poiImage)
        }

        return images
    }

    // MARK: - Yelp

    private func fetchFromYelp(poi: POI, limit: Int) async throws -> [POIImage] {
        // Skip if Yelp API is not configured
        guard ServiceConfiguration.isYelpConfigured else {
            print("⚠️ Yelp API key not configured, skipping Yelp image search")
            return []
        }

        let yelpService = YelpService()
        return try await yelpService.fetchImages(for: poi, limit: limit)
    }

    // MARK: - Google Places

    private func fetchFromGooglePlaces(poi: POI, limit: Int) async throws -> [POIImage] {
        // First, search for the place to get the place ID
        guard let placeId = try await searchGooglePlace(poi: poi) else {
            print("📷 No Google Place found for \(poi.name)")
            return []
        }

        // Then fetch photos for that place
        return try await fetchGooglePlacePhotos(placeId: placeId, limit: limit)
    }

    private func searchGooglePlace(poi: POI) async throws -> String? {
        // Skip if Google Places API is not configured
        guard ServiceConfiguration.isGooglePlacesConfigured else {
            print("⚠️ Google Places API key not configured, skipping Google image search")
            return nil
        }

        // Build search query with name and location
        let searchTerm = poi.name.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? poi.name

        let apiKey = ServiceConfiguration.googlePlacesAPIKey

        let urlString = """
        https://maps.googleapis.com/maps/api/place/textsearch/json?\
        query=\(searchTerm)&\
        location=\(poi.location.latitude),\(poi.location.longitude)&\
        radius=1000&\
        key=\(apiKey)
        """

        guard let url = URL(string: urlString) else {
            throw ImageServiceError.invalidURL
        }

        let (data, response) = try await urlSession.data(from: url)

        guard let httpResponse = response as? HTTPURLResponse else {
            throw ImageServiceError.invalidResponse
        }

        guard (200...299).contains(httpResponse.statusCode) else {
            throw ImageServiceError.httpError(statusCode: httpResponse.statusCode)
        }

        // Parse response to get place_id
        guard let json = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let results = json["results"] as? [[String: Any]],
              let firstResult = results.first,
              let placeId = firstResult["place_id"] as? String else {
            return nil
        }

        return placeId
    }

    private func fetchGooglePlacePhotos(placeId: String, limit: Int) async throws -> [POIImage] {
        let apiKey = ServiceConfiguration.googlePlacesAPIKey

        let urlString = """
        https://maps.googleapis.com/maps/api/place/details/json?\
        place_id=\(placeId)&\
        fields=photos&\
        key=\(apiKey)
        """

        guard let url = URL(string: urlString) else {
            throw ImageServiceError.invalidURL
        }

        let (data, response) = try await urlSession.data(from: url)

        guard let httpResponse = response as? HTTPURLResponse else {
            throw ImageServiceError.invalidResponse
        }

        guard (200...299).contains(httpResponse.statusCode) else {
            throw ImageServiceError.httpError(statusCode: httpResponse.statusCode)
        }

        // Parse photos
        guard let json = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let result = json["result"] as? [String: Any],
              let photos = result["photos"] as? [[String: Any]] else {
            return []
        }

        var images: [POIImage] = []

        for photo in photos.prefix(limit) {
            guard let photoReference = photo["photo_reference"] as? String else {
                continue
            }

            // Build photo URL
            let photoURL = """
            https://maps.googleapis.com/maps/api/place/photo?\
            maxwidth=800&\
            photo_reference=\(photoReference)&\
            key=\(apiKey)
            """

            let thumbnailURL = """
            https://maps.googleapis.com/maps/api/place/photo?\
            maxwidth=400&\
            photo_reference=\(photoReference)&\
            key=\(apiKey)
            """

            // Extract attributions
            let attributions = (photo["html_attributions"] as? [String])?.joined(separator: ", ")

            let poiImage = POIImage(
                url: photoURL,
                thumbnailURL: thumbnailURL,
                caption: nil,
                attribution: attributions,
                source: "google"
            )

            images.append(poiImage)
        }

        print("📷 Found \(images.count) Google Places images for place ID: \(placeId)")
        return images
    }

    // MARK: - Helpers

    private nonisolated func extractMetadataValue(from metadata: [String: Any]?, key: String) -> String? {
        guard let metadata = metadata,
              let field = metadata[key] as? [String: Any],
              let value = field["value"] as? String else {
            return nil
        }

        // Strip HTML tags from value
        return value.replacingOccurrences(of: "<[^>]+>", with: "", options: .regularExpression)
    }

    // MARK: - Disk Caching

    /// Downloads and caches an image to disk for offline use.
    private func cacheImageToDisk(urlString: String, poi: POI, imageIndex: Int) async {
        guard let url = URL(string: urlString) else {
            print("❌ Invalid URL for caching: \(urlString)")
            return
        }

        do {
            let (data, _) = try await urlSession.data(from: url)
            try await diskCache?.store(imageData: data, for: poi.id, imageIndex: imageIndex)
            print("💾 Cached image to disk for POI: \(poi.name)")
        } catch {
            print("❌ Failed to cache image to disk: \(error)")
        }
    }

    /// Clears both memory and disk caches.
    public func clearCache() {
        // Clear memory cache
        imageCache.removeAllObjects()

        // Clear disk cache
        Task {
            try? await diskCache?.clearAll()
        }
        print("🗑️ Cleared all image caches (memory + disk)")
    }

    /// Returns cache statistics.
    public func cacheStatistics() async throws -> CacheStatistics? {
        try await diskCache?.statistics()
    }
}

/// Errors that can occur during image fetching
public enum ImageServiceError: Error, LocalizedError {
    case invalidURL
    case invalidResponse
    case httpError(statusCode: Int)
    case decodingError

    public var errorDescription: String? {
        switch self {
        case .invalidURL:
            return "Invalid URL for image fetch"
        case .invalidResponse:
            return "Invalid response from image service"
        case .httpError(let statusCode):
            return "HTTP error: \(statusCode)"
        case .decodingError:
            return "Failed to decode image data"
        }
    }
}
