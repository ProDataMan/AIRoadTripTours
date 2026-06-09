import Foundation

// MARK: - Marketplace Tour Models

/// A tour available for purchase in the marketplace.
public struct MarketplaceTour: Identifiable, Codable, Sendable {
    public let id: UUID
    public let title: String
    public let description: String
    public let creatorId: UUID
    public let creatorName: String
    public let price: Int // Price in tokens
    public let isFree: Bool
    public let category: TourCategory
    public let difficulty: TourDifficulty
    public let duration: Int // minutes
    public let distance: Double // miles
    public let poiCount: Int
    public let coverImageURL: String?
    public let previewImages: [String]
    public let rating: Double // 0.0 to 5.0
    public let reviewCount: Int
    public let purchaseCount: Int
    public let createdAt: Date
    public let updatedAt: Date
    public let tags: [String]
    public let region: String // e.g., "Pacific Northwest", "California Coast"
    public let isFeatured: Bool
    public let isTrending: Bool

    public init(
        id: UUID = UUID(),
        title: String,
        description: String,
        creatorId: UUID,
        creatorName: String,
        price: Int,
        isFree: Bool = false,
        category: TourCategory,
        difficulty: TourDifficulty,
        duration: Int,
        distance: Double,
        poiCount: Int,
        coverImageURL: String? = nil,
        previewImages: [String] = [],
        rating: Double = 0.0,
        reviewCount: Int = 0,
        purchaseCount: Int = 0,
        createdAt: Date = Date(),
        updatedAt: Date = Date(),
        tags: [String] = [],
        region: String,
        isFeatured: Bool = false,
        isTrending: Bool = false
    ) {
        self.id = id
        self.title = title
        self.description = description
        self.creatorId = creatorId
        self.creatorName = creatorName
        self.price = price
        self.isFree = isFree
        self.category = category
        self.difficulty = difficulty
        self.duration = duration
        self.distance = distance
        self.poiCount = poiCount
        self.coverImageURL = coverImageURL
        self.previewImages = previewImages
        self.rating = rating
        self.reviewCount = reviewCount
        self.purchaseCount = purchaseCount
        self.createdAt = createdAt
        self.updatedAt = updatedAt
        self.tags = tags
        self.region = region
        self.isFeatured = isFeatured
        self.isTrending = isTrending
    }

    public var formattedPrice: String {
        isFree ? "Free" : "\(price) tokens"
    }

    public var formattedDuration: String {
        if duration < 60 {
            return "\(duration) min"
        } else {
            let hours = duration / 60
            let mins = duration % 60
            return mins > 0 ? "\(hours)h \(mins)m" : "\(hours)h"
        }
    }

    public var formattedDistance: String {
        String(format: "%.1f mi", distance)
    }
}

/// Represents a user's purchase of a tour.
public struct TourPurchase: Identifiable, Codable, Sendable {
    public let id: UUID
    public let userId: UUID
    public let tourId: UUID
    public let price: Int
    public let purchasedAt: Date
    public let isGift: Bool
    public let giftRecipientId: UUID?

    public init(
        id: UUID = UUID(),
        userId: UUID,
        tourId: UUID,
        price: Int,
        purchasedAt: Date = Date(),
        isGift: Bool = false,
        giftRecipientId: UUID? = nil
    ) {
        self.id = id
        self.userId = userId
        self.tourId = tourId
        self.price = price
        self.purchasedAt = purchasedAt
        self.isGift = isGift
        self.giftRecipientId = giftRecipientId
    }
}

/// Tour creator statistics and earnings.
public struct TourCreatorStats: Codable, Sendable {
    public let userId: UUID
    public let totalTours: Int
    public let totalSales: Int
    public let totalEarnings: Int // Total tokens earned
    public let averageRating: Double
    public let totalReviews: Int
    public let followerCount: Int
    public let topTours: [MarketplaceTour]

    public init(
        userId: UUID,
        totalTours: Int = 0,
        totalSales: Int = 0,
        totalEarnings: Int = 0,
        averageRating: Double = 0.0,
        totalReviews: Int = 0,
        followerCount: Int = 0,
        topTours: [MarketplaceTour] = []
    ) {
        self.userId = userId
        self.totalTours = totalTours
        self.totalSales = totalSales
        self.totalEarnings = totalEarnings
        self.averageRating = averageRating
        self.totalReviews = totalReviews
        self.followerCount = followerCount
        self.topTours = topTours
    }
}

