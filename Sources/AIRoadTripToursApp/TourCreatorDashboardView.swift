import SwiftUI
import AIRoadTripToursCore
import AIRoadTripToursServices

/// Dashboard for tour creators to manage their published tours and view earnings.
@available(iOS 17.0, *)
public struct TourCreatorDashboardView: View {
    @Environment(AppState.self) private var appState
    @State private var creatorStats: TourCreatorStats?
    @State private var isLoading = false
    @State private var showNewTourSheet = false

    private let marketplaceService = MarketplaceService()

    public init() {}

    public var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 20) {
                    if let stats = creatorStats {
                        // Earnings Summary
                        EarningsSummaryCard(stats: stats)
                            .padding(.horizontal)

                        // Stats Grid
                        LazyVGrid(columns: [
                            GridItem(.flexible()),
                            GridItem(.flexible())
                        ], spacing: 16) {
                            CreatorStatCard(
                                title: "Total Tours",
                                value: "\(stats.totalTours)",
                                icon: "map.fill",
                                color: .blue
                            )

                            CreatorStatCard(
                                title: "Total Sales",
                                value: "\(stats.totalSales)",
                                icon: "cart.fill",
                                color: .green
                            )

                            CreatorStatCard(
                                title: "Avg Rating",
                                value: String(format: "%.1f", stats.averageRating),
                                icon: "star.fill",
                                color: .yellow
                            )

                            CreatorStatCard(
                                title: "Reviews",
                                value: "\(stats.totalReviews)",
                                icon: "text.bubble.fill",
                                color: .purple
                            )
                        }
                        .padding(.horizontal)

                        // Top Tours
                        if !stats.topTours.isEmpty {
                            VStack(alignment: .leading, spacing: 12) {
                                Text("Top Performing Tours")
                                    .font(.title2)
                                    .bold()
                                    .padding(.horizontal)

                                ForEach(stats.topTours) { tour in
                                    TopTourRow(tour: tour)
                                        .padding(.horizontal)
                                }
                            }
                        }
                    } else if isLoading {
                        ProgressView()
                            .padding()
                    } else {
                        EmptyCreatorView()
                            .padding()
                    }
                }
                .padding(.vertical)
            }
            .navigationTitle("Creator Dashboard")
            .toolbar {
                ToolbarItem(placement: .primaryAction) {
                    Button {
                        showNewTourSheet = true
                    } label: {
                        Label("New Tour", systemImage: "plus.circle.fill")
                    }
                }
            }
            .sheet(isPresented: $showNewTourSheet) {
                CreatorDashboardCreateTourSheet()
            }
            .task {
                await loadCreatorStats()
            }
        }
    }

    private func loadCreatorStats() async {
        guard let user = appState.currentUser else { return }

        isLoading = true
        creatorStats = await marketplaceService.getCreatorStats(userId: user.id)
        isLoading = false
    }
}

// MARK: - Earnings Summary Card

struct EarningsSummaryCard: View {
    let stats: TourCreatorStats

    var body: some View {
        VStack(spacing: 16) {
            HStack {
                Image(systemName: "dollarsign.circle.fill")
                    .font(.title)
                    .foregroundStyle(.green)
                Text("Total Earnings")
                    .font(.title2)
                    .bold()
                Spacer()
            }

            HStack(alignment: .bottom, spacing: 4) {
                Text("\(stats.totalEarnings)")
                    .font(.system(size: 48, weight: .bold))
                Text("tokens")
                    .font(.title3)
                    .foregroundStyle(.secondary)
                    .padding(.bottom, 8)
            }
            .frame(maxWidth: .infinity, alignment: .leading)

            Divider()

            HStack {
                VStack(alignment: .leading) {
                    Text("Active Tours")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    Text("\(stats.totalTours)")
                        .font(.title3)
                        .fontWeight(.semibold)
                }

                Spacer()

                VStack(alignment: .trailing) {
                    Text("Followers")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    Text("\(stats.followerCount)")
                        .font(.title3)
                        .fontWeight(.semibold)
                }
            }
        }
        .padding()
        .background(.thinMaterial)
        .cornerRadius(12)
    }
}

// MARK: - Stat Card

private struct CreatorStatCard: View {
    let title: String
    let value: String
    let icon: String
    let color: Color

    var body: some View {
        VStack(spacing: 12) {
            Image(systemName: icon)
                .font(.title2)
                .foregroundStyle(color)

            Text(value)
                .font(.title2)
                .fontWeight(.bold)

            Text(title)
                .font(.caption)
                .foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity)
        .padding()
        .background(Color.gray.opacity(0.1))
        .cornerRadius(12)
    }
}

// MARK: - Top Tour Row

struct TopTourRow: View {
    let tour: MarketplaceTour

