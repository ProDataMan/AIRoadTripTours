package com.airoadtrip.data.usage

import android.util.Log
import com.airoadtrip.core.models.APIService
import com.airoadtrip.core.models.ApiUsageEvent
import com.airoadtrip.data.db.dao.ApiUsageDao
import com.airoadtrip.data.db.entity.ApiUsageEventEntity
import com.airoadtrip.domain.service.UsageTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [UsageTracker] backed by the Room usage ledger.
 *
 * Writes happen on a background scope so recording never slows down or breaks the
 * call being recorded.
 */
@Singleton
class RoomUsageTracker @Inject constructor(
    private val apiUsageDao: ApiUsageDao
) : UsageTracker {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var activeTourId: String? = null

    @Volatile
    private var activeTourRunId: String? = null

    override fun record(event: ApiUsageEvent) {
        val attributed = event.copy(
            tourId = event.tourId ?: activeTourId,
            tourRunId = event.tourRunId ?: activeTourRunId
        )

        if (attributed.costUsd > 0 || attributed.savedUsd > 0) {
            Log.d(
                TAG,
                "${attributed.service.name} ${attributed.operation}: " +
                    if (attributed.cacheHit) "cache hit, saved $${"%.5f".format(attributed.savedUsd)}"
                    else "$${"%.5f".format(attributed.costUsd)}"
            )
        }

        scope.launch {
            try {
                apiUsageDao.insert(ApiUsageEventEntity.fromDomain(attributed))
            } catch (e: Exception) {
                Log.e(TAG, "Failed to record usage event", e)
            }
        }
    }

    override fun setActiveTour(tourId: String?, tourRunId: String?) {
        activeTourId = tourId
        activeTourRunId = tourRunId
    }

    override suspend fun costSince(sinceMillis: Long, service: APIService?): Double =
        withContext(Dispatchers.IO) {
            try {
                if (service == null) {
                    apiUsageDao.getCostSince(sinceMillis)
                } else {
                    apiUsageDao.getCostSinceForService(sinceMillis, service.name)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to read spend", e)
                0.0
            }
        }

    companion object {
        private const val TAG = "UsageTracker"
    }
}
