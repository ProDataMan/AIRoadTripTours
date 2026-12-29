package com.airoadtrip.domain.service

import com.airoadtrip.core.models.ApiUsageEvent
import com.airoadtrip.core.models.POINarration
import com.airoadtrip.core.models.Tour
import com.airoadtrip.core.models.UsageBreakdownRow
import com.airoadtrip.core.models.UsageReport
import com.airoadtrip.domain.model.ModelCostInfo
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Service for exporting cost analytics to various formats.
 */
@Singleton
class CostReportExporter @Inject constructor() {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    private val currencyFormat = java.text.NumberFormat.getCurrencyInstance(Locale.US)

    /**
     * Exports comprehensive cost analytics to CSV format.
     */
    fun exportToCSV(
        narrations: List<POINarration>,
        tours: List<Tour>,
        costByModel: List<ModelCostInfo>,
        totalAICost: Double,
        totalPlacesCost: Double,
        totalNavigationCost: Double,
        grandTotalCost: Double,
        startDate: Long? = null,
        endDate: Long? = null,
        outputDir: File,
        usageReport: UsageReport? = null,
        usageEvents: List<ApiUsageEvent> = emptyList()
    ): File {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val reportFile = File(outputDir, "cost_analytics_$timestamp.csv")

        reportFile.bufferedWriter().use { writer ->
            // Header
            writer.write("Cost Analytics Report\n")
            writer.write("Generated: ${dateFormat.format(Date())}\n")

            if (startDate != null && endDate != null) {
                writer.write("Date Range: ${dateFormat.format(Date(startDate))} - ${dateFormat.format(Date(endDate))}\n")
            } else {
                writer.write("Date Range: All Time\n")
            }
            writer.write("\n")

            // Summary Section
            writer.write("=== COST SUMMARY ===\n")
            writer.write("Category,Cost\n")
            writer.write("AI Narrations,${currencyFormat.format(totalAICost)}\n")
            writer.write("Places API,${currencyFormat.format(totalPlacesCost)}\n")
            writer.write("Navigation,${currencyFormat.format(totalNavigationCost)}\n")
            writer.write("Grand Total,${currencyFormat.format(grandTotalCost)}\n")
            writer.write("Recommended Price (4x),${currencyFormat.format(grandTotalCost * 4)}\n")
            writer.write("\n")

            // AI Model Breakdown
            writer.write("=== AI MODEL COSTS ===\n")
            writer.write("Model,Narration Count,Total Cost,Total Tokens,Average Cost\n")
            costByModel.forEach { model ->
                writer.write("\"${model.modelName}\",${model.narrationCount},${currencyFormat.format(model.totalCost)},${model.totalTokens},${currencyFormat.format(model.averageCost)}\n")
            }
            writer.write("\n")

            // Narrations Detail
            writer.write("=== NARRATION DETAILS ===\n")
            writer.write("POI Name,Model,Total Cost,Summary Cost,Detail Cost,Total Tokens,Input Tokens,Output Tokens,Usage Count,Version,Generated At\n")
            narrations.sortedByDescending { it.totalCost }.forEach { narration ->
                writer.write("\"${narration.poiName}\",\"${narration.modelUsed ?: "unknown"}\",${currencyFormat.format(narration.totalCost)},${currencyFormat.format(narration.summaryCost)},${currencyFormat.format(narration.detailCost)},${narration.totalTokens},${narration.summaryInputTokens + narration.detailInputTokens},${narration.summaryOutputTokens + narration.detailOutputTokens},${narration.usageCount},${narration.version},${dateFormat.format(narration.generatedAt)}\n")
            }
            writer.write("\n")

            // Tour Costs
            writer.write("=== TOUR COSTS ===\n")
            writer.write("Tour ID,Name,POI Count,Places Cost,Navigation Cost,AI Cost,Total Cost,Created At\n")
            tours.sortedByDescending { it.totalCost() }.forEach { tour ->
                val placesTotalCost = tour.pois.sumOf { it.placesApiCost.totalCost }
                writer.write("\"${tour.id}\",\"${tour.name}\",${tour.poiCount()},${currencyFormat.format(placesTotalCost)},${currencyFormat.format(tour.navigationCost.totalCost)},${currencyFormat.format(tour.totalNarrationCost)},${currencyFormat.format(tour.totalCost())},${dateFormat.format(Date(tour.createdAt))}\n")
            }

            usageReport?.let { writeUsageSections(writer, it) }
            if (usageEvents.isNotEmpty()) writeLedger(writer, usageEvents)
        }

        return reportFile
    }

