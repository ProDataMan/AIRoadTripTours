import SwiftUI
import AIRoadTripToursCore
#if canImport(UIKit)
import UIKit
#endif

/// Admin-only view for analyzing comprehensive API costs.
///
/// Displays:
/// - AI narration costs
/// - Places API costs (search, details, photos)
/// - Navigation costs (directions, distance matrix, geocoding, maps)
/// - Total cost breakdown by service
/// - Recommended pricing with 4x margin
@available(iOS 17.0, *)
public struct AdminCostAnalyticsView: View {
    @State private var viewModel = AdminCostAnalyticsViewModel()
    @State private var showStartDatePicker = false
    @State private var showEndDatePicker = false
    @State private var showShareSheet = false
    @State private var exportedFileURL: URL?

    private let currencyFormatter: NumberFormatter = {
        let formatter = NumberFormatter()
        formatter.numberStyle = .currency
        formatter.currencyCode = "USD"
        return formatter
    }()

    private let dateFormatter: DateFormatter = {
        let formatter = DateFormatter()
        formatter.dateStyle = .medium
        return formatter
    }()

    public init() {}

    public var body: some View {
        List {
            // Date Range Filter Section
            Section {
                dateRangeFilterCard
            }

            // Cost Alerts Section
            if !viewModel.costMonitoringService.costAlerts.isEmpty {
                Section("Cost Alerts") {
                    ForEach(viewModel.costMonitoringService.costAlerts) { alert in
                        costAlertCard(alert: alert)
                    }
                }
            }

            // Grand Total Summary
            Section {
                grandTotalCard
            }

            // AI Narration Costs
            Section("AI Narration Costs") {
                aiCostCard
            }

            // Places API Costs
            Section("Places API Costs") {
                placesApiCostCard
            }

            // Navigation Costs
            Section("Navigation API Costs") {
                navigationCostCard
            }

            // Model Usage Distribution
            if !viewModel.costByModel.isEmpty {
                Section("AI Model Usage") {
                    ForEach(viewModel.costByModel, id: \.model) { modelInfo in
                        HStack {
                            VStack(alignment: .leading) {
                                Text(modelInfo.model)
                                    .font(.body)
                                    .fontWeight(.semibold)
                                Text("\(modelInfo.count) narrations")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                            Spacer()
                            Text(modelInfo.cost, format: .currency(code: "USD"))
                                .font(.body)
                                .fontWeight(.bold)
                        }
                    }
                }
            }

            // Top Expensive Narrations
            if !viewModel.mostExpensiveNarrations.isEmpty {
                Section("Most Expensive Narrations") {
                    ForEach(viewModel.mostExpensiveNarrations) { narration in
                        NarrationCostRow(narration: narration)
                    }
                }
            }

            // Empty State
            if viewModel.narrations.isEmpty && viewModel.grandTotalCost == 0 {
                Section {
                    VStack(spacing: 16) {
                        Image(systemName: "info.circle")
                            .font(.system(size: 48))
                            .foregroundStyle(.secondary)
                        Text("No cost data available")
                            .font(.headline)
                            .foregroundStyle(.secondary)
                        Text("Generate some tours to see cost analytics")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 32)
                }
            }
        }
        .navigationTitle("Cost Analytics (Admin)")
        #if canImport(UIKit)
        .navigationBarTitleDisplayMode(.inline)
        #endif
        .toolbar {
            ToolbarItem(placement: .principal) {
                HStack {
                    Image(systemName: "exclamationmark.triangle.fill")
                        .foregroundStyle(.red)
                    Text("Admin Only")
                        .font(.headline)
                        .foregroundStyle(.red)
                }
            }

            #if canImport(UIKit)
            ToolbarItem(placement: .topBarTrailing) {
                HStack {
                    Button(action: { viewModel.loadAllAnalytics() }) {
                        Image(systemName: "arrow.clockwise")
                    }

                    Button(action: exportReport) {
                        Image(systemName: "square.and.arrow.up")
                    }
                }
            }
            #else
            ToolbarItem(placement: .automatic) {
                HStack {
                    Button(action: { viewModel.loadAllAnalytics() }) {
                        Image(systemName: "arrow.clockwise")
                    }

                    Button(action: exportReport) {
                        Image(systemName: "square.and.arrow.up")
                    }
                }
            }
            #endif
        }
        #if canImport(UIKit)
        .sheet(isPresented: $showShareSheet) {
            if let url = exportedFileURL {
                ShareSheet(items: [url])
            }
        }
        #endif
        .onAppear {
            viewModel.loadAllAnalytics()
        }
    }

    // MARK: - Date Range Filter Card

    private var dateRangeFilterCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text("Date Range Filter")
                    .font(.title3)
                    .fontWeight(.bold)
                Spacer()
                Image(systemName: "calendar")
            }

            Divider()

            if let start = viewModel.startDate, let end = viewModel.endDate {
                HStack {
                    VStack(alignment: .leading) {
                        Text("Showing data from:")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                        Text("\(dateFormatter.string(from: start)) - \(dateFormatter.string(from: end))")
                            .font(.body)
                            .fontWeight(.semibold)
                    }
                    Spacer()
                    Button(action: { viewModel.clearDateRange() }) {
                        Image(systemName: "xmark.circle.fill")
                            .foregroundStyle(.red)
                    }
                }
            } else {
                Text("Showing all-time data")
                    .font(.body)
                    .fontWeight(.semibold)
            }

