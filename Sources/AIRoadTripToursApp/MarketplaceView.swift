import SwiftUI
import AIRoadTripToursCore
import AIRoadTripToursServices

/// Main marketplace view for browsing and purchasing tours.
@available(iOS 17.0, *)
public struct MarketplaceView: View {
    @Environment(AppState.self) private var appState
    @State private var tours: [MarketplaceTour] = []
    @State private var featuredTours: [MarketplaceTour] = []
    @State private var selectedCategory: TourCategory? = nil
    @State private var selectedDifficulty: TourDifficulty? = nil
    @State private var sortOption: MarketplaceSortOption = .trending
    @State private var showFilters = false
    @State private var selectedTour: MarketplaceTour?
    @State private var isLoading = false

    private let marketplaceService = MarketplaceService()

    public init() {}

    public var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    // Featured Section
                    if !featuredTours.isEmpty {
                        VStack(alignment: .leading, spacing: 12) {
                            Text("Featured Tours")
                                .font(.title2)
                                .bold()
                                .padding(.horizontal)

                            ScrollView(.horizontal, showsIndicators: false) {
                                HStack(spacing: 16) {
                                    ForEach(featuredTours) { tour in
                                        FeaturedTourCard(tour: tour)
                                            .onTapGesture {
                                                selectedTour = tour
                                            }
                                    }
                                }
                                .padding(.horizontal)
                            }
                        }
                    }

                    // Filters
                    HStack {
                        Text("All Tours")
                            .font(.title2)
                            .bold()

                        Spacer()

                        Menu {
                            Picker("Sort By", selection: $sortOption) {
                                ForEach(MarketplaceSortOption.allCases, id: \.self) { option in
                                    Text(option.rawValue).tag(option)
                                }
                            }
                        } label: {
                            Label("Sort", systemImage: "arrow.up.arrow.down")
                                .font(.subheadline)
                        }

                        Button {
                            showFilters = true
                        } label: {
                            Label("Filter", systemImage: "line.3.horizontal.decrease.circle")
                                .font(.subheadline)
                        }
                    }
                    .padding(.horizontal)

                    // Tours Grid
                    LazyVGrid(columns: [
                        GridItem(.flexible()),
                        GridItem(.flexible())
                    ], spacing: 16) {
                        ForEach(tours) { tour in
                            TourCard(tour: tour)
                                .onTapGesture {
                                    selectedTour = tour
                                }
                        }
                    }
                    .padding(.horizontal)
                }
                .padding(.vertical)
            }
            .navigationTitle("Marketplace")
            .toolbar {
                ToolbarItem(placement: .primaryAction) {
                    NavigationLink {
                        MyToursView()
                    } label: {
                        Label("My Tours", systemImage: "purchased.circle")
                    }
                }
            }
            .sheet(item: $selectedTour) { tour in
                TourDetailView(tour: tour)
            }
            .sheet(isPresented: $showFilters) {
                FilterSheet(
                    selectedCategory: $selectedCategory,
                    selectedDifficulty: $selectedDifficulty
                )
            }
            .task {
                await loadTours()
            }
            .onChange(of: selectedCategory) { _, _ in
                Task { await loadTours() }
            }
            .onChange(of: selectedDifficulty) { _, _ in
                Task { await loadTours() }
            }
            .onChange(of: sortOption) { _, _ in
                Task { await loadTours() }
            }
        }
    }

    private func loadTours() async {
        isLoading = true
        featuredTours = await marketplaceService.getFeaturedTours()

        // Capture values to pass across actor boundary
        nonisolated(unsafe) let category = selectedCategory
        nonisolated(unsafe) let difficulty = selectedDifficulty
        nonisolated(unsafe) let sort = sortOption

        tours = await marketplaceService.browseTours(
            category: category,
            difficulty: difficulty,
            sortBy: sort
        )
        isLoading = false
    }
}

// MARK: - Featured Tour Card

