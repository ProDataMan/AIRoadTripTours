import Foundation
import AIRoadTripToursCore

/// Service for fetching and managing POI images from various sources.
/// Prioritizes free sources (Wikipedia Commons) over paid sources (Google Places).
@available(iOS 17.0, macOS 14.0, *)
public actor POIImageService {

    private let wikipediaCommonsService: WikipediaCommonsImageService

    public init(wikipediaCommonsService: WikipediaCommonsImageService = WikipediaCommonsImageService()) {
        self.wikipediaCommonsService = wikipediaCommonsService
    }

    /// Fetches images for a given POI.
    ///
    /// Priority order:
    /// 1. Wikipedia Commons (FREE)
    /// 2. Google Places (PAID - fallback only)
    ///
    /// - Parameters:
    ///   - poi: The POI to fetch images for
    ///   - limit: Maximum number of images to return (default: 5)
    /// - Returns: Array of POI images
    public func fetchImages(for poi: POI, limit: Int = 5) async throws -> [POIImage] {
        // Try Wikipedia Commons first (FREE)
        do {
            let wikipediaImages = try await wikipediaCommonsService.fetchImages(for: poi, limit: limit)
            if !wikipediaImages.isEmpty {
                print("✅ Using \(wikipediaImages.count) Wikipedia Commons images for \(poi.name)")
                return wikipediaImages
            }
        } catch {
            print("⚠️ Wikipedia Commons fetch failed for \(poi.name): \(error.localizedDescription)")
        }

        // Fallback: Check if POI already has images from Google Places (PAID)
        if !poi.images.isEmpty {
            print("💰 Falling back to \(poi.images.count) Google Places images for \(poi.name)")
            return poi.images.prefix(limit).map { url in
                POIImage(
                    url: url,
                    caption: nil, // Google Places doesn't provide captions in the basic API
                    attribution: "Google",
                    source: "Google Places"
                )
            }
        }

        // No images available from any source
        print("📷 No images found for \(poi.name)")
        return []
    }

    /// Fetches a high-resolution version of an image URL.
    ///
    /// - Parameter imageUrl: The original image URL
    /// - Returns: High-resolution image URL (or original if unavailable)
    public func fetchHighResolutionImage(for imageUrl: String) async -> String {
        // For Google Places, could request larger maxwidth
        // For now, return original URL
        return imageUrl
    }
}
