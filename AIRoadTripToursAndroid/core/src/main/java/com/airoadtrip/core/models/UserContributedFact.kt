package com.airoadtrip.core.models

import java.util.Date
import java.util.UUID

/**
 * User-contributed interesting fact about a POI.
 *
 * Facts require 10+ upvotes before being included in generated narrations.
 * Users can flag facts as inaccurate or spam.
 */
data class UserContributedFact(
    val id: String = UUID.randomUUID().toString(),
    val poiId: String,
    val userId: String, // User who contributed the fact
    val userName: String, // Display name of contributor

    val factText: String,
    val source: String? = null, // Optional source/citation
    val createdAt: Date = Date(),

    // Voting and verification
    val upvotes: Int = 0,
    val downvotes: Int = 0,
    val isVerified: Boolean = false, // True if upvotes >= 10

    // Moderation
    val inaccuracyFlags: Int = 0, // Number of users who flagged as inaccurate
    val spamFlags: Int = 0,
    val isHidden: Boolean = false, // Hidden if flagged too many times

    // Metadata
    val category: FactCategory = FactCategory.GENERAL,
    val tags: List<String> = emptyList()
) {
    /**
     * Updates verification status based on upvote count.
     */
    fun updateVerificationStatus(): UserContributedFact {
        return copy(isVerified = upvotes >= 10)
    }

    /**
     * Checks if fact should be hidden due to flags.
     */
    fun updateHiddenStatus(): UserContributedFact {
        // Hide if 5+ inaccuracy flags or 3+ spam flags
        return copy(isHidden = inaccuracyFlags >= 5 || spamFlags >= 3)
    }

    /**
     * Net score (upvotes - downvotes).
     */
    val score: Int
        get() = upvotes - downvotes
}

/**
 * Category of user-contributed fact.
 */
enum class FactCategory(val displayName: String) {
    HISTORY("History"),
    ARCHITECTURE("Architecture"),
    CULTURE("Culture"),
    NATURE("Nature"),
    TRIVIA("Trivia"),
    EVENTS("Events"),
    GENERAL("General");

    val icon: String
        get() = when (this) {
            HISTORY -> "book"
            ARCHITECTURE -> "domain"
            CULTURE -> "theater_comedy"
            NATURE -> "eco"
            TRIVIA -> "lightbulb"
            EVENTS -> "event"
            GENERAL -> "info"
        }
}
