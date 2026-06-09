package com.airoadtrip.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.airoadtrip.core.models.FactCategory
import com.airoadtrip.core.models.UserContributedFact
import com.airoadtrip.core.models.VoteType
import java.util.Date

/**
 * Room entity for user-contributed facts about POIs.
 */
@Entity(
    tableName = "user_contributed_facts",
    indices = [
        Index(value = ["poi_id"]),
        Index(value = ["user_id"]),
        Index(value = ["created_at"]),
        Index(value = ["upvotes"], name = "idx_upvotes"),
        Index(value = ["is_verified"], name = "idx_verified")
    ]
)
@TypeConverters(UserContributedFactEntity.Converters::class)
data class UserContributedFactEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,

    @ColumnInfo(name = "poi_id") val poiId: String,

    @ColumnInfo(name = "user_id") val userId: String,

    @ColumnInfo(name = "user_name") val userName: String,

    @ColumnInfo(name = "fact_text") val factText: String,

    @ColumnInfo(name = "source") val source: String? = null,

    @ColumnInfo(name = "created_at") val createdAt: Long,

    @ColumnInfo(name = "upvotes") val upvotes: Int = 0,

    @ColumnInfo(name = "downvotes") val downvotes: Int = 0,

    @ColumnInfo(name = "is_verified") val isVerified: Boolean = false,

    @ColumnInfo(name = "inaccuracy_flags") val inaccuracyFlags: Int = 0,

    @ColumnInfo(name = "spam_flags") val spamFlags: Int = 0,

    @ColumnInfo(name = "is_hidden") val isHidden: Boolean = false,

    @ColumnInfo(name = "category") val category: String = FactCategory.GENERAL.name,

    @ColumnInfo(name = "tags") val tags: String = "" // Comma-separated tags
) {
    /**
     * Converts entity to domain model.
     */
    fun toDomain(): UserContributedFact {
        return UserContributedFact(
            id = id,
            poiId = poiId,
            userId = userId,
            userName = userName,
            factText = factText,
            source = source,
            createdAt = Date(createdAt),
            upvotes = upvotes,
            downvotes = downvotes,
            isVerified = isVerified,
            inaccuracyFlags = inaccuracyFlags,
            spamFlags = spamFlags,
            isHidden = isHidden,
            category = try { FactCategory.valueOf(category) } catch (e: Exception) { FactCategory.GENERAL },
            tags = if (tags.isBlank()) emptyList() else tags.split(",").map { it.trim() }
        )
    }

    companion object {
        /**
         * Converts domain model to entity.
         */
        fun fromDomain(fact: UserContributedFact): UserContributedFactEntity {
            return UserContributedFactEntity(
                id = fact.id,
                poiId = fact.poiId,
                userId = fact.userId,
                userName = fact.userName,
                factText = fact.factText,
                source = fact.source,
                createdAt = fact.createdAt.time,
                upvotes = fact.upvotes,
                downvotes = fact.downvotes,
                isVerified = fact.isVerified,
                inaccuracyFlags = fact.inaccuracyFlags,
                spamFlags = fact.spamFlags,
                isHidden = fact.isHidden,
                category = fact.category.name,
                tags = fact.tags.joinToString(",")
            )
        }
    }

    /**
     * Type converters for complex fields.
     */
    class Converters {
        @TypeConverter
        fun fromTagsList(value: List<String>): String {
            return value.joinToString(",")
        }

        @TypeConverter
        fun toTagsList(value: String): List<String> {
            if (value.isBlank()) return emptyList()
            return value.split(",").map { it.trim() }
        }
    }
}

/**
 * Room entity for user votes on contributed facts.
 */
@Entity(
    tableName = "fact_votes",
    primaryKeys = ["fact_id", "user_id"],
    foreignKeys = [
        ForeignKey(
            entity = UserContributedFactEntity::class,
            parentColumns = ["id"],
            childColumns = ["fact_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["fact_id"]),
        Index(value = ["user_id"]),
        Index(value = ["created_at"])
    ]
)
data class FactVoteEntity(
    @ColumnInfo(name = "fact_id") val factId: String,

    @ColumnInfo(name = "user_id") val userId: String,

    @ColumnInfo(name = "vote_type") val voteType: String, // "UPVOTE" or "DOWNVOTE"

    @ColumnInfo(name = "created_at") val createdAt: Long
) {
    /**
     * Converts entity to domain model.
     */
    fun toDomain(): com.airoadtrip.core.models.FactVote {
        return com.airoadtrip.core.models.FactVote(
            factId = factId,
            userId = userId,
            voteType = VoteType.valueOf(voteType),
            createdAt = Date(createdAt)
        )
    }

    companion object {
        /**
         * Converts domain model to entity.
         */
        fun fromDomain(vote: com.airoadtrip.core.models.FactVote): FactVoteEntity {
            return FactVoteEntity(
                factId = vote.factId,
                userId = vote.userId,
                voteType = vote.voteType.name,
                createdAt = vote.createdAt.time
            )
        }
    }
}