    /**
     * Exports narrations to CSV format.
     */
    fun exportNarrationsToCSV(
        narrations: List<POINarration>,
        outputDir: File
    ): File {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val reportFile = File(outputDir, "narrations_$timestamp.csv")

        reportFile.bufferedWriter().use { writer ->
            writer.write("POI Name,Model,Total Cost,Summary Cost,Detail Cost,Total Tokens,Input Tokens,Output Tokens,Usage Count,Version,Generated At\n")

            narrations.sortedByDescending { it.totalCost }.forEach { narration ->
                writer.write("\"${narration.poiName}\",\"${narration.modelUsed ?: "unknown"}\",${currencyFormat.format(narration.totalCost)},${currencyFormat.format(narration.summaryCost)},${currencyFormat.format(narration.detailCost)},${narration.totalTokens},${narration.summaryInputTokens + narration.detailInputTokens},${narration.summaryOutputTokens + narration.detailOutputTokens},${narration.usageCount},${narration.version},${dateFormat.format(narration.generatedAt)}\n")
            }
        }

        return reportFile
    }

    /**
     * Exports tours to CSV format.
     */
    fun exportToursToCSV(
        tours: List<Tour>,
        outputDir: File
    ): File {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val reportFile = File(outputDir, "tours_$timestamp.csv")

        reportFile.bufferedWriter().use { writer ->
            writer.write("Tour ID,Name,POI Count,Distance,Duration,Places Cost,Navigation Cost,AI Cost,Total Cost,Created At\n")

            tours.sortedByDescending { it.totalCost() }.forEach { tour ->
                val placesTotalCost = tour.pois.sumOf { it.placesApiCost.totalCost }
                writer.write("\"${tour.id}\",\"${tour.name}\",${tour.poiCount()},${tour.formattedDistance()},${tour.formattedDuration()},${currencyFormat.format(placesTotalCost)},${currencyFormat.format(tour.navigationCost.totalCost)},${currencyFormat.format(tour.totalNarrationCost)},${currencyFormat.format(tour.totalCost())},${dateFormat.format(Date(tour.createdAt))}\n")
            }
        }

        return reportFile
    }

    /**
     * Writes ledger-based breakdowns. Costs use plain decimals (not currency rounding)
     * so per-call amounts like $0.0032 survive into spreadsheets.
     */
    private fun writeUsageSections(writer: java.io.Writer, report: UsageReport) {
        writer.write("\n=== SPEND SUMMARY (usage ledger) ===\n")
        writer.write("Total Cost USD,Saved by Caches USD,Paid Calls,Cache Hits,Cache Hit Rate\n")
        writer.write("${usd(report.totalCostUsd)},${usd(report.totalSavedUsd)},${report.totalCalls},${report.totalCacheHits},${"%.1f".format(report.cacheHitRate * 100)}%\n")

        writeBreakdown(writer, "SPEND BY GROUP", report.byGroup)
        writeBreakdown(writer, "SPEND BY SERVICE", report.byService)
        writeBreakdown(writer, "SPEND BY OPERATION", report.byOperation)
        writeBreakdown(writer, "TOP POIS BY SPEND", report.topPois)
        writeBreakdown(writer, "SPEND BY TOUR RUN", report.byTourRun)

        writer.write("\n=== SPEND BY DAY ===\n")
        writer.write("Day,Cost USD,Saved USD,Calls\n")
        report.byDay.forEach { day ->
            writer.write("${day.day},${usd(day.costUsd)},${usd(day.savedUsd)},${day.calls}\n")
        }
    }

    private fun writeBreakdown(writer: java.io.Writer, title: String, rows: List<UsageBreakdownRow>) {
        writer.write("\n=== $title ===\n")
        writer.write("Key,Label,Calls,Cost USD,Cache Hits,Saved USD,Cache Hit Rate\n")
        rows.forEach { row ->
            writer.write("${csv(row.key)},${csv(row.label)},${row.calls},${usd(row.costUsd)},${row.cacheHits},${usd(row.savedUsd)},${"%.1f".format(row.cacheHitRate * 100)}%\n")
        }
    }

    /**
     * Writes every ledger row - the raw data for pivot tables and custom reports.
     */
    private fun writeLedger(writer: java.io.Writer, events: List<ApiUsageEvent>) {
        writer.write("\n=== USAGE LEDGER (every call and cache hit) ===\n")
        writer.write("Timestamp,Service,Group,Operation,Cost USD,Cache Hit,Saved USD,Requests,Input Tokens,Output Tokens,Characters,Model,POI ID,Tour ID,Tour Run ID,Success,Duration ms,Detail\n")
        events.forEach { e ->
            writer.write(
                listOf(
                    dateFormat.format(Date(e.timestamp)),
                    e.service.name,
                    e.service.group,
                    csv(e.operation),
                    usd(e.costUsd),
                    e.cacheHit.toString(),
                    usd(e.savedUsd),
                    e.requestCount.toString(),
                    e.inputTokens.toString(),
                    e.outputTokens.toString(),
                    e.characters.toString(),
                    csv(e.model),
                    csv(e.poiId),
                    csv(e.tourId),
                    csv(e.tourRunId),
                    e.success.toString(),
                    e.durationMs.toString(),
                    csv(e.detail)
                ).joinToString(",") + "\n"
            )
        }
    }

    private fun usd(value: Double): String = String.format(Locale.US, "%.6f", value)

    private fun csv(value: String?): String = "\"${(value ?: "").replace("\"", "\"\"")}\""
}
