import Foundation
import AIRoadTripToursCore

/// Service for fetching recent news about locations from News API (FREE - 100 calls/day)
@available(iOS 17.0, macOS 14.0, *)
public actor NewsService {

    private let urlSession: URLSession
    private let apiKey: String
    private let baseURL = "https://newsapi.org/v2"

    public init(urlSession: URLSession = .shared, apiKey: String = ServiceConfiguration.newsAPIKey) {
        self.urlSession = urlSession
        self.apiKey = apiKey
    }

    /// Fetches recent news articles about a POI location
    /// - Parameters:
    ///   - poi: The point of interest
    ///   - limit: Maximum number of articles to return
    /// - Returns: Array of news articles
    public func fetchNews(for poi: POI, limit: Int = 5) async throws -> [NewsArticle] {
        guard ServiceConfiguration.isNewsAPIConfigured else {
            print("⚠️ News API key not configured")
            return []
        }

        // Build search query from POI name and location
        let query = "\(poi.name) OR \"\(poi.name)\""
        let encodedQuery = query.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? query

        // Search for articles from the last 30 days
        let fromDate = Calendar.current.date(byAdding: .day, value: -30, to: Date()) ?? Date()
        let dateFormatter = DateFormatter()
        dateFormatter.dateFormat = "yyyy-MM-dd"
        let fromDateString = dateFormatter.string(from: fromDate)

        let urlString = """
        \(baseURL)/everything?\
        q=\(encodedQuery)&\
        from=\(fromDateString)&\
        sortBy=relevancy&\
        pageSize=\(limit)&\
        apiKey=\(apiKey)
        """

        guard let url = URL(string: urlString) else {
            throw NewsServiceError.invalidURL
        }

        let (data, response) = try await urlSession.data(from: url)

        guard let httpResponse = response as? HTTPURLResponse else {
            throw NewsServiceError.invalidResponse
        }

        guard (200...299).contains(httpResponse.statusCode) else {
            throw NewsServiceError.httpError(statusCode: httpResponse.statusCode)
        }

        return try parseNewsArticles(data, poiName: poi.name)
    }

    /// Fetches top headlines for a general location (city/state)
    /// - Parameters:
    ///   - location: Location name (e.g., "San Francisco", "California")
    ///   - limit: Maximum number of articles
    /// - Returns: Array of news articles
    public func fetchTopHeadlines(for location: String, limit: Int = 5) async throws -> [NewsArticle] {
        guard ServiceConfiguration.isNewsAPIConfigured else {
            print("⚠️ News API key not configured")
            return []
        }

        let encodedQuery = location.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? location

        let urlString = """
        \(baseURL)/top-headlines?\
        q=\(encodedQuery)&\
        country=us&\
        pageSize=\(limit)&\
        apiKey=\(apiKey)
        """

        guard let url = URL(string: urlString) else {
            throw NewsServiceError.invalidURL
        }

        let (data, response) = try await urlSession.data(from: url)

        guard let httpResponse = response as? HTTPURLResponse else {
            throw NewsServiceError.invalidResponse
        }

        guard (200...299).contains(httpResponse.statusCode) else {
            throw NewsServiceError.httpError(statusCode: httpResponse.statusCode)
        }

        return try parseNewsArticles(data, poiName: location)
    }

    // MARK: - Parsing

    private nonisolated func parseNewsArticles(_ data: Data, poiName: String) throws -> [NewsArticle] {
        guard let json = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let articles = json["articles"] as? [[String: Any]] else {
            return []
        }

        var newsArticles: [NewsArticle] = []

        for article in articles {
            guard let title = article["title"] as? String,
                  let url = article["url"] as? String else {
                continue
            }

            let description = article["description"] as? String
            let publishedAt = article["publishedAt"] as? String
            let source = (article["source"] as? [String: Any])?["name"] as? String
            let author = article["author"] as? String
            let imageURL = article["urlToImage"] as? String

            newsArticles.append(NewsArticle(
                title: title,
                description: description,
                url: url,
                publishedAt: publishedAt,
                source: source,
                author: author,
                imageURL: imageURL
            ))
        }

        if !newsArticles.isEmpty {
            print("📰 Retrieved \(newsArticles.count) news articles about \(poiName)")
        }

        return newsArticles
    }

    /// Generates news narrative for tour narration
    public func generateNewsNarrative(for poi: POI) async throws -> String? {
        let articles = try await fetchNews(for: poi, limit: 3)

        guard !articles.isEmpty else {
            return nil
        }

        var narrative = "Recent news about \(poi.name): "

        for (index, article) in articles.enumerated() {
            if index > 0 {
                narrative += " Also, "
            }

            // Add source if available
            if let source = article.source {
                narrative += "\(source) reports: "
            }

            narrative += article.title

            // Add brief description if available and not too long
            if let description = article.description,
               description.count < 200 {
                narrative += ". \(description)"
            }

            if index < articles.count - 1 {
                narrative += "."
            }
        }

        return narrative
    }
}

/// News article data structure
public struct NewsArticle: Sendable {
    public let title: String
    public let description: String?
    public let url: String
    public let publishedAt: String?     // ISO 8601 date string
    public let source: String?          // e.g., "CNN", "The New York Times"
    public let author: String?
    public let imageURL: String?

    public var displayDate: String? {
        guard let publishedAt = publishedAt else { return nil }

        let isoFormatter = ISO8601DateFormatter()
        guard let date = isoFormatter.date(from: publishedAt) else { return publishedAt }

        let displayFormatter = DateFormatter()
        displayFormatter.dateStyle = .medium
        displayFormatter.timeStyle = .none
        return displayFormatter.string(from: date)
    }

    public var shortDescription: String {
        if let desc = description, desc.count <= 150 {
            return desc
        } else if let desc = description {
            return String(desc.prefix(150)) + "..."
        } else {
            return title
        }
    }
}

/// Errors that can occur during News API calls
public enum NewsServiceError: Error, LocalizedError {
    case invalidURL
    case invalidResponse
    case httpError(statusCode: Int)
    case parsingError

    public var errorDescription: String? {
        switch self {
        case .invalidURL:
            return "Invalid URL for News API"
        case .invalidResponse:
            return "Invalid response from News API"
        case .httpError(let statusCode):
            return "News API HTTP error: \(statusCode)"
        case .parsingError:
            return "Failed to parse News API data"
        }
    }
}