/// A bundle of multiple tours sold together at a discount.
public struct TourBundle: Identifiable, Codable, Sendable {
    public let id: UUID
    public let title: String
    public let description: String
    public let creatorId: UUID
    public let tourIds: [UUID]
    public let regularPrice: Int
    public let bundlePrice: Int
    public let discount: Int // percentage
    public let coverImageURL: String?
    public let createdAt: Date

    public init(
        id: UUID = UUID(),
        title: String,
        description: String,
        creatorId: UUID,
        tourIds: [UUID],
        regularPrice: Int,
        bundlePrice: Int,
        discount: Int,
        coverImageURL: String? = nil,
        createdAt: Date = Date()
    ) {
        self.id = id
        self.title = title
        self.description = description
        self.creatorId = creatorId
        self.tourIds = tourIds
        self.regularPrice = regularPrice
        self.bundlePrice = bundlePrice
        self.discount = discount
        self.coverImageURL = coverImageURL
        self.createdAt = createdAt
    }
}

// MARK: - Collaborative Tour Models

/// A tour with multiple contributors working together.
public struct CollaborativeTour: Identifiable, Codable, Sendable {
    public let id: UUID
    public let title: String
    public let description: String
    public let ownerId: UUID // Original creator
    public var contributors: [TourContributor]
    public var pois: [POI]
    public let category: TourCategory
    public let visibility: TourVisibility
    public let createdAt: Date
    public var updatedAt: Date
    public var version: Int // Increments on each edit
    public let allowsPublicContributions: Bool
    public var pendingContributions: [TourContribution]
    public var acceptedContributions: [TourContribution]

    public init(
        id: UUID = UUID(),
        title: String,
        description: String,
        ownerId: UUID,
        contributors: [TourContributor] = [],
        pois: [POI] = [],
        category: TourCategory,
        visibility: TourVisibility = .private,
        createdAt: Date = Date(),
        updatedAt: Date = Date(),
        version: Int = 1,
        allowsPublicContributions: Bool = false,
        pendingContributions: [TourContribution] = [],
        acceptedContributions: [TourContribution] = []
    ) {
        self.id = id
        self.title = title
        self.description = description
        self.ownerId = ownerId
        self.contributors = contributors
        self.pois = pois
        self.category = category
        self.visibility = visibility
        self.createdAt = createdAt
        self.updatedAt = updatedAt
        self.version = version
        self.allowsPublicContributions = allowsPublicContributions
        self.pendingContributions = pendingContributions
        self.acceptedContributions = acceptedContributions
    }

    public func hasPermission(userId: UUID, permission: TourPermission) -> Bool {
        if userId == ownerId {
            return true // Owner has all permissions
        }

        guard let contributor = contributors.first(where: { $0.userId == userId }) else {
            return false
        }

        return contributor.permissions.contains(permission)
    }
}

/// Represents a contributor to a collaborative tour.
public struct TourContributor: Identifiable, Codable, Sendable {
    public let id: UUID
    public let userId: UUID
    public let userName: String
    public let role: ContributorRole
    public var permissions: Set<TourPermission>
    public let joinedAt: Date
    public var contributionCount: Int

    public init(
        id: UUID = UUID(),
        userId: UUID,
        userName: String,
        role: ContributorRole,
        permissions: Set<TourPermission>,
        joinedAt: Date = Date(),
        contributionCount: Int = 0
    ) {
        self.id = id
        self.userId = userId
        self.userName = userName
        self.role = role
        self.permissions = permissions
        self.joinedAt = joinedAt
        self.contributionCount = contributionCount
    }
}

/// A contribution made to a collaborative tour.
public struct TourContribution: Identifiable, Codable, Sendable {
    public let id: UUID
    public let tourId: UUID
    public let contributorId: UUID
    public let contributorName: String
    public let type: ContributionType
    public let status: ContributionStatus
    public let createdAt: Date
    public var reviewedAt: Date?
    public var reviewedBy: UUID?
    public let data: ContributionData

