package com.airoadtrip.core.models

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

// MARK: - Marketplace Tour Models

/**
 * A tour available for purchase in the marketplace.
 */
@JsonClass(generateAdapter = true)
data class MarketplaceTour(
    @Json(name = "id") val id: String,
    @Json(name = "title") val title: String,
    @Json(name = "description") val description: String,
    @Json(name = "creatorId") val creatorId: String,
    @Json(name = "creatorName") val creatorName: String,
    @Json(name = "price") val price: Int, // Price in tokens
    @Json(name = "isFree") val isFree: Boolean = false,
    @Json(name = "category") val category: TourCategory,
    @Json(name = "difficulty") val difficulty: TourDifficulty,
    @Json(name = "duration") val duration: Int, // minutes
    @Json(name = "distance") val distance: Double, // miles
    @Json(name = "poiCount") val poiCount: Int,
    @Json(name = "coverImageURL") val coverImageURL: String? = null,
    @Json(name = "previewImages") val previewImages: List<String> = emptyList(),
    @Json(name = "rating") val rating: Double = 0.0, // 0.0 to 5.0
    @Json(name = "reviewCount") val reviewCount: Int = 0,
    @Json(name = "purchaseCount") val purchaseCount: Int = 0,
    @Json(name = "createdAt") val createdAt: Long,
    @Json(name = "updatedAt") val updatedAt: Long,
    @Json(name = "tags") val tags: List<String> = emptyList(),
    @Json(name = "region") val region: String,
    @Json(name = "isFeatured") val isFeatured: Boolean = false,
    @Json(name = "isTrending") val isTrending: Boolean = false
) {
    fun formattedPrice(): String = if (isFree) "Free" else "$price tokens"

    fun formattedDuration(): String {
        return if (duration < 60) {
            "$duration min"
        } else {
            val hours = duration / 60
            val mins = duration % 60
            if (mins > 0) "${hours}h ${mins}m" else "${hours}h"
        }
    }

    fun formattedDistance(): String = "%.1f mi".format(distance)
}

/**
 * Represents a user's purchase of a tour.
 */
@JsonClass(generateAdapter = true)
data class TourPurchase(
    @Json(name = "id") val id: String,
    @Json(name = "userId") val userId: String,
    @Json(name = "tourId") val tourId: String,
    @Json(name = "price") val price: Int,
    @Json(name = "purchasedAt") val purchasedAt: Long,
    @Json(name = "isGift") val isGift: Boolean = false,
    @Json(name = "giftRecipientId") val giftRecipientId: String? = null
)

/**
 * Tour creator statistics and earnings.
 */
@JsonClass(generateAdapter = true)
data class TourCreatorStats(
    @Json(name = "userId") val userId: String,
    @Json(name = "totalTours") val totalTours: Int = 0,
    @Json(name = "totalSales") val totalSales: Int = 0,
    @Json(name = "totalEarnings") val totalEarnings: Int = 0,
    @Json(name = "averageRating") val averageRating: Double = 0.0,
    @Json(name = "totalReviews") val totalReviews: Int = 0,
    @Json(name = "followerCount") val followerCount: Int = 0,
    @Json(name = "topTours") val topTours: List<MarketplaceTour> = emptyList()
)

/**
 * A bundle of multiple tours sold together at a discount.
 */
@JsonClass(generateAdapter = true)
data class TourBundle(
    @Json(name = "id") val id: String,
    @Json(name = "title") val title: String,
    @Json(name = "description") val description: String,
    @Json(name = "creatorId") val creatorId: String,
    @Json(name = "tourIds") val tourIds: List<String>,
    @Json(name = "regularPrice") val regularPrice: Int,
    @Json(name = "bundlePrice") val bundlePrice: Int,
    @Json(name = "discount") val discount: Int, // percentage
    @Json(name = "coverImageURL") val coverImageURL: String? = null,
    @Json(name = "createdAt") val createdAt: Long
)

// MARK: - Collaborative Tour Models

/**
 * A tour with multiple contributors working together.
 */
@JsonClass(generateAdapter = true)
data class CollaborativeTour(
    @Json(name = "id") val id: String,
    @Json(name = "title") val title: String,
    @Json(name = "description") val description: String,
    @Json(name = "ownerId") val ownerId: String,
    @Json(name = "contributors") val contributors: List<TourContributor> = emptyList(),
    @Json(name = "pois") val pois: List<POI> = emptyList(),
    @Json(name = "category") val category: TourCategory,
    @Json(name = "visibility") val visibility: TourVisibility = TourVisibility.PRIVATE,
    @Json(name = "createdAt") val createdAt: Long,
    @Json(name = "updatedAt") val updatedAt: Long,
    @Json(name = "version") val version: Int = 1,
    @Json(name = "allowsPublicContributions") val allowsPublicContributions: Boolean = false,
    @Json(name = "pendingContributions") val pendingContributions: List<TourContribution> = emptyList(),
    @Json(name = "acceptedContributions") val acceptedContributions: List<TourContribution> = emptyList()
) {
    fun hasPermission(userId: String, permission: TourPermission): Boolean {
        if (userId == ownerId) return true

        val contributor = contributors.find { it.userId == userId } ?: return false
        return contributor.permissions.contains(permission)
    }
}

