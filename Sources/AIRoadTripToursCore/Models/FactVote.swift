import Foundation

/// Records a user's vote on a contributed fact.
///
/// Tracks upvotes, downvotes, and flags to prevent duplicate voting.
public struct FactVote: Identifiable, Codable, Hashable, Sendable {
    public let id: UUID
    public let factId: UUID
    public let userId: String
    public let voteType: VoteType
    public let createdAt: Date

    public init(
        id: UUID = UUID(),
        factId: UUID,
        userId: String,
        voteType: VoteType,
        createdAt: Date = Date()
    ) {
        self.id = id
        self.factId = factId
        self.userId = userId
        self.voteType = voteType
        self.createdAt = createdAt
    }
}

/// Type of vote a user can make on a fact.
public enum VoteType: String, Codable, Sendable {
    case upvote = "upvote"
    case downvote = "downvote"
    case flagInaccurate = "flag_inaccurate"
    case flagSpam = "flag_spam"

    public var displayName: String {
        switch self {
        case .upvote: return "Upvote"
        case .downvote: return "Downvote"
        case .flagInaccurate: return "Flag as Inaccurate"
        case .flagSpam: return "Flag as Spam"
        }
    }

    public var icon: String {
        switch self {
        case .upvote: return "hand.thumbsup.fill"
        case .downvote: return "hand.thumbsdown.fill"
        case .flagInaccurate: return "exclamationmark.triangle.fill"
        case .flagSpam: return "flag.fill"
        }
    }
}
