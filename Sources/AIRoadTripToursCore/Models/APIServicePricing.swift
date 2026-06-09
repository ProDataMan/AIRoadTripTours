import Foundation

/// Comprehensive pricing for all API services used in the app.
///
/// Based on Google Maps Platform and xAI pricing as of 2025.
/// All prices in USD.
public enum APIServicePricing {

    /// Google Maps Platform pricing.
    /// https://developers.google.com/maps/billing-and-pricing/pricing
    public enum GoogleMaps {
        // Places API
        public static let placeSearchPerRequest: Double = 0.032 // $32 per 1000 requests
        public static let placeDetailsBasicPerRequest: Double = 0.017 // $17 per 1000
        public static let placeDetailsContactPerRequest: Double = 0.003 // $3 per 1000
        public static let placeDetailsAtmospherePerRequest: Double = 0.005 // $5 per 1000
        public static let placePhotoPerRequest: Double = 0.007 // $7 per 1000

        // Geocoding API
        public static let geocodingPerRequest: Double = 0.005 // $5 per 1000
        public static let reverseGeocodingPerRequest: Double = 0.005 // $5 per 1000

        // Directions API
        public static let directionsPerRequest: Double = 0.005 // $5 per 1000
        public static let directionsAdvancedPerRequest: Double = 0.010 // $10 per 1000 (with waypoints)

        // Distance Matrix API
        public static let distanceMatrixPerElement: Double = 0.005 // $5 per 1000 elements

        // Maps SDK
        public static let dynamicMapsPerLoad: Double = 0.007 // $7 per 1000 loads
        public static let staticMapsPerRequest: Double = 0.002 // $2 per 1000
    }

    /// xAI API pricing (Grok models).
    /// Prices per 1 million tokens.
    public enum XAI {
        public static let grokBetaInput: Double = 5.00 // $5 per 1M input tokens
        public static let grokBetaOutput: Double = 15.00 // $15 per 1M output tokens

        public static let grok2LatestInput: Double = 5.00
        public static let grok2LatestOutput: Double = 15.00

        public static let grok21212Input: Double = 2.00 // Cheaper model
        public static let grok21212Output: Double = 10.00
    }

    /// Text-to-Speech pricing (if using cloud TTS).
    /// Using Google Cloud TTS as reference.
    public enum TextToSpeech {
        public static let standardVoicesPerChar: Double = 0.000004 // $4 per 1M characters
        public static let wavenetVoicesPerChar: Double = 0.000016 // $16 per 1M characters
        public static let neural2VoicesPerChar: Double = 0.000016 // $16 per 1M characters

        // Local device TTS is free but quality varies
        public static let localTTSCost: Double = 0.0
    }

    /// Storage costs (if using cloud storage for audio files).
    public enum Storage {
        public static let cloudStoragePerGBMonth: Double = 0.020 // $0.02 per GB/month
        public static let networkEgressPerGB: Double = 0.12 // $0.12 per GB
    }
}

/// Types of API services that incur costs.
public enum APIService: String, Codable, CaseIterable, Sendable {
    case placesAPI = "Google Places API"
    case geocodingAPI = "Google Geocoding API"
    case directionsAPI = "Google Directions API"
    case mapsSDK = "Google Maps SDK"
    case xaiAPI = "xAI Grok API"
    case textToSpeech = "Text-to-Speech"
    case cloudStorage = "Cloud Storage"

    public var displayName: String { rawValue }
}

/// Cost tracking for a single API call or operation.
public struct APICallCost: Codable, Hashable, Sendable {
    public let service: APIService
    public let operation: String // e.g., "place_search", "geocoding", "ai_generation"
    public let cost: Double // in USD
    public let timestamp: Date
    public let metadata: [String: String] // Additional info (POI name, model used, etc.)

    public init(
        service: APIService,
        operation: String,
        cost: Double,
        timestamp: Date = Date(),
        metadata: [String: String] = [:]
    ) {
        self.service = service
        self.operation = operation
        self.cost = cost
        self.timestamp = timestamp
        self.metadata = metadata
    }
}

/// Aggregated cost summary for analytics.
public struct CostSummary: Codable, Sendable {
    public let totalCost: Double
    public let placesApiCost: Double
    public let geocodingCost: Double
    public let directionsCost: Double
    public let mapsCost: Double
    public let aiCost: Double
    public let ttsCost: Double
    public let storageCost: Double
    public let periodStart: Date
    public let periodEnd: Date

    public init(
        totalCost: Double,
        placesApiCost: Double,
        geocodingCost: Double,
        directionsCost: Double,
        mapsCost: Double,
        aiCost: Double,
        ttsCost: Double,
        storageCost: Double,
        periodStart: Date,
        periodEnd: Date
    ) {
        self.totalCost = totalCost
        self.placesApiCost = placesApiCost
        self.geocodingCost = geocodingCost
        self.directionsCost = directionsCost
        self.mapsCost = mapsCost
        self.aiCost = aiCost
        self.ttsCost = ttsCost
        self.storageCost = storageCost
        self.periodStart = periodStart
        self.periodEnd = periodEnd
    }

    public var costByService: [APIService: Double] {
        [
            .placesAPI: placesApiCost,
            .geocodingAPI: geocodingCost,
            .directionsAPI: directionsCost,
            .mapsSDK: mapsCost,
            .xaiAPI: aiCost,
            .textToSpeech: ttsCost,
            .cloudStorage: storageCost
        ]
    }
}
