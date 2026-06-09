import Foundation

/// Represents a photo submitted by a user for a point of interest.
public struct UserPhoto: Identifiable, Codable, Sendable {
    public let id: UUID
    public let userId: UUID
    public let poiId: UUID
    public let localFilePath: String
    public let caption: String?
    public let uploadedAt: Date
    public var isApproved: Bool
    public var approvedAt: Date?
    public var moderationNotes: String?
    public var tokensAwarded: Bool

    public init(
        id: UUID = UUID(),
        userId: UUID,
        poiId: UUID,
        localFilePath: String,
        caption: String? = nil,
        uploadedAt: Date = Date(),
        isApproved: Bool = false,
        approvedAt: Date? = nil,
        moderationNotes: String? = nil,
        tokensAwarded: Bool = false
    ) {
        self.id = id
        self.userId = userId
        self.poiId = poiId
        self.localFilePath = localFilePath
        self.caption = caption
        self.uploadedAt = uploadedAt
        self.isApproved = isApproved
        self.approvedAt = approvedAt
        self.moderationNotes = moderationNotes
        self.tokensAwarded = tokensAwarded
    }
}

/// Validation result for user-submitted photos.
public enum PhotoValidationResult {
    case valid
    case containsPeople
    case poorQuality
    case invalidFormat
    case tooSmall
    case notOriginal

    public var message: String {
        switch self {
        case .valid:
            return "Photo meets all guidelines"
        case .containsPeople:
            return "Photo appears to contain people. Only photos of the place itself are allowed."
        case .poorQuality:
            return "Photo quality is too low. Please use a clearer, better-lit photo."
        case .invalidFormat:
            return "Invalid photo format. Accepted formats: JPEG, PNG, HEIC"
        case .tooSmall:
            return "Photo resolution is too small. Minimum: 1024x768 pixels"
        case .notOriginal:
            return "Photo appears to be a stock photo or downloaded image"
        }
    }
}
