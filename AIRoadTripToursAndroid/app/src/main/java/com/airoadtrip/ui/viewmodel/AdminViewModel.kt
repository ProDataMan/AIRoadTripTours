package com.airoadtrip.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.airoadtrip.core.models.CostSummary
import com.airoadtrip.core.models.POINarration
import com.airoadtrip.core.models.Tour
import com.airoadtrip.core.utils.Result
import com.airoadtrip.domain.model.ModelCostInfo
import com.airoadtrip.data.repository.NarrationRepositoryImpl
import com.airoadtrip.domain.repository.TourRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.airoadtrip.core.models.UsageOperation
import com.airoadtrip.core.models.UsageReport
import com.airoadtrip.data.usage.UsageReportRepository
import javax.inject.Inject

/**
 * ViewModel for admin cost analytics screen.
 * Provides comprehensive cost tracking data for AI narrations, Places API, and Navigation.
 */
@HiltViewModel
class AdminViewModel @Inject constructor(
    private val narrationRepository: NarrationRepositoryImpl,
    private val tourRepository: TourRepository,
    private val costReportExporter: com.airoadtrip.domain.service.CostReportExporter,
    private val costMonitoringService: com.airoadtrip.domain.service.CostMonitoringService,
    private val usageReportRepository: UsageReportRepository
) : ViewModel() {

    // Full ledger-based report (every API call and cache hit)
    private val _usageReport = MutableStateFlow(UsageReport.EMPTY)
    val usageReport: StateFlow<UsageReport> = _usageReport.asStateFlow()

    private val _allNarrations = MutableStateFlow<List<POINarration>>(emptyList())
    val allNarrations: StateFlow<List<POINarration>> = _allNarrations.asStateFlow()

    private val _allTours = MutableStateFlow<List<Tour>>(emptyList())
    val allTours: StateFlow<List<Tour>> = _allTours.asStateFlow()

    private val _totalCost = MutableStateFlow(0.0)
    val totalCost: StateFlow<Double> = _totalCost.asStateFlow()

    private val _averageCost = MutableStateFlow(0.0)
    val averageCost: StateFlow<Double> = _averageCost.asStateFlow()

    private val _costByModel = MutableStateFlow<List<ModelCostInfo>>(emptyList())
    val costByModel: StateFlow<List<ModelCostInfo>> = _costByModel.asStateFlow()

    private val _mostExpensiveNarrations = MutableStateFlow<List<POINarration>>(emptyList())
    val mostExpensiveNarrations: StateFlow<List<POINarration>> = _mostExpensiveNarrations.asStateFlow()

    // Places API costs
    private val _totalPlacesCost = MutableStateFlow(0.0)
    val totalPlacesCost: StateFlow<Double> = _totalPlacesCost.asStateFlow()

    private val _placesSearchCost = MutableStateFlow(0.0)
    val placesSearchCost: StateFlow<Double> = _placesSearchCost.asStateFlow()

    private val _placesDetailsCost = MutableStateFlow(0.0)
    val placesDetailsCost: StateFlow<Double> = _placesDetailsCost.asStateFlow()

    private val _placesPhotosCost = MutableStateFlow(0.0)
    val placesPhotosCost: StateFlow<Double> = _placesPhotosCost.asStateFlow()

    // Navigation costs
    private val _totalNavigationCost = MutableStateFlow(0.0)
    val totalNavigationCost: StateFlow<Double> = _totalNavigationCost.asStateFlow()

    private val _directionsCost = MutableStateFlow(0.0)
    val directionsCost: StateFlow<Double> = _directionsCost.asStateFlow()

    private val _distanceMatrixCost = MutableStateFlow(0.0)
    val distanceMatrixCost: StateFlow<Double> = _distanceMatrixCost.asStateFlow()

    private val _geocodingCost = MutableStateFlow(0.0)
    val geocodingCost: StateFlow<Double> = _geocodingCost.asStateFlow()

    private val _mapLoadsCost = MutableStateFlow(0.0)
    val mapLoadsCost: StateFlow<Double> = _mapLoadsCost.asStateFlow()

    // Grand total
    private val _grandTotalCost = MutableStateFlow(0.0)
    val grandTotalCost: StateFlow<Double> = _grandTotalCost.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    // Date range filtering (null means "all time")
    private val _startDate = MutableStateFlow<Long?>(null)
    val startDate: StateFlow<Long?> = _startDate.asStateFlow()

    private val _endDate = MutableStateFlow<Long?>(null)
    val endDate: StateFlow<Long?> = _endDate.asStateFlow()

    // Cost monitoring
    val costAlerts = costMonitoringService.costAlerts
    val costThresholds = costMonitoringService.costThresholds

    init {
        loadAllAnalytics()
    }

    /**
     * Sets the date range filter and reloads analytics.
     */
    fun setDateRange(startDate: Long?, endDate: Long?) {
        _startDate.value = startDate
        _endDate.value = endDate
        loadAllAnalytics()
    }

    /**
     * Clears the date range filter and loads all-time analytics.
     */
    fun clearDateRange() {
        _startDate.value = null
        _endDate.value = null
        loadAllAnalytics()
    }

    /**
     * Loads all analytics data, optionally filtered by date range.
     */
    fun loadAllAnalytics() {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null

            try {
                val startDate = _startDate.value
                val endDate = _endDate.value

                // Load narrations (filtered or all)
                val narrations = if (startDate != null && endDate != null) {
                    when (val result = narrationRepository.getNarrationsInRange(startDate, endDate)) {
                        is Result.Success -> result.data
                        is Result.Error -> {
                            _errorMessage.value = "Failed to load narrations: ${result.exception.message}"
                            emptyList()
                        }
                        is Result.Loading -> emptyList()
                    }
                } else {
                    when (val result = narrationRepository.getAllNarrations()) {
                        is Result.Success -> result.data
                        is Result.Error -> {
                            _errorMessage.value = "Failed to load narrations: ${result.exception.message}"
                            emptyList()
                        }
                        is Result.Loading -> emptyList()
                    }
                }
                _allNarrations.value = narrations

                // Load all tours and filter by date if needed
                when (val result = tourRepository.getSavedTours()) {
                    is Result.Success -> {
                        val allTours = result.data
                        val filteredTours = if (startDate != null && endDate != null) {
                            allTours.filter { tour ->
                                tour.createdAt in startDate..endDate
                            }
                        } else {
                            allTours
                        }
                        _allTours.value = filteredTours
                    }
                    is Result.Error -> _errorMessage.value = "Failed to load tours: ${result.exception.message}"
                    is Result.Loading -> {}
                }

                // Every paid call is in the usage ledger; derive all service totals from it
                val report = usageReportRepository.buildReport(startDate, endDate)
                _usageReport.value = report
                applyLedgerTotals(report)

                // Average cost per POI narration (from the narration cache)
                _averageCost.value = if (narrations.isNotEmpty()) {
                    narrations.sumOf { it.totalCost } / narrations.size
                } else {
                    0.0
                }

                // Calculate cost by model from filtered narrations
                val modelCosts = narrations
                    .groupBy { it.modelUsed ?: "unknown" }
                    .map { (model, narrations) ->
                        ModelCostInfo(
                            modelName = model,
                            narrationCount = narrations.size,
                            totalCost = narrations.sumOf { it.totalCost },
                            totalTokens = narrations.sumOf { it.totalTokens },
                            averageCost = narrations.sumOf { it.totalCost } / narrations.size
                        )
                    }
                _costByModel.value = modelCosts

                // Get most expensive narrations from filtered set
                _mostExpensiveNarrations.value = narrations
                    .sortedByDescending { it.totalCost }
                    .take(10)


                // Check cost thresholds and generate alerts
                costMonitoringService.checkCosts(
                    aiCost = _totalCost.value,
                    placesCost = _totalPlacesCost.value,
                    navigationCost = _totalNavigationCost.value,
                    totalCost = _grandTotalCost.value
                )

            } catch (e: Exception) {
                _errorMessage.value = "Error loading analytics: ${e.message}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Fills the per-service cost figures from the usage ledger.
     */
    private fun applyLedgerTotals(report: UsageReport) {
        _totalCost.value = report.costForGroup("AI")

        _placesSearchCost.value = report.costForOperation(UsageOperation.PLACES_NEARBY) +
            report.costForOperation(UsageOperation.PLACES_TEXT) +
            report.costForOperation(UsageOperation.PLACES_AUTOCOMPLETE)
        _placesDetailsCost.value = report.costForOperation(UsageOperation.PLACES_DETAILS)
        _placesPhotosCost.value = report.costForOperation(UsageOperation.PLACES_PHOTO)
        _totalPlacesCost.value = report.costForGroup("Places")

        _directionsCost.value = report.costForOperation(UsageOperation.DIRECTIONS)
        _distanceMatrixCost.value = report.costForOperation(UsageOperation.DISTANCE_MATRIX)
        _geocodingCost.value = report.costForOperation(UsageOperation.GEOCODING)
        _mapLoadsCost.value = 0.0 // Native Maps SDK loads are free
        _totalNavigationCost.value = report.costForGroup("Navigation")

        _grandTotalCost.value = report.totalCostUsd
    }

    /**
     * Gets cost summary for a date range.
     */
    suspend fun getCostSummary(startDate: Long, endDate: Long): CostSummary? {
        return when (val result = narrationRepository.getCostSummary(startDate, endDate)) {
            is Result.Success -> result.data
            is Result.Error -> null
            is Result.Loading -> null
        }
    }

    /**
     * Calculates recommended pricing with 4x margin.
     */
    fun recommendedPrice(): Double {
        return _grandTotalCost.value * 4.0
    }

    /**
     * Calculates average cost per tour.
     */
    fun averageCostPerTour(): Double {
        val tourCount = _allTours.value.size
        return if (tourCount > 0) _grandTotalCost.value / tourCount else 0.0
    }

    /**
     * Exports cost analytics to CSV file.
     * Returns the file path or null if export failed.
     */
    suspend fun exportCostReport(outputDir: java.io.File): java.io.File? {
        return try {
            costReportExporter.exportToCSV(
                narrations = _allNarrations.value,
                tours = _allTours.value,
                costByModel = _costByModel.value,
                totalAICost = _totalCost.value,
                totalPlacesCost = _totalPlacesCost.value,
                totalNavigationCost = _totalNavigationCost.value,
                grandTotalCost = _grandTotalCost.value,
                startDate = _startDate.value,
                endDate = _endDate.value,
                outputDir = outputDir,
                usageReport = _usageReport.value,
                usageEvents = usageReportRepository.getEvents(_startDate.value, _endDate.value)
            )
        } catch (e: Exception) {
            _errorMessage.value = "Failed to export report: ${e.message}"
            null
        }
    }

    /**
     * Updates a cost threshold.
     */
    fun updateThreshold(thresholdId: String, newThreshold: Double? = null, enabled: Boolean? = null) {
        costMonitoringService.updateThreshold(thresholdId, newThreshold, enabled)
    }

    /**
     * Dismisses a cost alert.
     */
    fun dismissAlert(alertId: String) {
        costMonitoringService.dismissAlert(alertId)
    }

    /**
     * Clears all cost alerts.
     */
    fun clearAllAlerts() {
        costMonitoringService.clearAlerts()
    }
}