    var body: some View {
        HStack(spacing: 12) {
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
            .frame(width: 80, height: 60)
            .cornerRadius(8)

            VStack(alignment: .leading, spacing: 4) {
                Text(tour.title)
                    .font(.subheadline)
                    .fontWeight(.semibold)
                    .lineLimit(2)

                HStack {
                    HStack(spacing: 4) {
                        Image(systemName: "star.fill")
                            .foregroundStyle(.yellow)
                            .font(.caption2)
                        Text(String(format: "%.1f", tour.rating))
                            .font(.caption)
                    }

                    Text("•")
                        .foregroundStyle(.secondary)

                    Text("\(tour.purchaseCount) sales")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }

            Spacer()

            VStack(alignment: .trailing) {
                Text("\(tour.price * tour.purchaseCount)")
                    .font(.subheadline)
                    .fontWeight(.semibold)
                    .foregroundStyle(.green)
                Text("tokens")
                    .font(.caption2)
                    .foregroundStyle(.secondary)
            }
        }
        .padding()
        .background(.thinMaterial)
        .cornerRadius(12)
    }
}

// MARK: - Empty Creator View

struct EmptyCreatorView: View {
    var body: some View {
        VStack(spacing: 16) {
            Image(systemName: "map.circle")
                .font(.system(size: 60))
                .foregroundStyle(.secondary)

            Text("Start Creating Tours")
                .font(.title2)
                .bold()

            Text("Share your favorite routes and earn tokens when people purchase your tours.")
                .font(.body)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
                .padding(.horizontal)

            Button {
                // TODO: Navigate to create tour
            } label: {
                Label("Create Your First Tour", systemImage: "plus.circle.fill")
                    .padding()
                    .background(Color.blue)
                    .foregroundStyle(.white)
                    .cornerRadius(12)
            }
        }
        .padding()
    }
}

// MARK: - Create Tour Sheet

@available(iOS 17.0, *)
private struct CreatorDashboardCreateTourSheet: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(AppState.self) private var appState

    @State private var title = ""
    @State private var description = ""
    @State private var price = 10
    @State private var selectedCategory: TourCategory = .scenic
    @State private var selectedDifficulty: TourDifficulty = .moderate
    @State private var region = ""
    @State private var tags: [String] = []
    @State private var newTag = ""

    private let marketplaceService = MarketplaceService()

    var body: some View {
        NavigationStack {
            Form {
                Section("Basic Information") {
                    TextField("Tour Title", text: $title)

                    TextField("Description", text: $description, axis: .vertical)
                        .lineLimit(3...6)

                    TextField("Region", text: $region)
                        .textContentType(.addressCity)
                }

                Section("Pricing") {
                    Toggle("Free Tour", isOn: Binding(
                        get: { price == 0 },
                        set: { isFree in price = isFree ? 0 : 10 }
                    ))

                    if price > 0 {
                        Stepper(value: $price, in: 1...100, step: 5) {
                            HStack {
                                Text("Price")
                                Spacer()
                                Text("\(price) tokens")
                                    .foregroundStyle(.secondary)
                            }
                        }
                    }
                }

                Section("Details") {
                    Picker("Category", selection: $selectedCategory) {
                        ForEach(TourCategory.allCases, id: \.self) { category in
                            Text(category.rawValue).tag(category)
                        }
                    }

                    Picker("Difficulty", selection: $selectedDifficulty) {
                        ForEach(TourDifficulty.allCases, id: \.self) { difficulty in
                            Text(difficulty.rawValue).tag(difficulty)
                        }
                    }
                }

                Section("Tags") {
                    ForEach(tags, id: \.self) { tag in
                        HStack {
                            Text(tag)
                            Spacer()
                            Button(role: .destructive) {
                                tags.removeAll { $0 == tag }
                            } label: {
                                Image(systemName: "xmark.circle.fill")
                            }
                        }
                    }

                    HStack {
                        TextField("Add tag", text: $newTag)
                        Button("Add") {
                            if !newTag.isEmpty {
                                tags.append(newTag)
                                newTag = ""
                            }
                        }
                    }
                }
            }
            .navigationTitle("New Tour")
            #if os(iOS)
            .navigationBarTitleDisplayMode(.inline)
            #endif
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") {
                        dismiss()
                    }
                }

                ToolbarItem(placement: .confirmationAction) {
                    Button("Publish") {
                        Task {
                            await publishTour()
                        }
                    }
                    .disabled(title.isEmpty || description.isEmpty || region.isEmpty)
                }
            }
        }
    }

    private func publishTour() async {
        guard let user = appState.currentUser else { return }

        do {
            _ = try await marketplaceService.publishTour(
                title: title,
                description: description,
                creatorId: user.id,
                creatorName: user.displayName,
                price: price,
                category: selectedCategory,
                difficulty: selectedDifficulty,
                duration: 0, // TODO: Calculate from route
                distance: 0, // TODO: Calculate from route
                poiCount: 0, // TODO: Get from tour
                region: region,
                tags: tags
            )

            // Award tokens for creating tour
            appState.currentUser?.awardTokens(5, reason: "Published tour: \(title)")

            dismiss()
        } catch {
            print("Error publishing tour: \(error)")
        }
    }
}

#Preview {
    TourCreatorDashboardView()
        .environment(AppState())
}
