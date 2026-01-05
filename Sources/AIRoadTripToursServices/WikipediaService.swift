import Foundation
import AIRoadTripToursCore

/// Service for fetching rich content from Wikipedia API (FREE, unlimited)
@available(iOS 17.0, macOS 14.0, *)
public actor WikipediaService {

    private let urlSession: URLSession
    private let baseURL = "https://en.wikipedia.org/w/api.php"

    public init(urlSession: URLSession = .shared) {
        self.urlSession = urlSession
    }

    /// Fetches Wikipedia article summary and content for a POI
    /// - Parameter poi: The point of interest to search for
    /// - Returns: Wikipedia content with summary, full text, and URL
    public func fetchArticle(for poi: POI) async throws -> WikipediaArticle? {
        // Search for article first
        guard let pageTitle = try await searchArticle(query: poi.name) else {
            print("📚 No Wikipedia article found for \(poi.name)")
            return nil
        }

        // Fetch full article content
        return try await fetchArticleContent(pageTitle: pageTitle, poiName: poi.name)
    }

    /// Fetches just the summary (first paragraph) for quick context
    /// - Parameter poi: The point of interest
    /// - Returns: Short summary text
    public func fetchSummary(for poi: POI) async throws -> String? {
        guard let pageTitle = try await searchArticle(query: poi.name) else {
            return nil
        }

        let urlString = """
        \(baseURL)?\
        action=query&\
        format=json&\
        prop=extracts&\
        exintro=true&\
        explaintext=true&\
        titles=\(pageTitle.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? pageTitle)
        """

        guard let url = URL(string: urlString) else {
            throw WikipediaServiceError.invalidURL
        }

        var request = URLRequest(url: url)
        request.addValue("AIRoadTripTours/1.0", forHTTPHeaderField: "User-Agent")

        let (data, response) = try await urlSession.data(for: request)

        guard let httpResponse = response as? HTTPURLResponse else {
            throw WikipediaServiceError.invalidResponse
        }

        guard (200...299).contains(httpResponse.statusCode) else {
            throw WikipediaServiceError.httpError(statusCode: httpResponse.statusCode)
        }

        return try parseSummary(data)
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
            throw WikipediaServiceError.invalidURL
        }

        var request = URLRequest(url: url)
        request.addValue("AIRoadTripTours/1.0", forHTTPHeaderField: "User-Agent")

        let (data, response) = try await urlSession.data(for: request)

        guard let httpResponse = response as? HTTPURLResponse else {
            throw WikipediaServiceError.invalidResponse
        }

        guard (200...299).contains(httpResponse.statusCode) else {
            throw WikipediaServiceError.httpError(statusCode: httpResponse.statusCode)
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

    // MARK: - Article Content

    private func fetchArticleContent(pageTitle: String, poiName: String) async throws -> WikipediaArticle? {
        let encodedTitle = pageTitle.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? pageTitle

        let urlString = """
        \(baseURL)?\
        action=query&\
        format=json&\
        prop=extracts|info&\
        inprop=url&\
        titles=\(encodedTitle)
        """

        guard let url = URL(string: urlString) else {
            throw WikipediaServiceError.invalidURL
        }

        var request = URLRequest(url: url)
        request.addValue("AIRoadTripTours/1.0", forHTTPHeaderField: "User-Agent")

        let (data, response) = try await urlSession.data(for: request)

        guard let httpResponse = response as? HTTPURLResponse else {
            throw WikipediaServiceError.invalidResponse
        }

        guard (200...299).contains(httpResponse.statusCode) else {
            throw WikipediaServiceError.httpError(statusCode: httpResponse.statusCode)
        }

        return try parseArticleContent(data, poiName: poiName)
    }

    // MARK: - Parsing

    private nonisolated func parseSummary(_ data: Data) throws -> String? {
        guard let json = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let query = json["query"] as? [String: Any],
              let pages = query["pages"] as? [String: Any],
              let page = pages.values.first as? [String: Any],
              let extract = page["extract"] as? String else {
            return nil
        }

        return extract
    }

    private nonisolated func parseArticleContent(_ data: Data, poiName: String) throws -> WikipediaArticle? {
        guard let json = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let query = json["query"] as? [String: Any],
              let pages = query["pages"] as? [String: Any],
              let page = pages.values.first as? [String: Any] else {
            return nil
        }

        let pageId = page["pageid"] as? Int ?? 0
        let title = page["title"] as? String ?? poiName
        let extract = page["extract"] as? String ?? ""
        let fullURL = page["fullurl"] as? String

        // Extract just the summary (first paragraph) from full extract
        let summary = extractFirstParagraph(from: extract)

        print("📚 Retrieved Wikipedia article for \(poiName): \(title)")

        return WikipediaArticle(
            pageId: pageId,
            title: title,
            summary: summary,
            fullContent: extract,
            url: fullURL
        )
    }

    private nonisolated func extractFirstParagraph(from text: String) -> String {
        // Split by double newlines to get paragraphs
        let paragraphs = text.components(separatedBy: "\n\n")
        return paragraphs.first?.trimmingCharacters(in: .whitespacesAndNewlines) ?? text
    }

    /// Fetches historical events that occurred at this location
    public func fetchHistoricalEvents(for poi: POI) async throws -> [String] {
        guard let article = try await fetchArticle(for: poi) else {
            return []
        }

        // Extract sentences containing year patterns (e.g., "in 1776", "during 1920s")
        let yearPattern = #"(in|during|since|from)\s+\d{4}"#
        guard let regex = try? NSRegularExpression(pattern: yearPattern, options: .caseInsensitive) else {
            return []
        }

        let text = article.fullContent
        let range = NSRange(text.startIndex..<text.endIndex, in: text)
        let matches = regex.matches(in: text, range: range)

        var events: [String] = []
        for match in matches.prefix(5) { // Limit to 5 events
            // Get the sentence containing the match
            if let sentenceRange = getSentenceRange(containing: match.range, in: text) {
                let sentence = String(text[sentenceRange])
                events.append(sentence.trimmingCharacters(in: .whitespacesAndNewlines))
            }
        }

        return events
    }

    private nonisolated func getSentenceRange(containing range: NSRange, in text: String) -> Range<String.Index>? {
        guard let swiftRange = Range(range, in: text) else { return nil }

        let matchLocation = swiftRange.lowerBound

        // Find sentence boundaries
        var start = matchLocation
        while start > text.startIndex {
            let char = text[text.index(before: start)]
            if char == "." || char == "!" || char == "?" {
                break
            }
            start = text.index(before: start)
        }

        var end = matchLocation
        while end < text.endIndex {
            let char = text[end]
            if char == "." || char == "!" || char == "?" {
                end = text.index(after: end)
                break
            }
            end = text.index(after: end)
        }

        return start..<end
    }
}

/// Wikipedia article content
public struct WikipediaArticle: Sendable {
    public let pageId: Int
    public let title: String
    public let summary: String          // First paragraph only
    public let fullContent: String      // Complete article text
    public let url: String?

    public var previewText: String {
        // Return first 500 characters for preview
        let preview = String(summary.prefix(500))
        return summary.count > 500 ? preview + "..." : preview
    }
}

/// Errors that can occur during Wikipedia API calls
public enum WikipediaServiceError: Error, LocalizedError {
    case invalidURL
    case invalidResponse
    case httpError(statusCode: Int)
    case parsingError

    public var errorDescription: String? {
        switch self {
        case .invalidURL:
            return "Invalid URL for Wikipedia API"
        case .invalidResponse:
            return "Invalid response from Wikipedia API"
        case .httpError(let statusCode):
            return "Wikipedia API HTTP error: \(statusCode)"
        case .parsingError:
            return "Failed to parse Wikipedia API data"
        }
    }
}
