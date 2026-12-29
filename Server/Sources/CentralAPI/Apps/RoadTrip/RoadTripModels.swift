import CentralCore
import Fluent
import Vapor

/// App identifier used in the XP ledger and AI cost records.
let roadTripApp = "roadtrip"

/// The reusable, direction-neutral story of a place, shared by every user.
final class Story: Model, @unchecked Sendable {
    static let schema = "roadtrip_stories"

    @ID(key: .id) var id: UUID?
    @Field(key: "normalized_name") var normalizedName: String
    @Field(key: "name") var name: String
    @Field(key: "latitude") var latitude: Double
    @Field(key: "longitude") var longitude: Double
    @Field(key: "category") var category: String
    @Field(key: "text") var text: String
    /// ai, wikipedia, basic or client
    @Field(key: "source") var source: String
    @OptionalField(key: "model") var model: String?
    @OptionalField(key: "wikipedia_title") var wikipediaTitle: String?
    @Field(key: "version") var version: Int
    @Field(key: "play_count") var playCount: Int
    @Timestamp(key: "created_at", on: .create) var createdAt: Date?
    @Timestamp(key: "updated_at", on: .update) var updatedAt: Date?

    init() {}
}

/// A community detail or a proposed story correction.
final class CommunityDetail: Model, @unchecked Sendable {
    static let schema = "roadtrip_details"

    @ID(key: .id) var id: UUID?
    @Field(key: "normalized_name") var normalizedName: String
    @Field(key: "place_name") var placeName: String
    @Field(key: "latitude") var latitude: Double
    @Field(key: "longitude") var longitude: Double
    @Field(key: "kind") var kind: String
    @Field(key: "text") var text: String
    @OptionalField(key: "source_url") var sourceURL: String?
    @Field(key: "author_id") var authorID: UUID
    @Field(key: "author_name") var authorName: String
    @Field(key: "status") var status: String
    @Field(key: "is_history_claim") var isHistoryClaim: Bool

    // Review summary, recomputed on every review.
    @Field(key: "review_count") var reviewCount: Int
    @Field(key: "avg_accuracy") var avgAccuracy: Double
    @Field(key: "avg_usefulness") var avgUsefulness: Double
    @Field(key: "avg_writing") var avgWriting: Double
    @OptionalField(key: "avg_interest") var avgInterest: Double?
    @Field(key: "positive_share") var positiveShare: Double
    @Field(key: "unsafe_flags") var unsafeFlags: Int
    @Field(key: "outdated_flags") var outdatedFlags: Int
    @Field(key: "duplicate_flags") var duplicateFlags: Int
    @Field(key: "report_count") var reportCount: Int
    @Field(key: "play_count") var playCount: Int
    @Timestamp(key: "created_at", on: .create) var createdAt: Date?
    @Timestamp(key: "updated_at", on: .update) var updatedAt: Date?

    init() {}

    var detailStatus: DetailStatus { DetailStatus(rawValue: status) ?? .inReview }
    var detailKind: DetailKind { DetailKind(rawValue: kind) ?? .detail }

    var summary: ReviewSummary {
        ReviewSummary(
            count: reviewCount, accuracy: avgAccuracy, usefulness: avgUsefulness, writing: avgWriting,
            interest: avgInterest, positiveShare: positiveShare, unsafeFlags: unsafeFlags,
            outdatedFlags: outdatedFlags, duplicateFlags: duplicateFlags
        )
    }

    func apply(_ summary: ReviewSummary) {
        reviewCount = summary.count
        avgAccuracy = summary.accuracy
        avgUsefulness = summary.usefulness
        avgWriting = summary.writing
        avgInterest = summary.interest
        positiveShare = summary.positiveShare
        unsafeFlags = summary.unsafeFlags
        outdatedFlags = summary.outdatedFlags
        duplicateFlags = summary.duplicateFlags
    }
}

final class DetailReview: Model, @unchecked Sendable {
    static let schema = "roadtrip_detail_reviews"

    @ID(key: .id) var id: UUID?
    @Field(key: "detail_id") var detailID: UUID
    @Field(key: "reviewer_id") var reviewerID: UUID
    @Field(key: "accuracy") var accuracy: Int
    @Field(key: "usefulness") var usefulness: Int
    @Field(key: "writing") var writing: Int
    @OptionalField(key: "interest") var interest: Int?
    @Field(key: "unsafe") var unsafe: Bool
    @Field(key: "outdated") var outdated: Bool
    @Field(key: "duplicate") var duplicate: Bool
    @Field(key: "visited") var visited: Bool
    @OptionalField(key: "comment") var comment: String?
    @Timestamp(key: "created_at", on: .create) var createdAt: Date?

    init() {}
}

final class DetailVerification: Model, @unchecked Sendable {
    static let schema = "roadtrip_detail_verifications"