struct FeaturedTourCard: View {
    let tour: MarketplaceTour

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            // Cover Image
            AsyncImage(url: tour.coverImageURL.flatMap { URL(string: $0) }) { phase in
                switch phase {
                case .success(let image):
                    image
                        .resizable()
                        .aspectRatio(contentMode: .fill)
                case .empty, .failure:
                    Rectangle()
                        .fill(Color.gray.opacity(0.2))
                        .overlay {
                            Image(systemName: "map.fill")
                                .font(.largeTitle)
                                .foregroundStyle(.gray)
                        }
                @unknown default:
                    EmptyView()
                }
            }
            .frame(width: 280, height: 160)
            .clipped()

            VStack(alignment: .leading, spacing: 8) {
                Text(tour.title)
                    .font(.headline)
                    .lineLimit(2)

                HStack {
                    Label("\(tour.poiCount) POIs", systemImage: "mappin.circle.fill")
                        .font(.caption)
                        .foregroundStyle(.secondary)

                    Spacer()

                    HStack(spacing: 4) {
                        Image(systemName: "star.fill")
                            .foregroundStyle(.yellow)
                            .font(.caption)
                        Text(String(format: "%.1f", tour.rating))
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }

                HStack {
                    Text(tour.formattedPrice)
                        .font(.subheadline)
                        .fontWeight(.semibold)
                        .foregroundStyle(tour.isFree ? .green : .primary)

                    Spacer()

                    Text(tour.category.rawValue)
                        .font(.caption)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 4)
                        .background(Color.blue.opacity(0.1))
                        .foregroundStyle(.blue)
                        .cornerRadius(4)
                }
            }
            .padding()
        }
        .frame(width: 280)
        .background(.thinMaterial)
        .cornerRadius(12)
        .shadow(radius: 2)
    }
}

// MARK: - Tour Card

struct TourCard: View {
    let tour: MarketplaceTour

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            // Cover Image
            AsyncImage(url: tour.coverImageURL.flatMap { URL(string: $0) }) { phase in
                switch phase {
                case .success(let image):
                    image
                        .resizable()
                        .aspectRatio(contentMode: .fill)
                case .empty, .failure:
                    Rectangle()
                        .fill(Color.gray.opacity(0.2))
                        .overlay {
                            Image(systemName: "map")
                                .foregroundStyle(.gray)
                        }
                @unknown default:
                    EmptyView()
                }
            }
            .frame(height: 120)
            .clipped()
            .cornerRadius(8)

            VStack(alignment: .leading, spacing: 4) {
                Text(tour.title)
                    .font(.subheadline)
                    .fontWeight(.semibold)
                    .lineLimit(2)

                HStack(spacing: 4) {
                    Image(systemName: "star.fill")
                        .foregroundStyle(.yellow)
                        .font(.caption2)
                    Text(String(format: "%.1f", tour.rating))
                        .font(.caption2)
                        .foregroundStyle(.secondary)
                }

                Text(tour.formattedPrice)
                    .font(.caption)
                    .fontWeight(.medium)
                    .foregroundStyle(tour.isFree ? .green : .primary)
            }
        }
        .padding(8)
        .background(.thinMaterial)
        .cornerRadius(12)
    }
}

// MARK: - Tour Detail View

@available(iOS 17.0, *)
struct TourDetailView: View {
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss
    let tour: MarketplaceTour

    @State private var isPurchasing = false
    @State private var showPurchaseConfirmation = false
    @State private var showPurchaseSuccess = false
    @State private var purchaseError: String?
    @State private var hasPurchased = false

    private let marketplaceService = MarketplaceService()

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    // Header Image
                    AsyncImage(url: tour.coverImageURL.flatMap { URL(string: $0) }) { phase in
                        switch phase {
                        case .success(let image):
                            image
                                .resizable()
                                .aspectRatio(contentMode: .fill)
                        case .empty, .failure:
                            Rectangle()
                                .fill(Color.gray.opacity(0.2))
                                .overlay {
                                    Image(systemName: "map.fill")
                                        .font(.system(size: 60))
                                        .foregroundStyle(.gray)
                                }
                        @unknown default:
                            EmptyView()
                        }
                    }
                    .frame(height: 250)
                    .clipped()