            Divider()

            HStack(spacing: 8) {
                Button(action: { showStartDatePicker = true }) {
                    HStack {
                        Image(systemName: "calendar")
                        Text(viewModel.startDate.map { dateFormatter.string(from: $0) } ?? "Start Date")
                            .font(.caption)
                    }
                    .frame(maxWidth: .infinity)
                }
                .buttonStyle(.bordered)

                Button(action: { showEndDatePicker = true }) {
                    HStack {
                        Image(systemName: "calendar")
                        Text(viewModel.endDate.map { dateFormatter.string(from: $0) } ?? "End Date")
                            .font(.caption)
                    }
                    .frame(maxWidth: .infinity)
                }
                .buttonStyle(.bordered)
            }

            // Quick Filter Chips
            HStack(spacing: 8) {
                Button("Last 7 days") {
                    setQuickFilter(days: -7)
                }
                .buttonStyle(.borderedProminent)
                .controlSize(.small)

                Button("Last 30 days") {
                    setQuickFilter(days: -30)
                }
                .buttonStyle(.borderedProminent)
                .controlSize(.small)

                Button("Last 90 days") {
                    setQuickFilter(days: -90)
                }
                .buttonStyle(.borderedProminent)
                .controlSize(.small)
            }
            .font(.caption)
        }
        .padding(.vertical, 8)
        .sheet(isPresented: $showStartDatePicker) {
            DatePicker(
                "Start Date",
                selection: Binding(
                    get: { viewModel.startDate ?? Date() },
                    set: { viewModel.setDateRange(start: $0, end: viewModel.endDate) }
                ),
                displayedComponents: .date
            )
            .datePickerStyle(.graphical)
            .presentationDetents([.medium])
        }
        .sheet(isPresented: $showEndDatePicker) {
            DatePicker(
                "End Date",
                selection: Binding(
                    get: { viewModel.endDate ?? Date() },
                    set: { viewModel.setDateRange(start: viewModel.startDate, end: $0) }
                ),
                displayedComponents: .date
            )
            .datePickerStyle(.graphical)
            .presentationDetents([.medium])
        }
    }

    // MARK: - Cost Alert Card

    private func costAlertCard(alert: CostAlert) -> some View {
        HStack(alignment: .top) {
            VStack(alignment: .leading, spacing: 4) {
                HStack {
                    Image(systemName: severityIcon(for: alert.severity))
                        .foregroundStyle(severityColor(for: alert.severity))
                    Text("\(alert.severity.rawValue.uppercased()) ALERT")
                        .font(.caption)
                        .fontWeight(.bold)
                        .foregroundStyle(severityColor(for: alert.severity))
                }

                Text(alert.message())
                    .font(.body)
                    .fontWeight(.semibold)

                Text("Category: \(alert.category)")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }

            Spacer()

            Button(action: { viewModel.dismissAlert(id: alert.id) }) {
                Image(systemName: "xmark.circle.fill")
            }
        }
        .padding(.vertical, 4)
        .listRowBackground(alertBackground(for: alert.severity))
    }

    // MARK: - Grand Total Card

    private var grandTotalCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Grand Total (All Services)")
                .font(.title2)
                .fontWeight(.bold)

            Divider()

            HStack {
                Text("Total API Costs:")
                    .font(.title3)
                Spacer()
                Text(viewModel.grandTotalCost, format: .currency(code: "USD"))
                    .font(.title3)
                    .fontWeight(.bold)
                    .foregroundStyle(.red)
            }

            Divider()

            costRow(label: "AI Narrations:", value: viewModel.totalCost)
            costRow(label: "Places API:", value: viewModel.totalPlacesCost)
            costRow(label: "Navigation:", value: viewModel.totalNavigationCost)

            Divider()

            VStack(alignment: .leading, spacing: 4) {
                Text("Recommended Pricing (4x margin):")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                Text(viewModel.grandTotalCost * 4, format: .currency(code: "USD"))
                    .font(.title2)
                    .fontWeight(.bold)
                    .foregroundStyle(.red)
            }
            .padding(.top, 4)
        }
        .padding(.vertical, 8)
        .listRowBackground(Color.red.opacity(0.1))
    }

    // MARK: - AI Cost Card

    private var aiCostCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text("AI Narration Costs")
                    .font(.title3)
                    .fontWeight(.bold)
                Spacer()
                Image(systemName: "brain")
            }

            Divider()

            costRow(label: "Total Cost:", value: viewModel.totalCost, isLarge: true)
            HStack {
                Text("Total Narrations:")
                Spacer()
                Text("\(viewModel.narrations.count)")
                    .fontWeight(.semibold)
            }
            costRow(label: "Average Cost:", value: viewModel.averageCost)

            let totalTokens = viewModel.narrations.reduce(0) { $0 + $1.totalTokens }
            HStack {
                Text("Total Tokens:")
                Spacer()
                Text("\(totalTokens.formatted())")
                    .fontWeight(.semibold)
            }
        }
        .padding(.vertical, 8)
        .listRowBackground(Color.blue.opacity(0.1))
    }

    // MARK: - Places API Cost Card

    private var placesApiCostCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text("Places API Costs")
                    .font(.title3)
                    .fontWeight(.bold)
                Spacer()
                Image(systemName: "map")
            }

            Divider()

            costRow(label: "Total Cost:", value: viewModel.totalPlacesCost, isLarge: true)
            costRow(label: "Search Requests:", value: viewModel.placesSearchCost)
            costRow(label: "Place Details:", value: viewModel.placesDetailsCost)
            costRow(label: "Photos:", value: viewModel.placesPhotosCost)
        }
        .padding(.vertical, 8)
        .listRowBackground(Color.green.opacity(0.1))
    }

    // MARK: - Navigation Cost Card

    private var navigationCostCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text("Navigation API Costs")
                    .font(.title3)
                    .fontWeight(.bold)
                Spacer()
                Image(systemName: "location")
            }

            Divider()

            costRow(label: "Total Cost:", value: viewModel.totalNavigationCost, isLarge: true)
            costRow(label: "Directions:", value: viewModel.directionsCost)
            costRow(label: "Distance Matrix:", value: viewModel.distanceMatrixCost)
            costRow(label: "Geocoding:", value: viewModel.geocodingCost)
            costRow(label: "Map Loads:", value: viewModel.mapLoadsCost)
        }
        .padding(.vertical, 8)
        .listRowBackground(Color.purple.opacity(0.1))
    }

    // MARK: - Helper Methods

    private func costRow(label: String, value: Double, isLarge: Bool = false) -> some View {
        HStack {
            Text(label)
                .font(isLarge ? .body : .callout)
            Spacer()
            Text(value, format: .currency(code: "USD"))
                .font(isLarge ? .body : .callout)
                .fontWeight(isLarge ? .bold : .semibold)
        }
    }

    private func setQuickFilter(days: Int) {
        let now = Date()
        let startDate = Calendar.current.date(byAdding: .day, value: days, to: now)!
        viewModel.setDateRange(start: startDate, end: now)
    }

    private func exportReport() {
        do {
            let documentsURL = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
            exportedFileURL = try viewModel.exportCostReport(to: documentsURL)
            showShareSheet = true
        } catch {
            print("Export failed: \(error)")
        }
    }

    private func severityIcon(for severity: CostAlert.Severity) -> String {
        switch severity {
        case .critical, .high:
            return "exclamationmark.triangle.fill"
        default:
            return "info.circle.fill"
        }
    }

    private func severityColor(for severity: CostAlert.Severity) -> Color {
        switch severity {
        case .critical:
            return .red
        case .high:
            return .orange
        case .medium:
            return .yellow
        case .low:
            return .blue
        }
    }

    private func alertBackground(for severity: CostAlert.Severity) -> Color {
        switch severity {
        case .critical:
            return Color.red.opacity(0.15)
        case .high:
            return Color.orange.opacity(0.15)
        case .medium:
            return Color.yellow.opacity(0.15)
        case .low:
            return Color.blue.opacity(0.1)
        }
    }
}

