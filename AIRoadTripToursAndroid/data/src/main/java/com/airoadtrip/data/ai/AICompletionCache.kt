package com.airoadtrip.data.ai

import android.util.Log
import com.airoadtrip.core.models.AIGenerationResult
import com.airoadtrip.core.models.APIService
import com.airoadtrip.core.models.ApiUsageEvent
import com.airoadtrip.data.db.dao.ApiResponseCacheDao
import com.airoadtrip.data.db.entity.ApiResponseCacheEntity
import com.airoadtrip.domain.service.UsageTracker
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Prompt-level cache and cost recorder shared by all AI providers.
 *
 * Every completion goes through [getOrGenerate] (cached) or [record] (uncached), so
 * every AI call lands in the usage ledger with its token cost, and identical prompts -
 * the same tour introduction, the same POI description - are only paid for once.
 */
@Singleton
class AICompletionCache @Inject constructor(
    private val cacheDao: ApiResponseCacheDao,
    private val usageTracker: UsageTracker
) {

    /**
     * Returns a cached completion for this exact prompt, or generates and caches one.
     *
     * @param operation Ledger operation (see UsageOperation)
     * @param service Provider being billed
     * @param model Model name requested (part of the cache key)
     * @param systemPrompt System prompt (part of the cache key)
     * @param prompt User prompt (part of the cache key)
     * @param maxTokens Token limit (part of the cache key)
     * @param poiId POI the call is about, for per-POI cost attribution
     * @param generate Performs the real API call
     */
    suspend fun getOrGenerate(
        operation: String,
        service: APIService,
        model: String,
        systemPrompt: String,
        prompt: String,
        maxTokens: Int,
        poiId: String? = null,
        generate: suspend () -> AIGenerationResult
    ): String {
        val cacheKey = cacheKey(model, systemPrompt, prompt, maxTokens)
        val now = System.currentTimeMillis()

        val cached = try {
            cacheDao.get(cacheKey, minCreatedAt = now - CACHE_TTL_MILLIS)
        } catch (e: Exception) {
            Log.w(TAG, "AI cache read failed", e)
            null
        }

        if (cached != null) {
            try {
                cacheDao.recordHit(cacheKey, now)
            } catch (e: Exception) {
                Log.w(TAG, "AI cache hit update failed", e)
            }
            usageTracker.record(
                ApiUsageEvent(
                    service = service,
                    operation = operation,
                    cacheHit = true,
                    savedUsd = cached.costUsd,
                    model = cached.model,
                    poiId = poiId
                )
            )
            return cached.responseText
        }

        val result = record(operation, service, poiId, generate)

        try {
            cacheDao.put(
                ApiResponseCacheEntity(
                    cacheKey = cacheKey,
                    operation = operation,
                    responseText = result.text,
                    model = result.modelUsed,
                    costUsd = result.cost,
                    createdAt = now,
                    lastHitAt = now,
                    hitCount = 0
                )
            )
        } catch (e: Exception) {
            Log.w(TAG, "AI cache write failed", e)
        }

        return result.text
    }

    /**
     * Performs an uncached AI call and records its token cost (or failure) in the ledger.
     */
    suspend fun record(
        operation: String,
        service: APIService,
        poiId: String? = null,
        generate: suspend () -> AIGenerationResult
    ): AIGenerationResult {
        val startTime = System.currentTimeMillis()
        val result = try {
            generate()
        } catch (e: Exception) {
            usageTracker.record(
                ApiUsageEvent(
                    service = service,
                    operation = operation,
                    success = false,
                    poiId = poiId,
                    durationMs = System.currentTimeMillis() - startTime,
                    detail = e.message?.take(200)
                )
            )
            throw e
        }

        usageTracker.record(
            ApiUsageEvent(
                service = service,
                operation = operation,
                costUsd = result.cost,
                inputTokens = result.inputTokens,
                outputTokens = result.outputTokens,
                model = result.modelUsed,
                poiId = poiId,
                durationMs = System.currentTimeMillis() - startTime,
                detail = if (com.airoadtrip.core.models.AIModelPricing.isKnownModel(result.modelUsed)) {
                    null
                } else {
                    "Unpriced model - cost estimated"
                }
            )
        )
        return result
    }

    private fun cacheKey(model: String, systemPrompt: String, prompt: String, maxTokens: Int): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$model|$maxTokens|$systemPrompt|$prompt".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val TAG = "AICompletionCache"

        /** POI facts don't change quickly; reuse identical-prompt answers for 30 days. */
        val CACHE_TTL_MILLIS = TimeUnit.DAYS.toMillis(30)
    }
}