                    VStack(alignment: .leading, spacing: 16) {
                        // Title and Creator
                        VStack(alignment: .leading, spacing: 8) {
                            Text(tour.title)
                                .font(.title)
                                .bold()

                            HStack {
                                Image(systemName: "person.circle.fill")
                                    .foregroundStyle(.blue)
                                Text("by \(tour.creatorName)")
                                    .font(.subheadline)
                                    .foregroundStyle(.secondary)
                            }
                        }

                        // Stats
                        HStack(spacing: 20) {
                            StatBadge(icon: "star.fill", value: String(format: "%.1f", tour.rating), color: .yellow)
                            StatBadge(icon: "mappin.circle.fill", value: "\(tour.poiCount) POIs", color: .blue)
                            StatBadge(icon: "clock.fill", value: tour.formattedDuration, color: .green)
                            StatBadge(icon: "map.fill", value: tour.formattedDistance, color: .orange)
                        }

                        Divider()

                        // Description
                        VStack(alignment: .leading, spacing: 8) {
                            Text("About This Tour")
                                .font(.headline)
                            Text(tour.description)
                                .font(.body)
                                .foregroundStyle(.secondary)
                        }

                        // Details
                        VStack(alignment: .leading, spacing: 12) {
                            DetailRow(label: "Category", value: tour.category.rawValue)
                            DetailRow(label: "Difficulty", value: tour.difficulty.rawValue)
                            DetailRow(label: "Region", value: tour.region)
                            DetailRow(label: "Reviews", value: "\(tour.reviewCount)")
                            DetailRow(label: "Purchased", value: "\(tour.purchaseCount) times")
                        }

                        // Tags
                        if !tour.tags.isEmpty {
                            VStack(alignment: .leading, spacing: 8) {
                                Text("Tags")
                                    .font(.headline)

                                ScrollView(.horizontal, showsIndicators: false) {
                                    HStack {
                                        ForEach(tour.tags, id: \.self) { tag in
                                            Text(tag)
                                                .font(.caption)
                                                .padding(.horizontal, 12)
                                                .padding(.vertical, 6)
                                                .background(Color.blue.opacity(0.1))
                                                .foregroundStyle(.blue)
                                                .cornerRadius(16)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    .padding()
                }
            }
            .navigationTitle("Tour Details")
            #if os(iOS)
            .navigationBarTitleDisplayMode(.inline)
            #endif
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Close") {
                        dismiss()
                    }
                }
            }
            .safeAreaInset(edge: .bottom) {
                PurchaseButton(
                    tour: tour,
                    hasPurchased: hasPurchased,
                    isPurchasing: isPurchasing,
                    onPurchase: {
                        if tour.isFree {
                            Task { await purchase() }
                        } else {
                            showPurchaseConfirmation = true
                        }
                    }
                )
                .padding()
                .background(.ultraThinMaterial)
            }
            .alert("Purchase Tour?", isPresented: $showPurchaseConfirmation) {
                Button("Cancel", role: .cancel) {}
                Button("Purchase for \(tour.price) tokens") {
                    Task { await purchase() }
                }
            } message: {
                Text("This will deduct \(tour.price) tokens from your balance.")
            }
            .alert("Purchase Successful!", isPresented: $showPurchaseSuccess) {
                Button("Done") {
                    dismiss()
                }
            } message: {
                Text("You now own \(tour.title). Find it in My Tours.")
            }
            .task {
                await checkPurchaseStatus()
            }
        }
    }

    private func checkPurchaseStatus() async {
        guard let user = appState.currentUser else { return }
        hasPurchased = await marketplaceService.hasPurchased(tourId: tour.id, userId: user.id)
    }

    private func purchase() async {
        guard var user = appState.currentUser else { return }

        isPurchasing = true

        do {
            _ = try await marketplaceService.purchaseTour(
                tourId: tour.id,
                userId: user.id,
                userProfile: &user
            )

            appState.currentUser = user
            hasPurchased = true
            showPurchaseSuccess = true
        } catch {
            purchaseError = error.localizedDescription
        }

        isPurchasing = false
    }
}

