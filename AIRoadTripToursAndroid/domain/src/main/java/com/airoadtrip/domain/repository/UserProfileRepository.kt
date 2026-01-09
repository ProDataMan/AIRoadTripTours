package com.airoadtrip.domain.repository

import com.airoadtrip.core.models.UserProfile
import com.airoadtrip.core.utils.Result
import kotlinx.coroutines.flow.Flow

interface UserProfileRepository {
    val profileFlow: Flow<UserProfile?>

    suspend fun getProfile(): Result<UserProfile>

    suspend fun saveProfile(profile: UserProfile): Result<Unit>

    suspend fun updateInterests(interests: List<String>): Result<Unit>

    suspend fun clearProfile(): Result<Unit>
}
