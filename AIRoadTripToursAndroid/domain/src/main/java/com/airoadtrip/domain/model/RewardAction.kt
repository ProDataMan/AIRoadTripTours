package com.airoadtrip.domain.model

/**
 * Types of actions users can perform to earn tokens.
 */
enum class RewardActionType(
    val actionKey: String,
    val tokenValue: Int,
    val description: String
) {
    PHOTO_UPLOAD(
        actionKey = "photo_upload",
        tokenValue = 1,
        description = "Add a photo of a place"
    ),
    PLACE_REVIEW(
        actionKey = "place_review",
        tokenValue = 2,
        description = "Leave a review of a place"
    ),
    NARRATION_SUGGESTION(
        actionKey = "narration_suggestion",
        tokenValue = 2,
        description = "Make a tour narration suggestion"
    ),
    TOUR_CREATION(
        actionKey = "tour_creation",
        tokenValue = 5,
        description = "Create and share a tour"
    ),
    TOUR_REVIEW(
        actionKey = "tour_review",
        tokenValue = 1,
        description = "Receive a 5-star review on your shared tour"
    ),
    WELCOME_BONUS(
        actionKey = "welcome_bonus",
        tokenValue = 100,
        description = "Welcome bonus for new users"
    );

    /**
     * Guidelines for completing this action.
     */
    fun getGuidelines(): List<String> {
        return when (this) {
            PHOTO_UPLOAD -> listOf(
                "Photos must show only the place, no people",
                "Photos should be clear and well-lit",
                "Photos must be taken by you (no stock photos)",
                "Photos must be relevant to the location"
            )
            PLACE_REVIEW -> listOf(
                "Reviews must be honest and helpful",
                "Reviews should be at least 50 characters",
                "Reviews should focus on the experience at the place",
                "No inappropriate language"
            )
            NARRATION_SUGGESTION -> listOf(
                "Suggestions must include specific location details",
                "Include a photo for AI verification",
                "Describe what makes this spot special",
                "Example: 'Best picnic table is down by the river under the tree'"
            )
            TOUR_CREATION -> listOf(
                "Tours must include at least 3 points of interest",
                "Provide meaningful descriptions for each POI",
                "Tours must be publicly shareable",
                "Tours should follow a logical route"
            )
            TOUR_REVIEW -> listOf(
                "Reviews must be 5 stars to earn tokens",
                "You earn 1 token per 5-star review received",
                "Focus on creating quality tours to earn more reviews"
            )
            WELCOME_BONUS -> listOf(
                "Awarded automatically when you download the app",
                "100 tokens to get you started"
            )
        }
    }

    companion object {
        fun fromKey(key: String): RewardActionType? {
            return values().find { it.actionKey == key }
        }
    }
}

/**
 * Represents a single reward transaction in the user's history.
 */
data class RewardTransaction(
    val id: String,
    val userId: String,
    val actionType: RewardActionType,
    val tokensAwarded: Int,
    val timestamp: Long,
    val relatedId: String? = null, // POI, Tour, or Photo ID
    val description: String
)

/**
 * Photo guidelines for user-submitted photos.
 */
object PhotoGuidelines {
    val requirements = listOf(
        "No people in photos - only the place itself",
        "Photos must be clear and well-lit",
        "Photos must be original (taken by you)",
        "Photos should show the place from a recognizable angle",
        "Minimum resolution: 1024x768 pixels",
        "Accepted formats: JPEG, PNG"
    )

    val examples = listOf(
        "✓ Wide shot of a landmark or monument",
        "✓ Scenic view of a natural feature",
        "✓ Architectural details of a building",
        "✗ Selfies or group photos",
        "✗ Photos with people visible",
        "✗ Stock photos or downloaded images"
    )
}
