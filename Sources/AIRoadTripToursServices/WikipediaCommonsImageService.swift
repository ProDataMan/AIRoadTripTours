import Foundation
import AIRoadTripToursCore

/// Service for fetching free images from Wikipedia Commons (FREE, unlimited).
@available(iOS 17.0, macOS 14.0, *)
public actor WikipediaCommonsImageService {

    private let urlSession: URLSession
    private let baseURL = "https://en.wikipedia.org/w/api.php"

    public init(urlSession: URLSession = .shared) {
        self.urlSession = urlSession
    }

    /// Fetches images from Wikipedia Commons for a POI.
    ///
    /// - Parameters:
    ///   - poi: The POI to fetch images for
    ///   - limit: Maximum number of images to return (default: 5)
    /// - Returns: Array of POI images from Wikipedia Commons
    public func fetchImages(for poi: POI, limit: Int = 5) async throws -> [POIImage] {
        // First search for the Wikipedia article
        guard let pageTitle = try await searchArticle(query: poi.name) else {
            print("📚 No Wikipedia article found for \(poi.name)")
            return []
        }

        // Fetch images from the article
        return try await fetchArticleImages(pageTitle: pageTitle, limit: limit)
    }

    // MARK: - Search

    private func searchArticle(query: String) async throws -> String? {
        let searchQuery = query.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? query

        let urlString = """
        \(baseURL)?\
        action=query&\
        format=json&\
        list=search&\
        srsearch=\(searchQuery)&\
        srlimit=1
        """

        guard let url = URL(string: urlString) else {
            throw WikipediaCommonsError.invalidURL
        }

        var request = URLRequest(url: url)
        request.addValue("AIRoadTripTours/1.0", forHTTPHeaderField: "User-Agent")

        let (data, response) = try await urlSession.data(for: request)

        guard let httpResponse = response as? HTTPURLResponse else {
            throw WikipediaCommonsError.invalidResponse
        }

        guard (200...299).contains(httpResponse.statusCode) else {
            throw WikipediaCommonsError.httpError(statusCode: httpResponse.statusCode)
        }

        // Parse search results
        guard let json = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let query = json["query"] as? [String: Any],
              let results = query["search"] as? [[String: Any]],
              let firstResult = results.first,
              let pageTitle = firstResult["title"] as? String else {
            return nil
        }

        return pageTitle
    }

    // MARK: - Image Fetching

    private func fetchArticleImages(pageTitle: String, limit: Int) async throws -> [POIImage] {
        let encodedTitle = pageTitle.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? pageTitle

        // Fetch image info using prop=images
        let urlString = """
        \(baseURL)?\
        action=query&\
        format=json&\
        titles=\(encodedTitle)&\
        prop=images&\
        imlimit=\(limit)
        """

        guard let url = URL(string: urlString) else {
            throw WikipediaCommonsError.invalidURL
        }

        var request = URLRequest(url: url)
        request.addValue("AIRoadTripTours/1.0", forHTTPHeaderField: "User-Agent")

        let (data, response) = try await urlSession.data(for: request)

        guard let httpResponse = response as? HTTPURLResponse else {
            throw WikipediaCommonsError.invalidResponse
        }

        guard (200...299).contains(httpResponse.statusCode) else {
            throw WikipediaCommonsError.httpError(statusCode: httpResponse.statusCode)
        }

        // Parse image titles
        guard let json = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let query = json["query"] as? [String: Any],
              let pages = query["pages"] as? [String: Any],
              let page = pages.values.first as? [String: Any],
              let images = page["images"] as? [[String: Any]] else {
            print("📚 No images found in Wikipedia article for \(pageTitle)")
            return []
        }

        // Extract image titles and fetch their URLs
        var poiImages: [POIImage] = []
        for imageInfo in images.prefix(limit) {
            guard let imageTitle = imageInfo["title"] as? String else { continue }

            // Skip non-image files (icons, logos, etc.)
            if shouldSkipImage(title: imageTitle) {
                continue
            }

            // Fetch actual image URL
            if let imageURL = try await fetchImageURL(imageTitle: imageTitle) {
                poiImages.append(POIImage(
                    url: imageURL,
                    caption: extractCaption(from: imageTitle),
                    attribution: "Wikimedia Commons",
                    source: "Wikipedia Commons"
                ))
            }
        }

        print("📸 Found \(poiImages.count) Wikipedia Commons images for \(pageTitle)")
        return poiImages
    }

    private func fetchImageURL(imageTitle: String) async throws -> String? {
        let encodedTitle = imageTitle.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? imageTitle

        let urlString = """
        \(baseURL)?\
        action=query&\
        format=json&\
        titles=\(encodedTitle)&\
        prop=imageinfo&\
        iiprop=url&\
        iiurlwidth=800
        """

        guard let url = URL(string: urlString) else { return nil }

        var request = URLRequest(url: url)
        request.addValue("AIRoadTripTours/1.0", forHTTPHeaderField: "User-Agent")

        let (data, response) = try await urlSession.data(for: request)

        guard let httpResponse = response as? HTTPURLResponse,
              (200...299).contains(httpResponse.statusCode) else {
            return nil
        }

        // Parse image URL
        guard let json = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let query = json["query"] as? [String: Any],
              let pages = query["pages"] as? [String: Any],
              let page = pages.values.first as? [String: Any],
              let imageinfo = page["imageinfo"] as? [[String: Any]],
              let firstImage = imageinfo.first,
              let thumbURL = firstImage["thumburl"] as? String else {
            return nil
        }

        return thumbURL
    }

    // MARK: - Helper Methods

    private nonisolated func shouldSkipImage(title: String) -> Bool {
        let lowercased = title.lowercased()

        // Skip common non-photo images
        let skipPatterns = [
            "icon",
            "logo",
            "flag",
            "coat_of_arms",
            "symbol",
            "emblem",
            "wikisource",
            "wikiquote",
            "commons-logo",
            "red_pencil",
            "question_book",
            "ambox",
            ".svg",
            ".png" // Often icons/logos
        ]

        return skipPatterns.contains { lowercased.contains($0) }
    }

    private nonisolated func extractCaption(from imageTitle: String) -> String? {
        // Remove "File:" prefix
        var caption = imageTitle.replacingOccurrences(of: "File:", with: "")

        // Remove file extension
        if let dotIndex = caption.lastIndex(of: ".") {
            caption = String(caption[..<dotIndex])
        }

        // Replace underscores with spaces
        caption = caption.replacingOccurrences(of: "_", with: " ")

        return caption.isEmpty ? nil : caption
    }
}

/// Errors that can occur during Wikipedia Commons API calls.
public enum WikipediaCommonsError: Error, LocalizedError {
    case invalidURL
    case invalidResponse
    case httpError(statusCode: Int)
    case noImagesFound

    public var errorDescription: String? {
        switch self {
        case .invalidURL:
            return "Invalid URL for Wikipedia Commons API"
        case .invalidResponse:
            return "Invalid response from Wikipedia Commons API"
        case .httpError(let statusCode):
            return "Wikipedia Commons API HTTP error: \(statusCode)"
        case .noImagesFound:
            return "No images found in Wikipedia Commons"
        }
    }
}