    @ID(key: .id) var id: UUID?
    @Field(key: "detail_id") var detailID: UUID
    @Field(key: "moderator_id") var moderatorID: UUID
    @Field(key: "approved") var approved: Bool
    @Field(key: "source_checked") var sourceChecked: Bool
    @OptionalField(key: "note") var note: String?
    @Timestamp(key: "created_at", on: .create) var createdAt: Date?

    init() {}
}

/// A listener's "that's wrong" report on an approved detail.
final class DetailReport: Model, @unchecked Sendable {
    static let schema = "roadtrip_detail_reports"

    @ID(key: .id) var id: UUID?
    @Field(key: "detail_id") var detailID: UUID
    @Field(key: "user_id") var userID: UUID
    @OptionalField(key: "reason") var reason: String?
    @Timestamp(key: "created_at", on: .create) var createdAt: Date?

    init() {}
}

struct CreateRoadTripTables: AsyncMigration {
    func prepare(on database: Database) async throws {
        try await database.schema(Story.schema)
            .id()
            .field("normalized_name", .string, .required)
            .field("name", .string, .required)
            .field("latitude", .double, .required)
            .field("longitude", .double, .required)
            .field("category", .string, .required)
            .field("text", .string, .required)
            .field("source", .string, .required)
            .field("model", .string)
            .field("wikipedia_title", .string)
            .field("version", .int, .required)
            .field("play_count", .int, .required)
            .field("created_at", .datetime)
            .field("updated_at", .datetime)
            .create()

        try await database.schema(CommunityDetail.schema)
            .id()
            .field("normalized_name", .string, .required)
            .field("place_name", .string, .required)
            .field("latitude", .double, .required)
            .field("longitude", .double, .required)
            .field("kind", .string, .required)
            .field("text", .string, .required)
            .field("source_url", .string)
            .field("author_id", .uuid, .required, .references(User.schema, "id", onDelete: .cascade))
            .field("author_name", .string, .required)
            .field("status", .string, .required)
            .field("is_history_claim", .bool, .required)
            .field("review_count", .int, .required)
            .field("avg_accuracy", .double, .required)
            .field("avg_usefulness", .double, .required)
            .field("avg_writing", .double, .required)
            .field("avg_interest", .double)
            .field("positive_share", .double, .required)
            .field("unsafe_flags", .int, .required)
            .field("outdated_flags", .int, .required)
            .field("duplicate_flags", .int, .required)
            .field("report_count", .int, .required)
            .field("play_count", .int, .required)
            .field("created_at", .datetime)
            .field("updated_at", .datetime)
            .create()

        try await database.schema(DetailReview.schema)
            .id()
            .field("detail_id", .uuid, .required, .references(CommunityDetail.schema, "id", onDelete: .cascade))
            .field("reviewer_id", .uuid, .required, .references(User.schema, "id", onDelete: .cascade))
            .field("accuracy", .int, .required)
            .field("usefulness", .int, .required)
            .field("writing", .int, .required)
            .field("interest", .int)
            .field("unsafe", .bool, .required)
            .field("outdated", .bool, .required)
            .field("duplicate", .bool, .required)
            .field("visited", .bool, .required)
            .field("comment", .string)
            .field("created_at", .datetime)
            .unique(on: "detail_id", "reviewer_id")
            .create()

        try await database.schema(DetailVerification.schema)
            .id()
            .field("detail_id", .uuid, .required, .references(CommunityDetail.schema, "id", onDelete: .cascade))
            .field("moderator_id", .uuid, .required, .references(User.schema, "id", onDelete: .cascade))
            .field("approved", .bool, .required)
            .field("source_checked", .bool, .required)
            .field("note", .string)
            .field("created_at", .datetime)
            .unique(on: "detail_id", "moderator_id")
            .create()

        try await database.schema(DetailReport.schema)
            .id()
            .field("detail_id", .uuid, .required, .references(CommunityDetail.schema, "id", onDelete: .cascade))
            .field("user_id", .uuid, .required, .references(User.schema, "id", onDelete: .cascade))
            .field("reason", .string)
            .field("created_at", .datetime)
            .unique(on: "detail_id", "user_id")
            .create()
    }

    func revert(on database: Database) async throws {
        for schema in [DetailReport.schema, DetailVerification.schema, DetailReview.schema, CommunityDetail.schema, Story.schema] {
            try await database.schema(schema).delete()
        }
    }
}

// MARK: - Place matching

enum PlaceMatch {
    /// Nearest record with the same normalized name within the match radius.
    static func nearest<T>(
        _ items: [T],
        latitude: Double,
        longitude: Double,
        coordinate: (T) -> (Double, Double)
    ) -> T? {
        items
            .map { item -> (T, Double) in
                let (lat, lon) = coordinate(item)
                return (item, PlaceName.distanceMeters(lat1: latitude, lon1: longitude, lat2: lat, lon2: lon))
            }
            .filter { $0.1 <= PlaceName.matchRadiusMeters }
            .min { $0.1 < $1.1 }?
            .0
    }
}