// MARK: - Narration Cost Row

/// Row displaying cost breakdown for a single narration.
@available(iOS 17.0, *)
struct NarrationCostRow: View {
    let narration: POINarration

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text(narration.poiName)
                    .font(.headline)
                    .fontWeight(.bold)
                Spacer()
                Text(narration.totalCost, format: .currency(code: "USD"))
                    .font(.headline)
                    .fontWeight(.bold)
                    .foregroundStyle(.red)
            }

            HStack {
                Text("Summary:")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                Spacer()
                Text(narration.summaryCost, format: .currency(code: "USD"))
                    .font(.caption)
            }

            HStack {
                Text("Detail:")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                Spacer()
                Text(narration.detailCost, format: .currency(code: "USD"))
                    .font(.caption)
            }

            HStack {
                Text("Tokens:")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                Spacer()
                Text("\(narration.totalTokens.formatted()) (in: \(narration.summaryInputTokens + narration.detailInputTokens), out: \(narration.summaryOutputTokens + narration.detailOutputTokens))")
                    .font(.caption)
            }

            if let model = narration.modelUsed {
                HStack {
                    Text("Model:")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    Spacer()
                    Text(model)
                        .font(.caption)
                }
            }

            HStack {
                Text("Usage:")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                Spacer()
                Text("\(narration.usageCount) times (v\(narration.version))")
                    .font(.caption)
            }
        }
        .padding(.vertical, 4)
    }
}

// MARK: - Share Sheet

#if canImport(UIKit)
struct ShareSheet: UIViewControllerRepresentable {
    let items: [Any]

    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: items, applicationActivities: nil)
    }

    func updateUIViewController(_ uiViewController: UIActivityViewController, context: Context) {}
}
#endif

// MARK: - Preview

@available(iOS 17.0, *)
#Preview {
    NavigationStack {
        AdminCostAnalyticsView()
    }
}
