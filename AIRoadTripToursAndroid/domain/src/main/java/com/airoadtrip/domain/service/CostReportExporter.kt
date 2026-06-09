package com.airoadtrip.domain.service

import com.airoadtrip.core.models.POINarration
import com.airoadtrip.core.models.Tour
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
        outputDir: File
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
}
