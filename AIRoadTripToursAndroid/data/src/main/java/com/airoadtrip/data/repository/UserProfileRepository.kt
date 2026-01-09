package com.airoadtrip.data.repository

import com.airoadtrip.core.models.UserInterest
import com.airoadtrip.core.models.UserProfile
import com.airoadtrip.core.utils.Result
import com.airoadtrip.data.cache.MemoryCache
import com.airoadtrip.domain.repository.UserProfileRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserProfileRepositoryImpl @Inject constructor(
    private val memoryCache: MemoryCache
) : UserProfileRepository {

    private val _profileFlow = MutableStateFlow<UserProfile?>(null)
    override val profileFlow: Flow<UserProfile?> = _profileFlow.asStateFlow()

    override suspend fun getProfile(): Result<UserProfile> = withContext(Dispatchers.IO) {
        _profileFlow.value?.let {
            return@withContext Result.Success(it)
        }

        memoryCache.get<UserProfile>(CACHE_KEY)?.let {
            _profileFlow.value = it
            return@withContext Result.Success(it)
        }

        Result.error(Exception("No profile found"))
    }

    override suspend fun saveProfile(profile: UserProfile): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            _profileFlow.value = profile
            memoryCache.put(CACHE_KEY, profile)
            Result.Success(Unit)
        } catch (e: Exception) {
            Result.error(Exception("Failed to save profile: ${e.message}", e))
        }
    }

    override suspend fun updateInterests(interests: List<String>): Result<Unit> = withContext(Dispatchers.IO) {
        val currentProfile = _profileFlow.value
            ?: return@withContext Result.error(Exception("No profile found"))

        val userInterests = interests.mapNotNull { interestString ->
            try {
                UserInterest.valueOf(interestString.uppercase().replace(" ", "_"))
            } catch (e: IllegalArgumentException) {
                null
            }
        }.toSet()

        val updatedProfile = currentProfile.copy(interests = userInterests)
        saveProfile(updatedProfile)
    }

    override suspend fun clearProfile(): Result<Unit> = withContext(Dispatchers.IO) {
        _profileFlow.value = null
        memoryCache.remove(CACHE_KEY)
        Result.Success(Unit)
    }

    companion object {
        private const val CACHE_KEY = "user_profile"
    }
}
