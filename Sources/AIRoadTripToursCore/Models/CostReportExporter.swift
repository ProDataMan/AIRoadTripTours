import Foundation

/// Service for exporting cost analytics to CSV format.
@MainActor
public final class CostReportExporter {
    private let currencyFormatter: NumberFormatter
    private let dateFormatter: DateFormatter

    public init() {
        self.currencyFormatter = NumberFormatter()
        currencyFormatter.numberStyle = .currency
        currencyFormatter.currencyCode = "USD"

        self.dateFormatter = DateFormatter()
        dateFormatter.dateStyle = .medium
        dateFormatter.timeStyle = .short
    }

    /// Exports cost analytics to CSV file.
    ///
    /// - Parameters:
    ///   - narrations: All narrations with cost data
    ///   - costByModel: Cost breakdown by AI model
    ///   - totalAICost: Total AI narration costs
    ///   - totalPlacesCost: Total Google Places API costs
    ///   - totalNavigationCost: Total Navigation API costs
    ///   - grandTotalCost: Total cost across all services
    ///   - startDate: Optional start date for filtering
    ///   - endDate: Optional end date for filtering
    ///   - outputDirectory: Directory to save the CSV file
    /// - Returns: URL of the created CSV file
    public func exportToCSV(
        narrations: [POINarration],
        costByModel: [(model: String, count: Int, cost: Double)],
        totalAICost: Double,
        totalPlacesCost: Double,
        totalNavigationCost: Double,
        grandTotalCost: Double,
        startDate: Date? = nil,
        endDate: Date? = nil,
        outputDirectory: URL
    ) throws -> URL {
        let timestamp = ISO8601DateFormatter().string(from: Date())
            .replacingOccurrences(of: ":", with: "-")
        let filename = "cost_analytics_\(timestamp).csv"
        let fileURL = outputDirectory.appendingPathComponent(filename)

        var csvContent = ""

        // Header
        csvContent += "Cost Analytics Report\n"
        csvContent += "Generated: \(dateFormatter.string(from: Date()))\n"

        if let start = startDate, let end = endDate {
            csvContent += "Period: \(dateFormatter.string(from: start)) - \(dateFormatter.string(from: end))\n"
        } else {
            csvContent += "Period: All Time\n"
        }

        csvContent += "\n=== COST SUMMARY ===\n"
        csvContent += "Service,Cost\n"
        csvContent += "AI Narrations,\(formatCurrency(totalAICost))\n"
        csvContent += "Places API,\(formatCurrency(totalPlacesCost))\n"
        csvContent += "Navigation,\(formatCurrency(totalNavigationCost))\n"
        csvContent += "Grand Total,\(formatCurrency(grandTotalCost))\n"
        csvContent += "Recommended Price (4x),\(formatCurrency(grandTotalCost * 4))\n"

        csvContent += "\n=== AI MODEL COSTS ===\n"
        csvContent += "Model,Narration Count,Total Cost\n"
        for modelInfo in costByModel {
            csvContent += "\"\(modelInfo.model)\",\(modelInfo.count),\(formatCurrency(modelInfo.cost))\n"
        }

        csvContent += "\n=== NARRATION DETAILS ===\n"
        csvContent += "POI Name,Model,Summary Cost,Detail Cost,Total Cost,Total Tokens,Usage Count,Version\n"

        for narration in narrations.sorted(by: { $0.totalCost > $1.totalCost }) {
            csvContent += "\"\(escapeCsvField(narration.poiName))\","
            csvContent += "\"\(narration.modelUsed ?? "unknown")\","
            csvContent += "\(formatCurrency(narration.summaryCost)),"
            csvContent += "\(formatCurrency(narration.detailCost)),"
            csvContent += "\(formatCurrency(narration.totalCost)),"
            csvContent += "\(narration.totalTokens),"
            csvContent += "\(narration.usageCount),"
            csvContent += "\(narration.version)\n"
        }

        // Write to file
        try csvContent.write(to: fileURL, atomically: true, encoding: .utf8)

        return fileURL
    }

    private func formatCurrency(_ value: Double) -> String {
        currencyFormatter.string(from: NSNumber(value: value)) ?? "$\(value)"
    }

    private func escapeCsvField(_ field: String) -> String {
        field.replacingOccurrences(of: "\"", with: "\"\"")
    }
}
