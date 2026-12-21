import Foundation

// Rules for community details, XP and place matching. Pure Swift with no Vapor dependency.
// Design: docs/features/COMMUNITY_DETAILS.md. Keep `PlaceName.normalize` in step with
// `POIKey.normalize` in the iOS package (Sources/AIRoadTripToursCore/DriveBy/DriveByTourPlanner.swift).

public enum PlaceName {
    /// Two records are the same place when names normalize equal and they are within this distance.
    public static let matchRadiusMeters: Double = 750

    /// Lowercases, strips accents, punctuation and a leading "the".
    public static func normalize(_ name: String) -> String {
        let folded = name.folding(options: [.caseInsensitive, .diacriticInsensitive], locale: Locale(identifier: "en_US"))
        let scalars = folded.unicodeScalars.map { CharacterSet.alphanumerics.contains($0) ? Character($0) : " " }
        var words = String(scalars).split(separator: " ").map(String.init)
        if words.first == "the", words.count > 1 { words.removeFirst() }
        return words.joined(separator: " ")
    }

    /// Great-circle distance in meters.
    public static func distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double) -> Double {
        let p1 = lat1 * .pi / 180
        let p2 = lat2 * .pi / 180
        let dLat = p2 - p1
        let dLon = (lon2 - lon1) * .pi / 180
        let h = sin(dLat / 2) * sin(dLat / 2) + cos(p1) * cos(p2) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * 6_371_008.8 * asin(min(1, h.squareRoot()))
    }
}

public enum DetailStatus: String, Codable, Sendable, CaseIterable {
    /// Collecting community reviews.
    case inReview = "in_review"
    /// Reviews passed; waiting for moderator verification.
    case awaitingVerification = "awaiting_verification"
    /// Verified; eligible for narration.
    case approved
    case rejected
    /// Was approved, taken out of narration after listener reports; needs re-review.
    case paused
}

public enum DetailKind: String, Codable, Sendable {
    /// A tidbit spoken after the story.
    case detail
    /// A proposed fix to the story itself.
    case correction
}

public enum UserRole: String, Codable, Sendable, Comparable {
    case member, moderator, seniorModerator = "senior_moderator", admin

    private var rank: Int {
        switch self {
        case .member: return 0
        case .moderator: return 1
        case .seniorModerator: return 2
        case .admin: return 3
        }
    }

    public static func < (lhs: UserRole, rhs: UserRole) -> Bool { lhs.rank < rhs.rank }
}

/// One review, as the rules engine sees it.
public struct ReviewInput: Sendable, Equatable {
    public var accuracy: Int
    public var usefulness: Int
    public var writing: Int
    public var interest: Int?
    public var unsafe: Bool
    public var outdated: Bool
    public var duplicate: Bool
    public var visited: Bool
    public var reviewerRole: UserRole
    /// Reviewer account age in days (new accounts count less).
    public var reviewerAccountAgeDays: Int

    public init(
        accuracy: Int, usefulness: Int, writing: Int, interest: Int? = nil,
        unsafe: Bool = false, outdated: Bool = false, duplicate: Bool = false, visited: Bool = false,
        reviewerRole: UserRole = .member, reviewerAccountAgeDays: Int = 30
    ) {
        self.accuracy = accuracy
        self.usefulness = usefulness
        self.writing = writing
        self.interest = interest
        self.unsafe = unsafe
        self.outdated = outdated
        self.duplicate = duplicate
        self.visited = visited
        self.reviewerRole = reviewerRole
        self.reviewerAccountAgeDays = reviewerAccountAgeDays
    }

    /// A "thumbs up": accurate and useful, with no blocking flag.
    public var isPositive: Bool {
        accuracy >= 4 && usefulness >= 3 && !unsafe && !duplicate
    }

    /// Reputation weight of this review.
    public var weight: Double {
        var weight = reviewerRole >= .moderator ? 2.0 : 1.0
        if visited { weight += 0.5 }
        if reviewerAccountAgeDays < 14 { weight *= 0.5 }
        return weight
    }
}

public struct VerificationInput: Sendable, Equatable {
    public var approved: Bool
    public init(approved: Bool) { self.approved = approved }
}

/// Aggregated review numbers stored on a detail.
public struct ReviewSummary: Sendable, Equatable {
    public var count: Int
    public var accuracy: Double
    public var usefulness: Double
    public var writing: Double
    public var interest: Double?
    public var positiveShare: Double
    public var unsafeFlags: Int
    public var outdatedFlags: Int
    public var duplicateFlags: Int

    public init(
        count: Int, accuracy: Double, usefulness: Double, writing: Double, interest: Double?,
        positiveShare: Double, unsafeFlags: Int, outdatedFlags: Int, duplicateFlags: Int
    ) {
        self.count = count
        self.accuracy = accuracy
        self.usefulness = usefulness
        self.writing = writing
        self.interest = interest
        self.positiveShare = positiveShare
        self.unsafeFlags = unsafeFlags
        self.outdatedFlags = outdatedFlags
        self.duplicateFlags = duplicateFlags
    }

    public static let empty = ReviewSummary(
        count: 0, accuracy: 0, usefulness: 0, writing: 0, interest: nil,
        positiveShare: 0, unsafeFlags: 0, outdatedFlags: 0, duplicateFlags: 0
    )
}

