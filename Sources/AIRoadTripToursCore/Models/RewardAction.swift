import Foundation

/// Types of actions users can perform to earn tokens.
public enum RewardActionType: String, Codable, Sendable, CaseIterable {
    case photoUpload = "photo_upload"
    case placeReview = "place_review"
    case narrationSuggestion = "narration_suggestion"
    case tourCreation = "tour_creation"
    case tourReview = "tour_review"
    case welcomeBonus = "welcome_bonus"

    /// Token value awarded for completing this action.
    public var tokenValue: Int {
        switch self {
        case .photoUpload: return 1
        case .placeReview: return 2
        case .narrationSuggestion: return 2
        case .tourCreation: return 5
        case .tourReview: return 1
        case .welcomeBonus: return 100
        }
    }

    /// Human-readable description of the action.
    public var description: String {
        switch self {
        case .photoUpload:
            return "Add a photo of a place"
        case .placeReview:
            return "Leave a review of a place"
        case .narrationSuggestion:
            return "Make a tour narration suggestion"
        case .tourCreation:
            return "Create and share a tour"
        case .tourReview:
            return "Receive a 5-star review on your shared tour"
        case .welcomeBonus:
            return "Welcome bonus for new users"
        }
    }

    /// Guidelines for completing this action.
    public var guidelines: [String] {
        switch self {
        case .photoUpload:
            return [
                "Photos must show only the place, no people",
                "Photos should be clear and well-lit",
                "Photos must be taken by you (no stock photos)",
                "Photos must be relevant to the location"
            ]
        case .placeReview:
            return [
                "Reviews must be honest and helpful",
                "Reviews should be at least 50 characters",
                "Reviews should focus on the experience at the place",
                "No inappropriate language"
            ]
        case .narrationSuggestion:
            return [
                "Suggestions must include specific location details",
                "Include a photo for AI verification",
                "Describe what makes this spot special",
                "Examples: 'Best picnic table is down by the river under the tree'"
            ]
        case .tourCreation:
            return [
                "Tours must include at least 3 points of interest",
                "Provide meaningful descriptions for each POI",
                "Tours must be publicly shareable",
                "Tours should follow a logical route"
            ]
        case .tourReview:
            return [
                "Reviews must be 5 stars to earn tokens",
                "You earn 1 token per 5-star review received",
                "Focus on creating quality tours to earn more reviews"
            ]
        case .welcomeBonus:
            return [
                "Awarded automatically when you download the app",
                "100 tokens to get you started"
            ]
        }
    }
}

/// Represents a single reward transaction in the user's history.
public struct RewardTransaction: Identifiable, Codable, Sendable {
    public let id: UUID
    public let userId: UUID
    public let actionType: RewardActionType
    public let tokensAwarded: Int
    public let timestamp: Date
    public let relatedId: UUID? // POI, Tour, or Photo ID
    public let description: String

    public init(
        id: UUID = UUID(),
        userId: UUID,
        actionType: RewardActionType,
        tokensAwarded: Int,
        timestamp: Date = Date(),
        relatedId: UUID? = nil,
        description: String
    ) {
        self.id = id
        self.userId = userId
        self.actionType = actionType
        self.tokensAwarded = tokensAwarded
        self.timestamp = timestamp
        self.relatedId = relatedId
        self.description = description
    }
}

/// Photo guidelines for user-submitted photos.
public struct PhotoGuidelines: Sendable {
    public static let requirements: [String] = [
        "No people in photos - only the place itself",
        "Photos must be clear and well-lit",
        "Photos must be original (taken by you)",
        "Photos should show the place from a recognizable angle",
        "Minimum resolution: 1024x768 pixels",
        "Accepted formats: JPEG, PNG, HEIC"
    ]

    public static let examples: [String] = [
        "✓ Wide shot of a landmark or monument",
        "✓ Scenic view of a natural feature",
        "✓ Architectural details of a building",
        "✗ Selfies or group photos",
        "✗ Photos with people visible",
        "✗ Stock photos or downloaded images"
    ]
}

/// Tour cost calculator based on distance and complexity.
public struct TourCostCalculator: Sendable {
    /// Base token cost per mile of tour distance.
    /// Formula: AI cost x 4 (to cover hosting and operations)
    /// 100 tokens = $10 USD
    /// Seattle to Portland (175 mi) ≈ 21 tokens ≈ $2.10
    /// Seattle to San Francisco (800 mi) ≈ 96 tokens ≈ $9.60
    private static let tokensPerMile: Double = 0.12

    /// Calculates the token cost for creating a tour.
    ///
    /// - Parameters:
    ///   - distanceMiles: Total distance of the tour in miles
    ///   - poiCount: Number of POIs in the tour
    /// - Returns: Token cost rounded to nearest integer
    public static func calculateTourCost(distanceMiles: Double, poiCount: Int) -> Int {
        let baseCost = distanceMiles * tokensPerMile
        return Int(baseCost.rounded())
    }

    /// Estimates the USD cost for a tour based on token cost.
    ///
    /// - Parameter tokenCost: Number of tokens required
    /// - Returns: Approximate USD cost
    public static func estimateUSDCost(tokenCost: Int) -> Double {
        return Double(tokenCost) * 0.10 // 100 tokens = $10
    }
}
