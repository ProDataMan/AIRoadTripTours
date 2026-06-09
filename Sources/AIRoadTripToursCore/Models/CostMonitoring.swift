import Foundation

/// Cost threshold for monitoring API spending.
public struct CostThreshold: Codable, Identifiable, Sendable {
    public let id: String
    public let name: String
    public let category: String // AI, Places, Navigation, Total
    public let threshold: Double
    public let period: Period
    public let enabled: Bool

    public enum Period: String, Codable, Sendable {
        case daily = "Daily"
        case weekly = "Weekly"
        case monthly = "Monthly"
    }

    public init(
        id: String,
        name: String,
        category: String,
        threshold: Double,
        period: Period,
        enabled: Bool = true
    ) {
        self.id = id
        self.name = name
        self.category = category
        self.threshold = threshold
        self.period = period
        self.enabled = enabled
    }
}

/// Alert triggered when cost threshold is exceeded.
public struct CostAlert: Codable, Identifiable, Sendable {
    public let id: String
    public let thresholdId: String
    public let thresholdName: String
    public let category: String
    public let threshold: Double
    public let actualCost: Double
    public let percentOver: Double
    public let triggeredAt: Date
    public let severity: Severity

    public enum Severity: String, Codable, Sendable {
        case low = "Low"
        case medium = "Medium"
        case high = "High"
        case critical = "Critical"
    }

    public init(
        id: String,
        thresholdId: String,
        thresholdName: String,
        category: String,
        threshold: Double,
        actualCost: Double,
        percentOver: Double,
        triggeredAt: Date = Date(),
        severity: Severity
    ) {
        self.id = id
        self.thresholdId = thresholdId
        self.thresholdName = thresholdName
        self.category = category
        self.threshold = threshold
        self.actualCost = actualCost
        self.percentOver = percentOver
        self.triggeredAt = triggeredAt
        self.severity = severity
    }

    /// Formatted alert message.
    public func message() -> String {
        let formatter = NumberFormatter()
        formatter.numberStyle = .currency
        formatter.currencyCode = "USD"

        let actualStr = formatter.string(from: NSNumber(value: actualCost)) ?? "$\(actualCost)"
        let thresholdStr = formatter.string(from: NSNumber(value: threshold)) ?? "$\(threshold)"

        return "\(thresholdName) exceeded: \(actualStr) (\(String(format: "%.1f", percentOver))% over \(thresholdStr) limit)"
    }
}

/// Service for monitoring API costs and triggering alerts.
@MainActor
public final class CostMonitoringService: ObservableObject {
    @Published public private(set) var costAlerts: [CostAlert] = []
    @Published public var costThresholds: [CostThreshold] = [
        CostThreshold(
            id: "ai_daily",
            name: "Daily AI Cost",
            category: "AI",
            threshold: 10.0,
            period: .daily,
            enabled: true
        ),
        CostThreshold(
            id: "places_daily",
            name: "Daily Places Cost",
            category: "Places",
            threshold: 5.0,
            period: .daily,
            enabled: true
        ),
        CostThreshold(
            id: "navigation_daily",
            name: "Daily Navigation Cost",
            category: "Navigation",
            threshold: 5.0,
            period: .daily,
            enabled: true
        ),
        CostThreshold(
            id: "total_daily",
            name: "Daily Total Cost",
            category: "Total",
            threshold: 20.0,
            period: .daily,
            enabled: true
        ),
        CostThreshold(
            id: "total_weekly",
            name: "Weekly Total Cost",
            category: "Total",
            threshold: 100.0,
            period: .weekly,
            enabled: true
        ),
        CostThreshold(
            id: "total_monthly",
            name: "Monthly Total Cost",
            category: "Total",
            threshold: 400.0,
            period: .monthly,
            enabled: true
        )
    ]

    public init() {}

    /// Checks costs against thresholds and generates alerts.
    public func checkCosts(
        aiCost: Double,
        placesCost: Double,
        navigationCost: Double,
        totalCost: Double
    ) {
        var newAlerts: [CostAlert] = []
        let now = Date()

        for threshold in costThresholds where threshold.enabled {
            let currentCost: Double
            switch threshold.category {
            case "AI":
                currentCost = aiCost
            case "Places":
                currentCost = placesCost
            case "Navigation":
                currentCost = navigationCost
            case "Total":
                currentCost = totalCost
            default:
                continue
            }

            if currentCost > threshold.threshold {
                let percentOver = ((currentCost - threshold.threshold) / threshold.threshold) * 100
                let severity: CostAlert.Severity
                if percentOver >= 50 {
                    severity = .critical
                } else if percentOver >= 20 {
                    severity = .high
                } else if percentOver >= 10 {
                    severity = .medium
                } else {
                    severity = .low
                }

                newAlerts.append(CostAlert(
                    id: "\(threshold.id)_\(Int(now.timeIntervalSince1970))",
                    thresholdId: threshold.id,
                    thresholdName: threshold.name,
                    category: threshold.category,
                    threshold: threshold.threshold,
                    actualCost: currentCost,
                    percentOver: percentOver,
                    triggeredAt: now,
                    severity: severity
                ))
            }
        }

        costAlerts = newAlerts
    }

    /// Dismisses a specific alert.
    public func dismissAlert(id: String) {
        costAlerts.removeAll { $0.id == id }
    }

    /// Clears all alerts.
    public func clearAllAlerts() {
        costAlerts.removeAll()
    }

    /// Updates a cost threshold.
    public func updateThreshold(_ threshold: CostThreshold) {
        if let index = costThresholds.firstIndex(where: { $0.id == threshold.id }) {
            costThresholds[index] = threshold
        }
    }
}