struct StatBadge: View {
    let icon: String
    let value: String
    let color: Color

    var body: some View {
        HStack(spacing: 4) {
            Image(systemName: icon)
                .foregroundStyle(color)
                .font(.caption)
            Text(value)
                .font(.caption)
                .foregroundStyle(.secondary)
        }
    }
}

struct DetailRow: View {
    let label: String
    let value: String

    var body: some View {
        HStack {
            Text(label)
                .font(.subheadline)
                .foregroundStyle(.secondary)
            Spacer()
            Text(value)
                .font(.subheadline)
                .fontWeight(.medium)
        }
    }
}

struct PurchaseButton: View {
    let tour: MarketplaceTour
    let hasPurchased: Bool
    let isPurchasing: Bool
    let onPurchase: () -> Void

    var body: some View {
        Button {
            onPurchase()
        } label: {
            HStack {
                if isPurchasing {
                    ProgressView()
                        .progressViewStyle(.circular)
                } else if hasPurchased {
                    Label("Owned", systemImage: "checkmark.circle.fill")
                } else if tour.isFree {
                    Label("Get Free Tour", systemImage: "arrow.down.circle.fill")
                } else {
                    Label("Purchase for \(tour.price) tokens", systemImage: "star.fill")
                }
            }
            .frame(maxWidth: .infinity)
            .padding()
            .background(hasPurchased ? Color.green : Color.blue)
            .foregroundStyle(.white)
            .cornerRadius(12)
        }
        .disabled(hasPurchased || isPurchasing)
    }
}

// MARK: - Filter Sheet

struct FilterSheet: View {
    @Environment(\.dismiss) private var dismiss
    @Binding var selectedCategory: TourCategory?
    @Binding var selectedDifficulty: TourDifficulty?

    var body: some View {
        NavigationStack {
            Form {
                Section("Category") {
                    Picker("Category", selection: $selectedCategory) {
                        Text("All Categories").tag(nil as TourCategory?)
                        ForEach(TourCategory.allCases, id: \.self) { category in
                            Text(category.rawValue).tag(category as TourCategory?)
                        }
                    }
                    .pickerStyle(.inline)
                }

                Section("Difficulty") {
                    Picker("Difficulty", selection: $selectedDifficulty) {
                        Text("All Levels").tag(nil as TourDifficulty?)
                        ForEach(TourDifficulty.allCases, id: \.self) { difficulty in
                            Text(difficulty.rawValue).tag(difficulty as TourDifficulty?)
                        }
                    }
                    .pickerStyle(.inline)
                }
            }
            .navigationTitle("Filters")
            #if os(iOS)
            .navigationBarTitleDisplayMode(.inline)
            #endif
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Reset") {
                        selectedCategory = nil
                        selectedDifficulty = nil
                    }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") {
                        dismiss()
                    }
                }
            }
        }
    }
}

// MARK: - My Tours View

@available(iOS 17.0, *)
struct MyToursView: View {
    @Environment(AppState.self) private var appState
    @State private var purchases: [TourPurchase] = []

    private let marketplaceService = MarketplaceService()

    var body: some View {
        List {
            if purchases.isEmpty {
                ContentUnavailableView(
                    "No Tours Yet",
                    systemImage: "map",
                    description: Text("Browse the marketplace to find your first tour")
                )
            } else {
                ForEach(purchases) { purchase in
                    HStack {
                        VStack(alignment: .leading) {
                            Text("Tour")
                                .font(.headline)
                            Text("Purchased \(purchase.purchasedAt, style: .date)")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }

                        Spacer()

                        if purchase.price == 0 {
                            Text("Free")
                                .font(.caption)
                                .foregroundStyle(.green)
                        } else {
                            Text("\(purchase.price) tokens")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                    }
                }
            }
        }
        .navigationTitle("My Tours")
        .task {
            await loadPurchases()
        }
    }

    private func loadPurchases() async {
        guard let user = appState.currentUser else { return }
        purchases = await marketplaceService.getUserPurchases(userId: user.id)
    }
}

#Preview {
    MarketplaceView()
        .environment(AppState())
}
