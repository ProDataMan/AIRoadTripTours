package com.airoadtrip.data.usage

import com.airoadtrip.core.models.ApiUsageEvent
import com.airoadtrip.domain.service.UsageTracker
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Records every HTTP call made through the shared OkHttpClient into the usage ledger,
 * priced by [ApiPriceBook].
 *
 * Responses served from OkHttp's cache are recorded as cache hits with the avoided
 * cost as savings. Failed calls are still recorded because Google bills most of them.
 */
@Singleton
class UsageTrackingInterceptor @Inject constructor(
    private val usageTracker: UsageTracker
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val url = request.url
        val priced = ApiPriceBook.classify(url.host, url.encodedPath) { url.queryParameter(it) }
            ?: return chain.proceed(request)

        val startTime = System.currentTimeMillis()
        val response = try {
            chain.proceed(request)
        } catch (e: Exception) {
            // Network failure before reaching the API: nothing billed
            usageTracker.record(
                ApiUsageEvent(
                    service = priced.service,
                    operation = priced.operation,
                    costUsd = 0.0,
                    requestCount = priced.requestCount,
                    success = false,
                    durationMs = System.currentTimeMillis() - startTime,
                    detail = e.javaClass.simpleName
                )
            )
            throw e
        }

        val servedFromCache = response.cacheResponse != null && response.networkResponse == null
        usageTracker.record(
            ApiUsageEvent(
                service = priced.service,
                operation = priced.operation,
                costUsd = if (servedFromCache) 0.0 else priced.costUsd,
                cacheHit = servedFromCache,
                savedUsd = if (servedFromCache) priced.costUsd else 0.0,
                requestCount = priced.requestCount,
                success = response.isSuccessful,
                durationMs = System.currentTimeMillis() - startTime,
                detail = if (response.isSuccessful) null else "HTTP ${response.code}"
            )
        )
        return response
    }
}
