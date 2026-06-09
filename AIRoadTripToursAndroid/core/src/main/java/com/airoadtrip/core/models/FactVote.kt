package com.airoadtrip.core.models

import java.util.Date
import java.util.UUID

/**
 * Records a user's vote on a contributed fact.
 *
 * Tracks upvotes, downvotes, and flags to prevent duplicate voting.
 */
data class FactVote(
    val id: String = UUID.randomUUID().toString(),
    val factId: String,
    val userId: String,
    val voteType: VoteType,
    val createdAt: Date = Date()
)

/**
 * Type of vote a user can make on a fact.
 */
enum class VoteType(val displayName: String) {
    UPVOTE("Upvote"),
    DOWNVOTE("Downvote"),
    FLAG_INACCURATE("Flag as Inaccurate"),
    FLAG_SPAM("Flag as Spam");

    val icon: String
        get() = when (this) {
            UPVOTE -> "thumb_up"
            DOWNVOTE -> "thumb_down"
            FLAG_INACCURATE -> "warning"
            FLAG_SPAM -> "flag"
        }
}
