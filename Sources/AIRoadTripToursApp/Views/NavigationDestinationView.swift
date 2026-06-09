import SwiftUI
import CoreLocation
import MapKit
import AIRoadTripToursCore
import AIRoadTripToursServices

struct NavigationDestinationView: View {
    @Environment(\.dismiss) private var dismiss
    @StateObject private var viewModel: NavigationDestinationViewModel
    let onTourCreated: ([POI]) -> Void

    init(
        poiRepository: POIRepository,
        userProfile: (any UserProfile)?,
        currentLocation: CLLocationCoordinate2D?,
        onTourCreated: @escaping ([POI]) -> Void
    ) {
        _viewModel = StateObject(wrappedValue: NavigationDestinationViewModel(
            poiRepository: poiRepository,
            userProfile: userProfile,
            currentLocation: currentLocation
        ))
        self.onTourCreated = onTourCreated
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 24) {
                    if let error = viewModel.errorMessage {
                        ErrorMessageView(message: error) {
                            viewModel.clearError()
                        }
                    }

                    destinationSection
                    routeTypeSection
                    detourPreferencesSection
                    createTourButton

                    if viewModel.isCreatingTour {
                        tourCreationProgress
                    }
                }
                .padding()
            }
            .navigationTitle("Create Route Tour")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") {
                        dismiss()
                    }
                }
            }
            .task {
                if let plan = viewModel.routeTourPlan {
                    onTourCreated(plan.allPOIs)
                    dismiss()
                }
            }
        }
    }

    // MARK: - Destination Section

    private var destinationSection: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Where are you going?")
                .font(.headline)

            HStack(spacing: 8) {
                HStack {
                    Image(systemName: "mappin.circle.fill")
                        .foregroundColor(.blue)

                    TextField("Enter destination...", text: $viewModel.destinationQuery)
                        .textFieldStyle(.plain)
                        .disabled(viewModel.isGeocoding)
                }
                .padding(12)
                .background(Color(red: 0.95, green: 0.95, blue: 0.95))
                .cornerRadius(10)

                Button {
                    Task {
                        await viewModel.geocodeDestination()
                    }
                } label: {
                    if viewModel.isGeocoding {
                        ProgressView()
                    } else {
                        Text("Search")
                    }
                }
                .buttonStyle(.borderedProminent)
                .disabled(viewModel.isGeocoding || viewModel.destinationQuery.isEmpty)
            }

            if viewModel.destinationFound {
                HStack(spacing: 4) {
                    Image(systemName: "checkmark.circle.fill")
                        .foregroundColor(.green)
                        .font(.caption)

                    Text("Destination found: \(viewModel.destinationName)")
                        .font(.caption)
                        .foregroundColor(.green)
                }

                // Token cost estimate
                if viewModel.estimatedTokenCost > 0 {
                    HStack(spacing: 4) {
                        Image(systemName: "star.fill")
                            .foregroundColor(.orange)
                            .font(.caption)

                        Text("Estimated cost: \(viewModel.estimatedTokenCost) tokens (~\(String(format: "$%.2f", TourCostCalculator.estimateUSDCost(tokenCost: viewModel.estimatedTokenCost))))")
                            .font(.caption)
                            .foregroundColor(.secondary)
                    }

                    if viewModel.hasInsufficientTokens {
                        HStack(spacing: 4) {
                            Image(systemName: "exclamationmark.triangle.fill")
                                .foregroundColor(.red)
                                .font(.caption)

                            Text("Insufficient tokens. You have \(viewModel.userProfile?.tokenBalance ?? 0) tokens.")
                                .font(.caption)
                                .foregroundColor(.red)
                        }
                    }
                }
            }
        }
    }

    // MARK: - Route Type Section

    private var routeTypeSection: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Route Type")
                .font(.headline)

            ForEach(RouteType.allCases) { routeType in
                RouteTypeCard(
                    routeType: routeType,
                    isSelected: viewModel.selectedRouteType == routeType
                ) {
                    viewModel.selectedRouteType = routeType
                }
            }
        }
    }

    // MARK: - Detour Preferences Section

    private var detourPreferencesSection: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Detour Preferences")
                .font(.headline)

            VStack(spacing: 16) {
                VStack(alignment: .leading, spacing: 8) {
                    HStack {
                        Text("Max detour time")
                        Spacer()
                        Text("\(viewModel.maxDetourMinutes) min")
                            .fontWeight(.bold)
                            .foregroundColor(.blue)
                    }

                    Slider(
                        value: Binding(
                            get: { Double(viewModel.maxDetourMinutes) },
                            set: { viewModel.maxDetourMinutes = Int($0) }
                        ),
                        in: 5...30,
                        step: 1
                    )

                    Text("Maximum time you're willing to detour from your route")
                        .font(.caption)
                        .foregroundColor(.secondary)
                }

                Divider()

                DisclosureGroup("Category-specific detours") {
                    CategoryDetourSettings(
                        categoryDetours: $viewModel.categoryDetours
                    )
                }
            }
            .padding()
            .background(Color(red: 0.95, green: 0.95, blue: 0.95))
            .cornerRadius(12)
        }
    }

    // MARK: - Create Tour Button

    private var createTourButton: some View {
        Button {
            Task {
                await viewModel.createRouteTour()
            }
        } label: {
            HStack {
                if viewModel.isCreatingTour {
                    ProgressView()
                        .tint(.white)
                    Text("Creating Tour...")
                } else {
                    Image(systemName: "location.fill")
                    Text("Create Route Tour")
                }
            }
            .frame(maxWidth: .infinity)
            .padding()
            .background(viewModel.canCreateTour ? Color.blue : Color.gray)
            .foregroundColor(.white)
            .cornerRadius(12)
        }
        .disabled(!viewModel.canCreateTour || viewModel.isCreatingTour)
    }

    // MARK: - Tour Creation Progress

    private var tourCreationProgress: some View {
        VStack(spacing: 12) {
            ProgressView()
                .controlSize(.large)

            Text("Creating your route tour...")
                .font(.headline)

            Text("Finding interesting places along your route and calculating detours")
                .font(.caption)
                .foregroundColor(.secondary)
                .multilineTextAlignment(.center)
        }
        .padding()
        .background(Color(red: 0.95, green: 0.95, blue: 0.95))
        .cornerRadius(12)
    }
}