/**
 * Represents a contributor to a collaborative tour.
 */
@JsonClass(generateAdapter = true)
data class TourContributor(
    @Json(name = "id") val id: String,
    @Json(name = "userId") val userId: String,
    @Json(name = "userName") val userName: String,
    @Json(name = "role") val role: ContributorRole,
    @Json(name = "permissions") val permissions: Set<TourPermission>,
    @Json(name = "joinedAt") val joinedAt: Long,
    @Json(name = "contributionCount") val contributionCount: Int = 0
)

/**
 * A contribution made to a collaborative tour.
 */
@JsonClass(generateAdapter = true)
data class TourContribution(
    @Json(name = "id") val id: String,
    @Json(name = "tourId") val tourId: String,
    @Json(name = "contributorId") val contributorId: String,
    @Json(name = "contributorName") val contributorName: String,
    @Json(name = "type") val type: ContributionType,
    @Json(name = "status") val status: ContributionStatus = ContributionStatus.PENDING,
    @Json(name = "createdAt") val createdAt: Long,
    @Json(name = "reviewedAt") val reviewedAt: Long? = null,
    @Json(name = "reviewedBy") val reviewedBy: String? = null,
    @Json(name = "data") val data: String // JSON serialized ContributionData
)

/**
 * Invitation to collaborate on a tour.
 */
@JsonClass(generateAdapter = true)
data class TourInvitation(
    @Json(name = "id") val id: String,
    @Json(name = "tourId") val tourId: String,
    @Json(name = "tourTitle") val tourTitle: String,
    @Json(name = "inviterId") val inviterId: String,
    @Json(name = "inviterName") val inviterName: String,
    @Json(name = "inviteeId") val inviteeId: String,
    @Json(name = "role") val role: ContributorRole,
    @Json(name = "permissions") val permissions: Set<TourPermission>,
    @Json(name = "status") val status: InvitationStatus = InvitationStatus.PENDING,
    @Json(name = "createdAt") val createdAt: Long,
    @Json(name = "respondedAt") val respondedAt: Long? = null,
    @Json(name = "message") val message: String? = null
)

// MARK: - Supporting Enums

enum class TourCategory(val displayName: String) {
    SCENIC("Scenic Routes"),
    HISTORICAL("Historical"),
    CULINARY("Culinary"),
    ADVENTURE("Adventure"),
    CULTURAL("Cultural"),
    URBAN("Urban Exploration"),
    NATURE("Nature & Wildlife"),
    COASTAL("Coastal Drives"),
    MOUNTAIN("Mountain Routes"),
    ROAD_TRIP("Road Trip");

    companion object {
        fun fromString(value: String): TourCategory {
            return values().find {
                it.name.equals(value, ignoreCase = true) ||
                it.displayName.equals(value, ignoreCase = true)
            } ?: SCENIC
        }
    }
}

enum class TourDifficulty(val displayName: String, val description: String) {
    EASY(
        "Easy",
        "Suitable for all, paved roads, short duration"
    ),
    MODERATE(
        "Moderate",
        "Some unpaved roads, moderate duration"
    ),
    CHALLENGING(
        "Challenging",
        "Difficult terrain, long duration, experienced drivers"
    );

    companion object {
        fun fromString(value: String): TourDifficulty {
            return values().find {
                it.name.equals(value, ignoreCase = true) ||
                it.displayName.equals(value, ignoreCase = true)
            } ?: EASY
        }
    }
}

enum class TourVisibility(val displayName: String) {
    PRIVATE("Private"),
    UNLISTED("Unlisted"), // Only accessible via link
    PUBLIC("Public")
}

enum class ContributorRole(val displayName: String) {
    OWNER("Owner"),
    EDITOR("Editor"),
    CONTRIBUTOR("Contributor"),
    VIEWER("Viewer")
}

enum class TourPermission(val displayName: String) {
    EDIT("Edit"),
    ADD_POI("Add POI"),
    REMOVE_POI("Remove POI"),
    EDIT_ROUTE("Edit Route"),
    EDIT_METADATA("Edit Metadata"),
    INVITE("Invite Others"),
    PUBLISH("Publish")
}

enum class ContributionType(val displayName: String) {
    ADD_POI("Add POI"),
    EDIT_POI("Edit POI"),
    REMOVE_POI("Remove POI"),
    UPDATE_ROUTE("Update Route"),
    ADD_NARRATION("Add Narration"),
    EDIT_DESCRIPTION("Edit Description"),
    ADD_TAGS("Add Tags")
}

enum class ContributionStatus(val displayName: String) {
    PENDING("Pending"),
    ACCEPTED("Accepted"),
    REJECTED("Rejected")
}

enum class InvitationStatus(val displayName: String) {
    PENDING("Pending"),
    ACCEPTED("Accepted"),
    DECLINED("Declined"),
    EXPIRED("Expired")
}
