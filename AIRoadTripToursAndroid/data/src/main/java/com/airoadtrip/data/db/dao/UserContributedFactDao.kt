package com.airoadtrip.data.db.dao

import androidx.room.*
import com.airoadtrip.data.db.entity.FactVoteEntity
import com.airoadtrip.data.db.entity.UserContributedFactEntity

/**
 * DAO for user-contributed facts about POIs.
 */
@Dao
interface UserContributedFactDao {

    // MARK: - Create/Update/Delete

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(fact: UserContributedFactEntity)

    @Update
    suspend fun update(fact: UserContributedFactEntity)

    @Delete
    suspend fun delete(fact: UserContributedFactEntity)

    @Query("DELETE FROM user_contributed_facts WHERE id = :factId")
    suspend fun deleteById(factId: String)

    // MARK: - Queries

    @Query("SELECT * FROM user_contributed_facts WHERE id = :factId")
    suspend fun getFactById(factId: String): UserContributedFactEntity?

    @Query("SELECT * FROM user_contributed_facts WHERE poi_id = :poiId ORDER BY upvotes DESC, created_at DESC")
    suspend fun getFactsForPOI(poiId: String): List<UserContributedFactEntity>

    @Query("SELECT * FROM user_contributed_facts WHERE poi_id = :poiId AND is_verified = 1 ORDER BY upvotes DESC")
    suspend fun getVerifiedFactsForPOI(poiId: String): List<UserContributedFactEntity>

    @Query("SELECT * FROM user_contributed_facts WHERE user_id = :userId ORDER BY created_at DESC")
    suspend fun getFactsByContributor(userId: String): List<UserContributedFactEntity>

    @Query("SELECT * FROM user_contributed_facts WHERE is_hidden = 1 ORDER BY created_at DESC")
    suspend fun getFlaggedFacts(): List<UserContributedFactEntity>

    @Query("SELECT * FROM user_contributed_facts WHERE upvotes >= :minUpvotes AND is_verified = 0 ORDER BY upvotes DESC")
    suspend fun getFactsPendingVerification(minUpvotes: Int = 10): List<UserContributedFactEntity>

    // MARK: - Vote Management

    @Transaction
    suspend fun incrementUpvotes(factId: String) {
        incrementUpvotesQuery(factId)
    }

    @Query("UPDATE user_contributed_facts SET upvotes = upvotes + 1 WHERE id = :factId")
    suspend fun incrementUpvotesQuery(factId: String)

    @Transaction
    suspend fun decrementUpvotes(factId: String) {
        decrementUpvotesQuery(factId)
    }

    @Query("UPDATE user_contributed_facts SET upvotes = upvotes - 1 WHERE id = :factId AND upvotes > 0")
    suspend fun decrementUpvotesQuery(factId: String)

    @Transaction
    suspend fun incrementDownvotes(factId: String) {
        incrementDownvotesQuery(factId)
    }

    @Query("UPDATE user_contributed_facts SET downvotes = downvotes + 1 WHERE id = :factId")
    suspend fun incrementDownvotesQuery(factId: String)

    @Transaction
    suspend fun decrementDownvotes(factId: String) {
        decrementDownvotesQuery(factId)
    }

    @Query("UPDATE user_contributed_facts SET downvotes = downvotes - 1 WHERE id = :factId AND downvotes > 0")
    suspend fun decrementDownvotesQuery(factId: String)

    // MARK: - Verification

    @Query("UPDATE user_contributed_facts SET is_verified = 1 WHERE id = :factId")
    suspend fun verifyFact(factId: String)

    @Query("UPDATE user_contributed_facts SET is_verified = 0 WHERE id = :factId")
    suspend fun unverifyFact(factId: String)

    // MARK: - Flagging/Hiding

    @Query("UPDATE user_contributed_facts SET is_hidden = 1 WHERE id = :factId")
    suspend fun hideFact(factId: String)

    @Query("UPDATE user_contributed_facts SET is_hidden = 0 WHERE id = :factId")
    suspend fun unhideFact(factId: String)

    @Query("UPDATE user_contributed_facts SET inaccuracy_flags = inaccuracy_flags + 1 WHERE id = :factId")
    suspend fun incrementInaccuracyFlags(factId: String)

    @Query("UPDATE user_contributed_facts SET spam_flags = spam_flags + 1 WHERE id = :factId")
    suspend fun incrementSpamFlags(factId: String)

    // MARK: - Statistics

    @Query("SELECT COUNT(*) FROM user_contributed_facts WHERE poi_id = :poiId")
    suspend fun getFactCountForPOI(poiId: String): Int

    @Query("SELECT COUNT(*) FROM user_contributed_facts WHERE poi_id = :poiId AND is_verified = 1")
    suspend fun getVerifiedFactCountForPOI(poiId: String): Int

    @Query("SELECT AVG(upvotes) FROM user_contributed_facts WHERE poi_id = :poiId")
    suspend fun getAverageScoreForPOI(poiId: String): Double
}

/**
 * DAO for user votes on contributed facts.
 */
@Dao
interface FactVoteDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(vote: FactVoteEntity)

    @Delete
    suspend fun delete(vote: FactVoteEntity)

    @Query("DELETE FROM fact_votes WHERE fact_id = :factId AND user_id = :userId")
    suspend fun deleteVote(factId: String, userId: String)

    @Query("SELECT * FROM fact_votes WHERE fact_id = :factId AND user_id = :userId")
    suspend fun getVote(factId: String, userId: String): FactVoteEntity?

    @Query("SELECT * FROM fact_votes WHERE fact_id = :factId")
    suspend fun getVotesForFact(factId: String): List<FactVoteEntity>

    @Query("SELECT * FROM fact_votes WHERE user_id = :userId ORDER BY created_at DESC")
    suspend fun getVotesByUser(userId: String): List<FactVoteEntity>

    @Query("SELECT COUNT(*) FROM fact_votes WHERE fact_id = :factId AND vote_type = 'UPVOTE'")
    suspend fun getUpvoteCount(factId: String): Int

    @Query("SELECT COUNT(*) FROM fact_votes WHERE fact_id = :factId AND vote_type = 'DOWNVOTE'")
    suspend fun getDownvoteCount(factId: String): Int
}