// MARK: - Route Type Card

struct RouteTypeCard: View {
    let routeType: RouteType
    let isSelected: Bool
    let onTap: () -> Void

    var body: some View {
        Button(action: onTap) {
            HStack {
                VStack(alignment: .leading, spacing: 4) {
                    Text(routeType.displayName)
                        .font(.headline)
                    Text(routeType.description)
                        .font(.caption)
                        .foregroundColor(.secondary)
                }

                Spacer()

                if isSelected {
                    Image(systemName: "checkmark.circle.fill")
                        .foregroundColor(.blue)
                }
            }
            .padding()
            .background(isSelected ? Color.blue.opacity(0.1) : Color(red: 0.95, green: 0.95, blue: 0.95))
            .cornerRadius(12)
            .overlay(
                RoundedRectangle(cornerRadius: 12)
                    .stroke(isSelected ? Color.blue : Color.clear, lineWidth: 2)
            )
        }
        .buttonStyle(.plain)
    }
}

// MARK: - Category Detour Settings

struct CategoryDetourSettings: View {
    @Binding var categoryDetours: [POICategory: Int]

    private let commonCategories: [POICategory] = [
        .park, .beach, .scenic, .historicSite, .museum, .restaurant, .cafe
    ]

    var body: some View {
        VStack(spacing: 12) {
            Text("Set specific detour times for categories you care about most")
                .font(.caption)
                .foregroundColor(.secondary)

            ForEach(commonCategories, id: \.self) { category in
                CategoryDetourSlider(
                    category: category,
                    value: Binding(
                        get: { categoryDetours[category] },
                        set: { newValue in
                            if let value = newValue {
                                categoryDetours[category] = value
                            } else {
                                categoryDetours.removeValue(forKey: category)
                            }
                        }
                    )
                )
            }
        }
        .padding(.top)
    }
}

// MARK: - Category Detour Slider

struct CategoryDetourSlider: View {
    let category: POICategory
    @Binding var value: Int?
    @State private var isEnabled: Bool = false
    @State private var sliderValue: Double = 15

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack {
                Toggle(isOn: $isEnabled) {
                    Text(category.rawValue)
                }
                .onChange(of: isEnabled) { _, newValue in
                    if newValue {
                        value = Int(sliderValue)
                    } else {
                        value = nil
                    }
                }

                if isEnabled {
                    Spacer()
                    Text("\(Int(sliderValue)) min")
                        .font(.caption)
                        .fontWeight(.bold)
                        .foregroundColor(.blue)
                }
            }