public enum CommunityRules {
    // Thresholds from docs/features/COMMUNITY_DETAILS.md (initial values, tune with data).
    public static let minimumReviews = 5
    /// With this many reviews and still below the bar, the detail is rejected.
    public static let rejectAfterReviews = 8
    public static let minimumAccuracy = 4.0
    public static let minimumUsefulness = 4.0
    public static let minimumWriting = 3.5
    public static let minimumPositiveShare = 0.8
    public static let unsafeFlagsToReject = 2
    public static let reportsToPause = 3
    public static let maximumSpokenDetails = 2

    /// Moderator approvals needed: corrections and history claims need two.
    public static func requiredVerifications(kind: DetailKind, isHistoryClaim: Bool) -> Int {
        kind == .correction || isHistoryClaim ? 2 : 1
    }

    public static func summarize(_ reviews: [ReviewInput]) -> ReviewSummary {
        guard !reviews.isEmpty else { return .empty }
        let totalWeight = reviews.reduce(0) { $0 + $1.weight }
        func weighted(_ value: (ReviewInput) -> Double) -> Double {
            reviews.reduce(0) { $0 + value($1) * $1.weight } / totalWeight
        }
        let interestReviews = reviews.filter { $0.interest != nil }
        let interest: Double? = interestReviews.isEmpty
            ? nil
            : Double(interestReviews.reduce(0) { $0 + ($1.interest ?? 0) }) / Double(interestReviews.count)
        let positiveWeight = reviews.filter(\.isPositive).reduce(0) { $0 + $1.weight }
        return ReviewSummary(
            count: reviews.count,
            accuracy: weighted { Double($0.accuracy) },
            usefulness: weighted { Double($0.usefulness) },
            writing: weighted { Double($0.writing) },
            interest: interest,
            positiveShare: positiveWeight / totalWeight,
            unsafeFlags: reviews.filter(\.unsafe).count,
            outdatedFlags: reviews.filter(\.outdated).count,
            duplicateFlags: reviews.filter(\.duplicate).count
        )
    }

    public static func passesCommunityBar(_ summary: ReviewSummary) -> Bool {
        summary.count >= minimumReviews
            && summary.accuracy >= minimumAccuracy
            && summary.usefulness >= minimumUsefulness
            && summary.writing >= minimumWriting
            && summary.positiveShare >= minimumPositiveShare
            && summary.unsafeFlags == 0
    }

    /// The status a detail should have now.
    public static func status(
        current: DetailStatus,
        summary: ReviewSummary,
        verifications: [VerificationInput],
        requiredVerifications: Int,
        listenerReports: Int
    ) -> DetailStatus {
        if current == .rejected { return .rejected }
        if summary.unsafeFlags >= unsafeFlagsToReject { return .rejected }
        if verifications.contains(where: { !$0.approved }) { return .rejected }

        if current == .approved || current == .paused {
            return listenerReports >= reportsToPause ? .paused : .approved
        }

        guard passesCommunityBar(summary) else {
            return summary.count >= rejectAfterReviews ? .rejected : .inReview
        }

        let approvals = verifications.filter(\.approved).count
        return approvals >= requiredVerifications ? .approved : .awaitingVerification
    }

    /// Ranking score for choosing which approved details are spoken.
    public static func narrationScore(_ summary: ReviewSummary) -> Double {
        summary.accuracy + summary.usefulness + (summary.interest ?? 3) * 0.5 + summary.writing * 0.25
            - Double(summary.outdatedFlags)
    }
}

/// XP amounts from docs/features/COMMUNITY_DETAILS.md.
public enum XPAction: String, Codable, Sendable, CaseIterable {
    case detailSubmitted = "detail_submitted"
    case detailApproved = "detail_approved"
    case detailFirstNarrated = "detail_first_narrated"
    case detailPlays = "detail_plays_100"
    case correctionAccepted = "correction_accepted"
    case photoApproved = "photo_approved"
    case videoApproved = "video_approved"
    case review = "review"
    case reviewConsensusBonus = "review_consensus_bonus"
    case moderatorVerification = "moderator_verification"
    case moderatorVerificationWithSource = "moderator_verification_with_source"
    case moderatorAuditPassed = "moderator_audit_passed"
    case reversal = "reversal"

    public var points: Int {
        switch self {
        case .detailSubmitted: return 2
        case .detailApproved: return 20
        case .detailFirstNarrated: return 10
        case .detailPlays: return 1
        case .correctionAccepted: return 25
        case .photoApproved: return 5
        case .videoApproved: return 10
        case .review: return 2
        case .reviewConsensusBonus: return 1
        case .moderatorVerification: return 5
        case .moderatorVerificationWithSource: return 10
        case .moderatorAuditPassed: return 15
        case .reversal: return 0 // the amount is the negative of what is being reversed
        }
    }

    /// Daily cap for actions that could be farmed.
    public var dailyCap: Int? {
        switch self {
        case .review: return 40
        case .detailSubmitted: return 20
        default: return nil
        }
    }
}

public enum XPLevel: String, Codable, Sendable, CaseIterable {
    case explorer, navigator, localGuide = "local_guide", trustedReviewer = "trusted_reviewer"

    public static func level(forXP xp: Int) -> XPLevel {
        switch xp {
        case ..<100: return .explorer
        case ..<500: return .navigator
        case ..<1_500: return .localGuide
        default: return .trustedReviewer
        }
    }
}
