import Foundation
import AIRoadTripToursCore

/// Service for fetching weather and climate data from OpenWeatherMap (FREE - 1,000 calls/day)
@available(iOS 17.0, macOS 14.0, *)
public actor OpenWeatherMapService {

    private let urlSession: URLSession
    private let apiKey: String
    private let baseURL = "https://api.openweathermap.org/data/2.5"

    public init(urlSession: URLSession = .shared, apiKey: String = ServiceConfiguration.openWeatherMapAPIKey) {
        self.urlSession = urlSession
        self.apiKey = apiKey
    }

    /// Fetches current weather for a POI location
    /// - Parameter poi: The point of interest
    /// - Returns: Current weather data
    public func fetchCurrentWeather(for poi: POI) async throws -> WeatherData? {
        guard ServiceConfiguration.isOpenWeatherMapConfigured else {
            print("⚠️ OpenWeatherMap API key not configured")
            return nil
        }

        let urlString = """
        \(baseURL)/weather?\
        lat=\(poi.location.latitude)&\
        lon=\(poi.location.longitude)&\
        appid=\(apiKey)&\
        units=imperial
        """

        guard let url = URL(string: urlString) else {
            throw WeatherServiceError.invalidURL
        }

        let (data, response) = try await urlSession.data(from: url)

        guard let httpResponse = response as? HTTPURLResponse else {
            throw WeatherServiceError.invalidResponse
        }

        guard (200...299).contains(httpResponse.statusCode) else {
            throw WeatherServiceError.httpError(statusCode: httpResponse.statusCode)
        }

        return try parseWeatherData(data, poiName: poi.name)
    }

    /// Fetches 5-day forecast for trip planning
    /// - Parameter poi: The point of interest
    /// - Returns: Array of forecast data
    public func fetchForecast(for poi: POI) async throws -> [WeatherData] {
        guard ServiceConfiguration.isOpenWeatherMapConfigured else {
            print("⚠️ OpenWeatherMap API key not configured")
            return []
        }

        let urlString = """
        \(baseURL)/forecast?\
        lat=\(poi.location.latitude)&\
        lon=\(poi.location.longitude)&\
        appid=\(apiKey)&\
        units=imperial
        """

        guard let url = URL(string: urlString) else {
            throw WeatherServiceError.invalidURL
        }

        let (data, response) = try await urlSession.data(from: url)

        guard let httpResponse = response as? HTTPURLResponse else {
            throw WeatherServiceError.invalidResponse
        }

        guard (200...299).contains(httpResponse.statusCode) else {
            throw WeatherServiceError.httpError(statusCode: httpResponse.statusCode)
        }

        return try parseForecastData(data)
    }

    // MARK: - Parsing

    private nonisolated func parseWeatherData(_ data: Data, poiName: String) throws -> WeatherData? {
        guard let json = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            return nil
        }

        guard let main = json["main"] as? [String: Any],
              let weather = json["weather"] as? [[String: Any]],
              let firstWeather = weather.first else {
            return nil
        }

        let temperature = main["temp"] as? Double ?? 0.0
        let feelsLike = main["feels_like"] as? Double ?? 0.0
        let humidity = main["humidity"] as? Int ?? 0
        let description = firstWeather["description"] as? String ?? "Unknown"
        let icon = firstWeather["icon"] as? String

        let wind = json["wind"] as? [String: Any]
        let windSpeed = wind?["speed"] as? Double ?? 0.0

        print("🌤️ Retrieved weather for \(poiName): \(Int(temperature))°F, \(description)")

        return WeatherData(
            temperature: temperature,
            feelsLike: feelsLike,
            humidity: humidity,
            description: description.capitalized,
            windSpeed: windSpeed,
            icon: icon
        )
    }

    private nonisolated func parseForecastData(_ data: Data) throws -> [WeatherData] {
        guard let json = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let list = json["list"] as? [[String: Any]] else {
            return []
        }

        var forecasts: [WeatherData] = []

        // Get one forecast per day (every 8th item = 24 hours apart in 3-hour intervals)
        for (index, item) in list.enumerated() where index % 8 == 0 {
            guard let main = item["main"] as? [String: Any],
                  let weather = item["weather"] as? [[String: Any]],
                  let firstWeather = weather.first else {
                continue
            }

            let temperature = main["temp"] as? Double ?? 0.0
            let feelsLike = main["feels_like"] as? Double ?? 0.0
            let humidity = main["humidity"] as? Int ?? 0
            let description = firstWeather["description"] as? String ?? "Unknown"
            let icon = firstWeather["icon"] as? String

            let wind = item["wind"] as? [String: Any]
            let windSpeed = wind?["speed"] as? Double ?? 0.0

            forecasts.append(WeatherData(
                temperature: temperature,
                feelsLike: feelsLike,
                humidity: humidity,
                description: description.capitalized,
                windSpeed: windSpeed,
                icon: icon
            ))
        }

        return Array(forecasts.prefix(5)) // Return up to 5 days
    }

    /// Generates weather narrative for tour narration
    public func generateWeatherNarrative(for poi: POI) async throws -> String? {
        guard let weather = try await fetchCurrentWeather(for: poi) else {
            return nil
        }

        var narrative = "Current weather conditions: "
        narrative += "\(weather.description.lowercased()), "
        narrative += "\(Int(weather.temperature)) degrees Fahrenheit, "
        narrative += "feels like \(Int(weather.feelsLike)) degrees. "

        if weather.humidity > 80 {
            narrative += "It's quite humid at \(weather.humidity) percent. "
        }

        if weather.windSpeed > 15 {
            narrative += "Winds are \(Int(weather.windSpeed)) miles per hour. "
        }

        // Add clothing/preparation suggestions
        if weather.temperature < 40 {
            narrative += "Bundle up, it's cold out there!"
        } else if weather.temperature > 85 {
            narrative += "Stay hydrated in this heat!"
        } else {
            narrative += "Perfect weather for exploring!"
        }

        return narrative
    }
}

/// Weather data structure
public struct WeatherData: Sendable {
    public let temperature: Double      // Fahrenheit
    public let feelsLike: Double        // Fahrenheit
    public let humidity: Int            // Percentage
    public let description: String      // e.g., "Clear sky", "Light rain"
    public let windSpeed: Double        // mph
    public let icon: String?            // OpenWeatherMap icon code

    public var temperatureDisplay: String {
        "\(Int(temperature))°F"
    }

    public var feelsLikeDisplay: String {
        "Feels like \(Int(feelsLike))°F"
    }

    public var windDisplay: String {
        "\(Int(windSpeed)) mph"
    }

    public var humidityDisplay: String {
        "\(humidity)%"
    }
}

/// Errors that can occur during weather API calls
public enum WeatherServiceError: Error, LocalizedError {
    case invalidURL
    case invalidResponse
    case httpError(statusCode: Int)
    case parsingError

    public var errorDescription: String? {
        switch self {
        case .invalidURL:
            return "Invalid URL for OpenWeatherMap API"
        case .invalidResponse:
            return "Invalid response from OpenWeatherMap API"
        case .httpError(let statusCode):
            return "OpenWeatherMap API HTTP error: \(statusCode)"
        case .parsingError:
            return "Failed to parse OpenWeatherMap data"
        }
    }
}
