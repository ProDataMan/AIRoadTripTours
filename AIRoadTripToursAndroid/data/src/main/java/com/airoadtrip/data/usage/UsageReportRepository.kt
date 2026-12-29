package com.airoadtrip.data.usage

import com.airoadtrip.core.models.APIService
import com.airoadtrip.core.models.ApiUsageEvent
import com.airoadtrip.core.models.DailyUsageRow
import com.airoadtrip.core.models.UsageBreakdownRow
import com.airoadtrip.core.models.UsageReport
import com.airoadtrip.data.db.dao.ApiUsageDao
import com.airoadtrip.data.db.dao.POIDao
import com.airoadtrip.data.db.dao.TourRunDao
import com.airoadtrip.data.db.dao.UsageAggregate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Builds cost reports from the usage ledger.
 */
@Singleton
class UsageReportRepository @Inject constructor(
    private val apiUsageDao: ApiUsageDao,
    private val tourRunDao: TourRunDao,
    private val poiDao: POIDao
) {

    /**
     * Builds the full report for a period (null bounds mean all time).
     */
    suspend fun buildReport(startDate: Long?, endDate: Long?): UsageReport = withContext(Dispatchers.IO) {
        val start = startDate ?: 0L
        val end = endDate ?: Long.MAX_VALUE

        val byService = apiUsageDao.getUsageByService(start, end).map { aggregate ->
            aggregate.toRow(label = serviceOf(aggregate.key).displayName)
        }

        val byGroup = byService
            .groupBy { serviceOf(it.key).group }
            .map { (group, rows) ->
                UsageBreakdownRow(
                    key = group,
                    label = group,
                    calls = rows.sumOf { it.calls },
                    costUsd = rows.sumOf { it.costUsd },
                    cacheHits = rows.sumOf { it.cacheHits },
                    savedUsd = rows.sumOf { it.savedUsd }
                )
            }
            .sortedByDescending { it.costUsd }

        val byOperation = apiUsageDao.getUsageByOperation(start, end).map { it.toRow(label = it.key) }

        val topPois = apiUsageDao.getTopPois(start, end, TOP_POI_LIMIT).map { aggregate ->
            val name = try {
                poiDao.getById(aggregate.key)?.name
            } catch (e: Exception) {
                null
            }
            aggregate.toRow(label = name ?: aggregate.key)
        }

        val runFormat = SimpleDateFormat("MMM d, h:mm a", Locale.US)
        val byTourRun = apiUsageDao.getUsageByTourRun(start, end).map { aggregate ->
            val run = try {
                tourRunDao.getById(aggregate.key)
            } catch (e: Exception) {
                null
            }
            val label = run?.let { "${it.tourName} (${runFormat.format(Date(it.startedAt))})" } ?: aggregate.key
            aggregate.toRow(label = label)
        }

        val byDay = apiUsageDao.getUsageByDay(start, end).map {
            DailyUsageRow(day = it.day, costUsd = it.costUsd, savedUsd = it.savedUsd, calls = it.calls)
        }

        UsageReport(
            periodStart = startDate,
            periodEnd = endDate,
            totalCostUsd = byService.sumOf { it.costUsd },
            totalSavedUsd = byService.sumOf { it.savedUsd },
            totalCalls = byService.sumOf { it.calls },
            totalCacheHits = byService.sumOf { it.cacheHits },
            byGroup = byGroup,
            byService = byService,
            byOperation = byOperation,
            byDay = byDay,
            topPois = topPois,
            byTourRun = byTourRun
        )
    }

    /**
     * Raw ledger rows for a period, newest first (for CSV export).
     */
    suspend fun getEvents(startDate: Long?, endDate: Long?): List<ApiUsageEvent> = withContext(Dispatchers.IO) {
        apiUsageDao.getEventsInRange(startDate ?: 0L, endDate ?: Long.MAX_VALUE).map { it.toDomain() }
    }

    private fun UsageAggregate.toRow(label: String) = UsageBreakdownRow(
        key = key,
        label = label,
        calls = calls,
        costUsd = costUsd,
        cacheHits = cacheHits,
        savedUsd = savedUsd
    )

    private fun serviceOf(name: String): APIService = try {
        APIService.valueOf(name)
    } catch (e: IllegalArgumentException) {
        APIService.OTHER
    }

    companion object {
        private const val TOP_POI_LIMIT = 15
    }
}
