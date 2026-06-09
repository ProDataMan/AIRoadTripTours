import Foundation

/// Defines the contract for a user profile.
public protocol UserProfile: Identifiable, Codable, Sendable {
    /// Unique identifier for the user.
    var id: UUID { get }

    /// User's email address.
    var email: String { get }

    /// User's display name.
    var displayName: String { get }

    /// User's selected interests for tour personalization.
    var interests: Set<UserInterest> { get set }

    /// User's registered vehicles.
    var vehicles: [EVProfile] { get set }

    /// Currently active vehicle for trip planning.
    var activeVehicleId: UUID? { get set }

    /// Account creation timestamp.
    var createdAt: Date { get }

    /// Last profile update timestamp.
    var updatedAt: Date { get set }

    /// Trial expiration date (90 days from creation).
    var trialExpiresAt: Date { get }

    /// Whether the user has an active subscription.
    var hasActiveSubscription: Bool { get }

    /// User's token balance for rewards program.
    var tokenBalance: Int { get set }

    /// Total tokens earned by the user across all time.
    var totalTokensEarned: Int { get set }

    /// Total tokens spent by the user across all time.
    var totalTokensSpent: Int { get set }
}

/// Concrete implementation of a user profile.
public struct User: UserProfile {
    public let id: UUID
    public let email: String
    public var displayName: String
    public var interests: Set<UserInterest>
    public var vehicles: [EVProfile]
    public var activeVehicleId: UUID?
    public let createdAt: Date
    public var updatedAt: Date
    public let trialExpiresAt: Date
    public var hasActiveSubscription: Bool
    public var tokenBalance: Int
    public var totalTokensEarned: Int
    public var totalTokensSpent: Int

    public init(
        id: UUID = UUID(),
        email: String,
        displayName: String,
        interests: Set<UserInterest> = [],
        vehicles: [EVProfile] = [],
        activeVehicleId: UUID? = nil,
        createdAt: Date = Date(),
        updatedAt: Date = Date(),
        hasActiveSubscription: Bool = false,
        tokenBalance: Int = 100,
        totalTokensEarned: Int = 100,
        totalTokensSpent: Int = 0
    ) {
        self.id = id
        self.email = email
        self.displayName = displayName
        self.interests = interests
        self.vehicles = vehicles
        self.activeVehicleId = activeVehicleId
        self.createdAt = createdAt
        self.updatedAt = updatedAt
        self.trialExpiresAt = Calendar.current.date(byAdding: .day, value: 90, to: createdAt) ?? createdAt
        self.hasActiveSubscription = hasActiveSubscription
        self.tokenBalance = tokenBalance
        self.totalTokensEarned = totalTokensEarned
        self.totalTokensSpent = totalTokensSpent
    }

    /// Returns the currently active vehicle, if set.
    public var activeVehicle: EVProfile? {
        guard let activeVehicleId else { return nil }
        return vehicles.first { $0.id == activeVehicleId }
    }

    /// Checks if the user's trial period is still active.
    public var isTrialActive: Bool {
        Date() < trialExpiresAt
    }

    /// Checks if the user has premium access (trial or subscription).
    public var hasPremiumAccess: Bool {
        isTrialActive || hasActiveSubscription
    }

    /// Awards tokens to the user for completing a reward action.
    public mutating func awardTokens(_ amount: Int, reason: String) {
        tokenBalance += amount
        totalTokensEarned += amount
        updatedAt = Date()
    }

    /// Spends tokens from the user's balance.
    public mutating func spendTokens(_ amount: Int) throws {
        guard tokenBalance >= amount else {
            throw TokenError.insufficientBalance(required: amount, available: tokenBalance)
        }
        tokenBalance -= amount
        totalTokensSpent += amount
        updatedAt = Date()
    }
}

/// Errors related to token operations.
public enum TokenError: Error, LocalizedError {
    case insufficientBalance(required: Int, available: Int)

    public var errorDescription: String? {
        switch self {
        case .insufficientBalance(let required, let available):
            return "Insufficient token balance. Required: \(required), Available: \(available)"
        }
    }
}