            if isEnabled {
                Slider(value: $sliderValue, in: 5...30, step: 1)
                    .onChange(of: sliderValue) { _, newValue in
                        value = Int(newValue)
                    }
                    .padding(.leading, 48)
            }
        }
        .onAppear {
            if let existingValue = value {
                isEnabled = true
                sliderValue = Double(existingValue)
            }
        }
    }
}

// MARK: - Error Message View

struct ErrorMessageView: View {
    let message: String
    let onDismiss: () -> Void

    var body: some View {
        HStack {
            Text(message)
                .font(.caption)
                .foregroundColor(.red)

            Spacer()

            Button(action: onDismiss) {
                Image(systemName: "xmark.circle.fill")
                    .foregroundColor(.red)
            }
        }
        .padding()
        .background(Color.red.opacity(0.1))
        .cornerRadius(12)
    }
}

// MARK: - View Model

@MainActor
class NavigationDestinationViewModel: ObservableObject {
    @Published var destinationQuery: String = ""
    @Published var destinationName: String = ""
    @Published var destinationLocation: CLLocationCoordinate2D?
    @Published var selectedRouteType: RouteType = .fastest
    @Published var maxDetourMinutes: Int = 10
    @Published var categoryDetours: [POICategory: Int] = [:]
    @Published var isGeocoding: Bool = false
    @Published var isCreatingTour: Bool = false
    @Published var errorMessage: String?
    @Published var routeTourPlan: RouteTourPlan?
    @Published var estimatedTokenCost: Int = 0
    @Published var estimatedDistance: Double = 0

    private let routePOIDiscoveryService: RoutePOIDiscoveryService
    fileprivate let userProfile: (any UserProfile)?
    private let currentLocation: CLLocationCoordinate2D?

    var destinationFound: Bool {
        destinationLocation != nil
    }

    var canCreateTour: Bool {
        guard destinationFound && !isCreatingTour else { return false }
        guard let profile = userProfile else { return true }
        return profile.tokenBalance >= estimatedTokenCost
    }

    var hasInsufficientTokens: Bool {
        guard let profile = userProfile else { return false }
        return destinationFound && profile.tokenBalance < estimatedTokenCost
    }

    init(
        poiRepository: POIRepository,
        userProfile: (any UserProfile)?,
        currentLocation: CLLocationCoordinate2D?
    ) {
        self.routePOIDiscoveryService = RoutePOIDiscoveryService(poiRepository: poiRepository)
        self.userProfile = userProfile
        self.currentLocation = currentLocation
    }

    func geocodeDestination() async {
        guard !destinationQuery.trimmingCharacters(in: .whitespaces).isEmpty else {
            errorMessage = "Please enter a destination"
            return
        }

        isGeocoding = true
        errorMessage = nil

        do {
            let geocoder = CLGeocoder()
            let placemarks = try await geocoder.geocodeAddressString(destinationQuery)

            guard let location = placemarks.first?.location?.coordinate else {
                throw NSError(domain: "Geocoding", code: 1, userInfo: [NSLocalizedDescriptionKey: "Could not find location"])
            }

            destinationLocation = location
            destinationName = destinationQuery

            // Calculate estimated distance and token cost
            if let currentLocation = currentLocation {
                let distance = currentLocation.distance(to: location)
                estimatedDistance = distance
                estimatedTokenCost = TourCostCalculator.calculateTourCost(distanceMiles: distance, poiCount: 0)
            }

            isGeocoding = false

        } catch {
            errorMessage = "Could not find location: \(error.localizedDescription)"
            isGeocoding = false
        }
    }

    func createRouteTour() async {
        guard let currentLocation = currentLocation else {
            errorMessage = "Current location not available"
            return
        }

        guard let destinationLocation = destinationLocation else {
            errorMessage = "Please search for a destination first"
            return
        }

        isCreatingTour = true
        errorMessage = nil

        do {
            let preferences = RoutePreferences(
                routeType: selectedRouteType,
                maxDetourMinutes: maxDetourMinutes,
                detourWorthyCategories: categoryDetours
            )

            let destination = TripDestination(
                name: destinationName,
                location: destinationLocation,
                preferences: preferences
            )

            let userInterests = userProfile?.interests ?? []

            let plan = try await routePOIDiscoveryService.discoverPOIsAlongRoute(
                origin: currentLocation,
                destination: destination,
                userInterests: userInterests
            )

            routeTourPlan = plan
            isCreatingTour = false

        } catch {
            errorMessage = "Failed to create tour: \(error.localizedDescription)"
            isCreatingTour = false
        }
    }

    func clearError() {
        errorMessage = nil
    }
}
