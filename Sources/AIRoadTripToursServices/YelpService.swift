import Foundation
import AIRoadTripToursCore

/// Service for fetching business data and images from Yelp Fusion API (FREE - 5,000 calls/day)
@available(iOS 17.0, macOS 14.0, *)
public actor YelpService {

    private let urlSession: URLSession
    private let apiKey: String

    public init(urlSession: URLSession = .shared, apiKey: String = ServiceConfiguration.yelpAPIKey) {
        self.urlSession = urlSession
        self.apiKey = apiKey
    }

    /// Fetches business photos and data from Yelp for a POI
    /// - Parameters:
    ///   - poi: The point of interest to search for
    ///   - limit: Maximum number of images to return (Yelp provides up to 3 photos per business)
    /// - Returns: Array of POIImage objects with Yelp photos
    public func fetchImages(for poi: POI, limit: Int = 3) async throws -> [POIImage] {
        // Skip if Yelp API is not configured
        guard ServiceConfiguration.isYelpConfigured else {
            print("⚠️ Yelp API key not configured, skipping Yelp image search")
            return []
        }

        // Step 1: Search for business to get business ID
        guard let businessId = try await searchBusiness(poi: poi) else {
            print("📷 No Yelp business found for \(poi.name)")
            return []
        }

        // Step 2: Fetch business details with photos
        return try await fetchBusinessPhotos(businessId: businessId, limit: limit)
    }

    // MARK: - Business Search

    private func searchBusiness(poi: POI) async throws -> String? {
        // Build search query
        let searchTerm = poi.name.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? poi.name

        let urlString = """
        https://api.yelp.com/v3/businesses/search?\
        term=\(searchTerm)&\
        latitude=\(poi.location.latitude)&\
        longitude=\(poi.location.longitude)&\
        limit=1&\
        radius=100
        """

        guard let url = URL(string: urlString) else {
            throw YelpServiceError.invalidURL
        }

        var request = URLRequest(url: url)
        request.addValue("Bearer \(apiKey)", forHTTPHeaderField: "Authorization")

        let (data, response) = try await urlSession.data(for: request)

        guard let httpResponse = response as? HTTPURLResponse else {
            throw YelpServiceError.invalidResponse
        }

        guard (200...299).contains(httpResponse.statusCode) else {
            throw YelpServiceError.httpError(statusCode: httpResponse.statusCode)
        }

        // Parse business ID from response
        guard let json = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let businesses = json["businesses"] as? [[String: Any]],
              let firstBusiness = businesses.first,
              let businessId = firstBusiness["id"] as? String else {
            return nil
        }

        return businessId
    }

    // MARK: - Business Details

    private func fetchBusinessPhotos(businessId: String, limit: Int) async throws -> [POIImage] {
        let urlString = "https://api.yelp.com/v3/businesses/\(businessId)"

        guard let url = URL(string: urlString) else {
            throw YelpServiceError.invalidURL
        }

        var request = URLRequest(url: url)
        request.addValue("Bearer \(apiKey)", forHTTPHeaderField: "Authorization")

        let (data, response) = try await urlSession.data(for: request)

        guard let httpResponse = response as? HTTPURLResponse else {
            throw YelpServiceError.invalidResponse
        }

        guard (200...299).contains(httpResponse.statusCode) else {
            throw YelpServiceError.httpError(statusCode: httpResponse.statusCode)
        }

        // Parse photos from response
        return try parseBusinessResponse(data, limit: limit)
    }

    private nonisolated func parseBusinessResponse(_ data: Data, limit: Int) throws -> [POIImage] {
        guard let json = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            return []
        }

        var images: [POIImage] = []

        // Extract photos (Yelp provides up to 3 photos)
        if let photos = json["photos"] as? [String] {
            for photoURL in photos.prefix(limit) {
                let poiImage = POIImage(
                    url: photoURL,
                    thumbnailURL: nil, // Yelp provides full-size URLs
                    caption: nil,
                    attribution: "Yelp",
                    source: "yelp"
                )
                images.append(poiImage)
            }
        }

        print("📷 Found \(images.count) Yelp images for business ID")
        return images
    }

    /// Fetches comprehensive business data from Yelp (for future narrative enrichment)
    public func fetchBusinessData(for poi: POI) async throws -> YelpBusinessData? {
        guard ServiceConfiguration.isYelpConfigured else {
            return nil
        }

        guard let businessId = try await searchBusiness(poi: poi) else {
            return nil
        }

        let urlString = "https://api.yelp.com/v3/businesses/\(businessId)"

        guard let url = URL(string: urlString) else {
            throw YelpServiceError.invalidURL
        }

        var request = URLRequest(url: url)
        request.addValue("Bearer \(apiKey)", forHTTPHeaderField: "Authorization")

        let (data, response) = try await urlSession.data(for: request)

        guard let httpResponse = response as? HTTPURLResponse else {
            throw YelpServiceError.invalidResponse
        }

        guard (200...299).contains(httpResponse.statusCode) else {
            throw YelpServiceError.httpError(statusCode: httpResponse.statusCode)
        }

        return try parseBusinessData(data)
    }

    private nonisolated func parseBusinessData(_ data: Data) throws -> YelpBusinessData? {
        guard let json = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            return nil
        }

        let rating = json["rating"] as? Double ?? 0.0
        let reviewCount = json["review_count"] as? Int ?? 0
        let price = json["price"] as? String
        let photos = json["photos"] as? [String] ?? []
        let categories = (json["categories"] as? [[String: Any]])?.compactMap { $0["title"] as? String } ?? []

        return YelpBusinessData(
            rating: rating,
            reviewCount: reviewCount,
            priceLevel: price,
            photos: photos,
            categories: categories
        )
    }
}

/// Yelp business data for narrative enrichment
public struct YelpBusinessData: Sendable {
    public let rating: Double
    public let reviewCount: Int
    public let priceLevel: String?
    public let photos: [String]
    public let categories: [String]
}

/// Errors that can occur during Yelp API calls
public enum YelpServiceError: Error, LocalizedError {
    case invalidURL
    case invalidResponse
    case httpError(statusCode: Int)
    case decodingError

    public var errorDescription: String? {
        switch self {
        case .invalidURL:
            return "Invalid URL for Yelp API"
        case .invalidResponse:
            return "Invalid response from Yelp API"
        case .httpError(let statusCode):
            return "Yelp API HTTP error: \(statusCode)"
        case .decodingError:
            return "Failed to decode Yelp API data"
        }
    }
}
