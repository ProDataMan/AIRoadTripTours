package com.airoadtrip.domain.model

/**
 * Represents a photo submitted by a user for a point of interest.
 */
data class UserPhoto(
    val id: String,
    val userId: String,
    val poiId: String,
    val localFilePath: String,
    val caption: String? = null,
    val uploadedAt: Long,
    val isApproved: Boolean = false,
    val approvedAt: Long? = null,
    val moderationNotes: String? = null,
    val tokensAwarded: Boolean = false
)

/**
 * Validation result for user-submitted photos.
 */
sealed class PhotoValidationResult(val message: String) {
    object Valid : PhotoValidationResult("Photo meets all guidelines")
    object ContainsPeople : PhotoValidationResult(
        "Photo appears to contain people. Only photos of the place itself are allowed."
    )
    object PoorQuality : PhotoValidationResult(
        "Photo quality is too low. Please use a clearer, better-lit photo."
    )
    object InvalidFormat : PhotoValidationResult(
        "Invalid photo format. Accepted formats: JPEG, PNG"
    )
    object TooSmall : PhotoValidationResult(
        "Photo resolution is too small. Minimum: 1024x768 pixels"
    )
    object NotOriginal : PhotoValidationResult(
        "Photo appears to be a stock photo or downloaded image"
    )
}
