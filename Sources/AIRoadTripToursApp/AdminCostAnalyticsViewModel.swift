import SwiftUI
import Combine
import AIRoadTripToursCore

/// View model for admin cost analytics screen.
@MainActor
@Observable
public final class AdminCostAnalyticsViewModel {
    // MARK: - Published Properties

    public var narrations: [POINarration] = []
    public var isLoading: Bool = false

    // AI Cost Data
    public var totalCost: Double = 0.0
    public var averageCost: Double = 0.0
    public var costByModel: [(model: String, count: Int, cost: Double)] = []
    public var mostExpensiveNarrations: [POINarration] = []

    // Places API Costs (estimated from POI counts)
    public var totalPlacesCost: Double = 0.0
    public var placesSearchCost: Double = 0.0
    public var placesDetailsCost: Double = 0.0
    public var placesPhotosCost: Double = 0.0

    // Navigation Costs (estimated from tour data)
    public var totalNavigationCost: Double = 0.0
    public var directionsCost: Double = 0.0
    public var distanceMatrixCost: Double = 0.0
    public var geocodingCost: Double = 0.0
    public var mapLoadsCost: Double = 0.0

    // Grand Total
    public var grandTotalCost: Double = 0.0

    // Date Range Filtering
    public var startDate: Date?
    public var endDate: Date?

    // Services
    private let narrationStorage: NarrationStorage
    private let tourStorage: TourStorage
    public let costMonitoringService: CostMonitoringService
    public let costReportExporter: CostReportExporter

    // MARK: - Initialization

    public init(
        narrationStorage: NarrationStorage = NarrationStorage(),
        tourStorage: TourStorage = TourStorage(),
        costMonitoringService: CostMonitoringService = CostMonitoringService(),
        costReportExporter: CostReportExporter = CostReportExporter()
    ) {
        self.narrationStorage = narrationStorage
        self.tourStorage = tourStorage
        self.costMonitoringService = costMonitoringService
        self.costReportExporter = costReportExporter
    }

    // MARK: - Public Methods

    /// Loads all cost analytics data.
    public func loadAllAnalytics() {
        isLoading = true
        defer { isLoading = false }

        // Load narrations
        narrations = narrationStorage.loadNarrations()

        // Apply date filtering
        if let start = startDate, let end = endDate {
            narrations = narrations.filter { narration in
                narration.generatedAt >= start && narration.generatedAt <= end
            }
        }

        // Calculate AI costs
        calculateAICosts()

        // Calculate Places and Navigation costs
        calculatePlacesAndNavigationCosts()

        // Calculate grand total
        grandTotalCost = totalCost + totalPlacesCost + totalNavigationCost

        // Check cost thresholds
        costMonitoringService.checkCosts(
            aiCost: totalCost,
            placesCost: totalPlacesCost,
            navigationCost: totalNavigationCost,
            totalCost: grandTotalCost
        )
    }

    /// Sets date range filter.
    public func setDateRange(start: Date?, end: Date?) {
        startDate = start
        endDate = end
        loadAllAnalytics()
    }

    /// Clears date range filter.
    public func clearDateRange() {
        startDate = nil
        endDate = nil
        loadAllAnalytics()
    }

    /// Exports cost report to CSV.
    public func exportCostReport(to directory: URL) throws -> URL {
        try costReportExporter.exportToCSV(
            narrations: narrations,
            costByModel: costByModel,
            totalAICost: totalCost,
            totalPlacesCost: totalPlacesCost,
            totalNavigationCost: totalNavigationCost,
            grandTotalCost: grandTotalCost,
            startDate: startDate,
            endDate: endDate,
            outputDirectory: directory
        )
    }

    /// Dismisses a cost alert.
    public func dismissAlert(id: String) {
        costMonitoringService.dismissAlert(id: id)
    }

    // MARK: - Private Methods

    private func calculateAICosts() {
        // Total cost
        totalCost = narrations.reduce(0) { $0 + $1.totalCost }

        // Average cost
        averageCost = narrations.isEmpty ? 0 : totalCost / Double(narrations.count)

        // Cost by model
        let grouped = Dictionary(grouping: narrations, by: { $0.modelUsed ?? "unknown" })
        costByModel = grouped.map { model, narrations in
            (
                model: model,
                count: narrations.count,
                cost: narrations.reduce(0) { $0 + $1.totalCost }
            )
        }.sorted { $0.cost > $1.cost }

        // Most expensive narrations
        mostExpensiveNarrations = narrations.sorted { $0.totalCost > $1.totalCost }.prefix(10).map { $0 }
    }

    private func calculatePlacesAndNavigationCosts() {
        // Load tours
        let tours = tourStorage.loadTours()

        // Filter tours by date if needed
        var filteredTours = tours
        if let start = startDate, let end = endDate {
            filteredTours = tours.filter { tour in
                tour.createdAt >= start && tour.createdAt <= end
            }
        }

        // Estimate Places API costs
        // Assuming each POI required:
        // - 1 place search request ($0.032)
        // - 1 place details request ($0.017)
        // - 1-2 photo requests ($0.007 each)

        let uniquePOICount = Set(filteredTours.flatMap { $0.waypoints.compactMap { $0.poiId } }).count

        placesSearchCost = Double(uniquePOICount) * APIServicePricing.GoogleMaps.placeSearchPerRequest
        placesDetailsCost = Double(uniquePOICount) * APIServicePricing.GoogleMaps.placeDetailsBasicPerRequest
        placesPhotosCost = Double(uniquePOICount) * APIServicePricing.GoogleMaps.placePhotoPerRequest * 1.5 // Average 1.5 photos

        totalPlacesCost = placesSearchCost + placesDetailsCost + placesPhotosCost

        // Estimate Navigation costs
        // Assuming each tour required:
        // - 1 directions request per waypoint pair ($0.01 with waypoints)
        // - 1 distance matrix call for optimization ($0.005 per element)
        // - Occasional geocoding ($0.005 per request)
        // - Multiple map loads ($0.007 per load)

        let totalWaypoints = filteredTours.reduce(0) { $0 + $1.waypoints.count }

        directionsCost = Double(filteredTours.count) * APIServicePricing.GoogleMaps.directionsAdvancedPerRequest
        distanceMatrixCost = Double(totalWaypoints) * APIServicePricing.GoogleMaps.distanceMatrixPerElement * 0.5 // 50% of waypoints
        geocodingCost = Double(filteredTours.count) * APIServicePricing.GoogleMaps.geocodingPerRequest * 2 // 2 geocoding calls per tour
        mapLoadsCost = Double(filteredTours.count) * APIServicePricing.GoogleMaps.dynamicMapsPerLoad * 5 // 5 map loads per tour

        totalNavigationCost = directionsCost + distanceMatrixCost + geocodingCost + mapLoadsCost
    }
}
