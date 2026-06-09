import Foundation
import AIRoadTripToursCore

/// Service for managing tour marketplace operations.
public actor MarketplaceService {
    private let fileManager: FileManager
    private let baseDirectory: URL
    private let userPurchasesFile: URL

    public init(fileManager: FileManager = .default) {
        self.fileManager = fileManager
        self.baseDirectory = fileManager.urls(for: .documentDirectory, in: .userDomainMask)[0]
            .appendingPathComponent("Marketplace", isDirectory: true)
        self.userPurchasesFile = baseDirectory.appendingPathComponent("purchases.json")

        try? fileManager.createDirectory(at: baseDirectory, withIntermediateDirectories: true)
    }

    // MARK: - Marketplace Operations

    /// Browse marketplace tours with filters.
    public func browseTours(
        category: TourCategory? = nil,
        difficulty: TourDifficulty? = nil,
        maxPrice: Int? = nil,
        region: String? = nil,
        sortBy: MarketplaceSortOption = .trending
    ) async -> [MarketplaceTour] {
        // TODO: Fetch from backend
        // For now, return sample data

        // Capture parameters to avoid data race warnings in closures
        let categoryFilter = category
        let difficultyFilter = difficulty
        let maxPriceFilter = maxPrice
        let regionFilter = region
        let sortOption = sortBy

        return sampleMarketplaceTours()
            .filter { tour in
                if let category = categoryFilter, tour.category != category {
                    return false
                }
                if let difficulty = difficultyFilter, tour.difficulty != difficulty {
                    return false
                }
                if let maxPrice = maxPriceFilter, !tour.isFree && tour.price > maxPrice {
                    return false
                }
                if let region = regionFilter, !tour.region.localizedCaseInsensitiveContains(region) {
                    return false
                }
                return true
            }
            .sorted { tour1, tour2 in
                switch sortOption {
                case .trending:
                    return tour1.purchaseCount > tour2.purchaseCount
                case .rating:
                    return tour1.rating > tour2.rating
                case .priceLowToHigh:
                    return tour1.price < tour2.price
                case .priceHighToLow:
                    return tour1.price > tour2.price
                case .newest:
                    return tour1.createdAt > tour2.createdAt
                case .popular:
                    return tour1.reviewCount > tour2.reviewCount
                }
            }
    }

    /// Get featured tours for the marketplace homepage.
    public func getFeaturedTours() async -> [MarketplaceTour] {
        return await browseTours().filter { $0.isFeatured }.prefix(5).map { $0 }
    }

    /// Get trending tours.
    public func getTrendingTours() async -> [MarketplaceTour] {
        return await browseTours().filter { $0.isTrending }.prefix(10).map { $0 }
    }

    /// Purchase a tour with tokens.
    public func purchaseTour(
        tourId: UUID,
        userId: UUID,
        userProfile: inout User
    ) async throws -> TourPurchase {
        // Check if already purchased
        if await hasPurchased(tourId: tourId, userId: userId) {
            throw MarketplaceError.alreadyPurchased
        }

        // Get tour details
        guard let tour = await browseTours().first(where: { $0.id == tourId }) else {
            throw MarketplaceError.tourNotFound
        }

        // Check if free tour
        if tour.isFree {
            let purchase = TourPurchase(
                userId: userId,
                tourId: tourId,
                price: 0
            )
            try await savePurchase(purchase)
            return purchase
        }

        // Check token balance
        guard userProfile.tokenBalance >= tour.price else {
            throw TokenError.insufficientBalance(
                required: tour.price,
                available: userProfile.tokenBalance
            )
        }

        // Deduct tokens
        try userProfile.spendTokens(tour.price)

        // Create purchase record
        let purchase = TourPurchase(
            userId: userId,
            tourId: tourId,
            price: tour.price
        )

        try await savePurchase(purchase)

        return purchase
    }

    /// Check if user has purchased a tour.
    public func hasPurchased(tourId: UUID, userId: UUID) async -> Bool {
        let purchases = await getUserPurchases(userId: userId)
        return purchases.contains { $0.tourId == tourId }
    }

    /// Get all tours purchased by a user.
    public func getUserPurchases(userId: UUID) async -> [TourPurchase] {
        guard let data = try? Data(contentsOf: userPurchasesFile),
              let allPurchases = try? JSONDecoder().decode([TourPurchase].self, from: data) else {
            return []
        }
        return allPurchases.filter { $0.userId == userId }
    }

    // MARK: - Creator Operations

    /// Get creator statistics.
    public func getCreatorStats(userId: UUID) async -> TourCreatorStats {
        let tours = await browseTours().filter { $0.creatorId == userId }
        let totalSales = tours.reduce(0) { $0 + $1.purchaseCount }
        let totalEarnings = tours.reduce(0) { $0 + ($1.price * $1.purchaseCount) }
        let totalReviews = tours.reduce(0) { $0 + $1.reviewCount }
        let averageRating = tours.isEmpty ? 0.0 : tours.reduce(0.0) { $0 + $1.rating } / Double(tours.count)

        return TourCreatorStats(
            userId: userId,
            totalTours: tours.count,
            totalSales: totalSales,
            totalEarnings: totalEarnings,
            averageRating: averageRating,
            totalReviews: totalReviews,
            followerCount: 0, // TODO: Implement followers
            topTours: Array(tours.sorted { $0.rating > $1.rating }.prefix(3))
        )
    }

    /// Publish a tour to the marketplace.
    public func publishTour(
        title: String,
        description: String,
        creatorId: UUID,
        creatorName: String,
        price: Int,
        category: TourCategory,
        difficulty: TourDifficulty,
        duration: Int,
        distance: Double,
        poiCount: Int,
        region: String,
        tags: [String]
    ) async throws -> MarketplaceTour {
        let tour = MarketplaceTour(
            title: title,
            description: description,
            creatorId: creatorId,
            creatorName: creatorName,
            price: price,
            isFree: price == 0,
            category: category,
            difficulty: difficulty,
            duration: duration,
            distance: distance,
            poiCount: poiCount,
            tags: tags,
            region: region
        )

        // TODO: Save to backend
        return tour
    }

    // MARK: - Collaborative Tours

    /// Create a collaborative tour.
    public func createCollaborativeTour(
        title: String,
        description: String,
        ownerId: UUID,
        category: TourCategory,
        visibility: TourVisibility = .private,
        allowsPublicContributions: Bool = false
    ) async -> CollaborativeTour {
        return CollaborativeTour(
            title: title,
            description: description,
            ownerId: ownerId,
            category: category,
            visibility: visibility,
            allowsPublicContributions: allowsPublicContributions
        )
    }

    /// Invite a user to collaborate on a tour.
    public func inviteCollaborator(
        tourId: UUID,
        tourTitle: String,
        inviterId: UUID,
        inviterName: String,
        inviteeId: UUID,
        role: ContributorRole,
        permissions: Set<TourPermission>,
        message: String? = nil
    ) async -> TourInvitation {
        return TourInvitation(
            tourId: tourId,
            tourTitle: tourTitle,
            inviterId: inviterId,
            inviterName: inviterName,
            inviteeId: inviteeId,
            role: role,
            permissions: permissions,
            message: message
        )
    }

    /// Accept a tour invitation.
    public func acceptInvitation(
        invitation: TourInvitation,
        userName: String
    ) async -> TourContributor {
        return TourContributor(
            userId: invitation.inviteeId,
            userName: userName,
            role: invitation.role,
            permissions: invitation.permissions
        )
    }

    /// Submit a contribution to a collaborative tour.
    public func submitContribution(
        tourId: UUID,
        contributorId: UUID,
        contributorName: String,
        type: ContributionType,
        data: ContributionData
    ) async -> TourContribution {
        return TourContribution(
            tourId: tourId,
            contributorId: contributorId,
            contributorName: contributorName,
            type: type,
            data: data
        )
    }

    // MARK: - Private Helpers

    private func savePurchase(_ purchase: TourPurchase) async throws {
        var purchases = await getUserPurchases(userId: purchase.userId)
        purchases.append(purchase)

        let data = try JSONEncoder().encode(purchases)
        try data.write(to: userPurchasesFile)
    }

    private func sampleMarketplaceTours() -> [MarketplaceTour] {
        return [
            MarketplaceTour(
                title: "Pacific Coast Highway Adventure",
                description: "Experience the stunning California coastline from San Francisco to Los Angeles",
                creatorId: UUID(),
                creatorName: "Sarah Johnson",
                price: 15,
                category: .coastal,
                difficulty: .moderate,
                duration: 600,
                distance: 450,
                poiCount: 25,
                rating: 4.8,
                reviewCount: 142,
                purchaseCount: 523,
                createdAt: Date().addingTimeInterval(-86400 * 30),
                updatedAt: Date().addingTimeInterval(-86400 * 5),
                tags: ["Coastal", "Scenic", "Beach"],
                region: "California",
                isFeatured: true,
                isTrending: true
            ),
            MarketplaceTour(
                title: "Oregon Wine Country Explorer",
                description: "Tour the best wineries and vineyards in Willamette Valley",
                creatorId: UUID(),
                creatorName: "Michael Chen",
                price: 20,
                category: .culinary,
                difficulty: .easy,
                duration: 360,
                distance: 120,
                poiCount: 15,
                rating: 4.9,
                reviewCount: 89,
                purchaseCount: 267,
                createdAt: Date().addingTimeInterval(-86400 * 60),
                updatedAt: Date().addingTimeInterval(-86400 * 10),
                tags: ["Wine", "Food", "Relaxing"],
                region: "Oregon",
                isFeatured: true,
                isTrending: false
            ),
            MarketplaceTour(
                title: "Columbia River Gorge Waterfalls",
                description: "Discover hidden waterfalls and stunning vistas along the Historic Highway",
                creatorId: UUID(),
                creatorName: "Emily Rodriguez",
                price: 0,
                isFree: true,
                category: .nature,
                difficulty: .easy,
                duration: 240,
                distance: 85,
                poiCount: 12,
                rating: 4.7,
                reviewCount: 312,
                purchaseCount: 1456,
                createdAt: Date().addingTimeInterval(-86400 * 90),
                updatedAt: Date().addingTimeInterval(-86400 * 2),
                tags: ["Waterfalls", "Hiking", "Photography"],
                region: "Oregon/Washington",
                isFeatured: false,
                isTrending: true
            )
        ]
    }
}

// MARK: - Supporting Types

public enum MarketplaceSortOption: String, CaseIterable {
    case trending = "Trending"
    case rating = "Highest Rated"
    case priceLowToHigh = "Price: Low to High"
    case priceHighToLow = "Price: High to Low"
    case newest = "Newest"
    case popular = "Most Popular"
}

public enum MarketplaceError: Error, LocalizedError {
    case tourNotFound
    case alreadyPurchased
    case invalidPrice
    case purchaseFailed(reason: String)

    public var errorDescription: String? {
        switch self {
        case .tourNotFound:
            return "Tour not found in marketplace"
        case .alreadyPurchased:
            return "You already own this tour"
        case .invalidPrice:
            return "Invalid tour price"
        case .purchaseFailed(let reason):
            return "Purchase failed: \(reason)"
        }
    }
}