    public init(
        id: UUID = UUID(),
        tourId: UUID,
        contributorId: UUID,
        contributorName: String,
        type: ContributionType,
        status: ContributionStatus = .pending,
        createdAt: Date = Date(),
        reviewedAt: Date? = nil,
        reviewedBy: UUID? = nil,
        data: ContributionData
    ) {
        self.id = id
        self.tourId = tourId
        self.contributorId = contributorId
        self.contributorName = contributorName
        self.type = type
        self.status = status
        self.createdAt = createdAt
        self.reviewedAt = reviewedAt
        self.reviewedBy = reviewedBy
        self.data = data
    }
}

/// Data payload for different types of contributions.
public enum ContributionData: Codable, Sendable {
    case addPOI(poi: POI)
    case editPOI(poiId: UUID, changes: POIChanges)
    case removePOI(poiId: UUID)
    case updateRoute(waypoints: [GeoLocation])
    case addNarration(poiId: UUID, narration: String)
    case editDescription(newDescription: String)
    case addTags(tags: [String])
}

/// Changes to a POI in a contribution.
public struct POIChanges: Codable, Sendable {
    public let name: String?
    public let description: String?
    public let tags: [String]?

    public init(name: String? = nil, description: String? = nil, tags: [String]? = nil) {
        self.name = name
        self.description = description
        self.tags = tags
    }
}

/// Invitation to collaborate on a tour.
public struct TourInvitation: Identifiable, Codable, Sendable {
    public let id: UUID
    public let tourId: UUID
    public let tourTitle: String
    public let inviterId: UUID
    public let inviterName: String
    public let inviteeId: UUID
    public let role: ContributorRole
    public let permissions: Set<TourPermission>
    public let status: InvitationStatus
    public let createdAt: Date
    public var respondedAt: Date?
    public let message: String?

    public init(
        id: UUID = UUID(),
        tourId: UUID,
        tourTitle: String,
        inviterId: UUID,
        inviterName: String,
        inviteeId: UUID,
        role: ContributorRole,
        permissions: Set<TourPermission>,
        status: InvitationStatus = .pending,
        createdAt: Date = Date(),
        respondedAt: Date? = nil,
        message: String? = nil
    ) {
        self.id = id
        self.tourId = tourId
        self.tourTitle = tourTitle
        self.inviterId = inviterId
        self.inviterName = inviterName
        self.inviteeId = inviteeId
        self.role = role
        self.permissions = permissions
        self.status = status
        self.createdAt = createdAt
        self.respondedAt = respondedAt
        self.message = message
    }
}

// MARK: - Supporting Enums

public enum TourCategory: String, Codable, Sendable, CaseIterable {
    case scenic = "Scenic Routes"
    case historical = "Historical"
    case culinary = "Culinary"
    case adventure = "Adventure"
    case cultural = "Cultural"
    case urban = "Urban Exploration"
    case nature = "Nature & Wildlife"
    case coastal = "Coastal Drives"
    case mountain = "Mountain Routes"
    case roadTrip = "Road Trip"
}

public enum TourVisibility: String, Codable, Sendable {
    case `private` = "Private"
    case unlisted = "Unlisted" // Only accessible via link
    case `public` = "Public"
}

public enum ContributorRole: String, Codable, Sendable {
    case owner = "Owner"
    case editor = "Editor"
    case contributor = "Contributor"
    case viewer = "Viewer"
}

public enum TourPermission: String, Codable, Sendable, Hashable {
    case edit = "Edit"
    case addPOI = "Add POI"
    case removePOI = "Remove POI"
    case editRoute = "Edit Route"
    case editMetadata = "Edit Metadata"
    case invite = "Invite Others"
    case publish = "Publish"
}

public enum ContributionType: String, Codable, Sendable {
    case addPOI = "Add POI"
    case editPOI = "Edit POI"
    case removePOI = "Remove POI"
    case updateRoute = "Update Route"
    case addNarration = "Add Narration"
    case editDescription = "Edit Description"
    case addTags = "Add Tags"
}

public enum ContributionStatus: String, Codable, Sendable {
    case pending = "Pending"
    case accepted = "Accepted"
    case rejected = "Rejected"
}

public enum InvitationStatus: String, Codable, Sendable {
    case pending = "Pending"
    case accepted = "Accepted"
    case declined = "Declined"
    case expired = "Expired"
}
