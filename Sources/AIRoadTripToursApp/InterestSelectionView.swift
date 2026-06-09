import SwiftUI
import AIRoadTripToursCore

public struct InterestSelectionView: View {
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    @State private var selectedCategories: Set<InterestCategory> = []
    @State private var hasChanges = false

    public init() {}

    public var body: some View {
        NavigationStack {
            List {
                Section {
                    Text("Select your interests to personalize your tour recommendations and POI filtering")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }

                Section("Categories") {
                    ForEach(InterestCategory.allCases, id: \.self) { category in
                        InterestCategoryRow(
                            category: category,
                            isSelected: selectedCategories.contains(category),
                            onToggle: {
                                toggleCategory(category)
                            }
                        )
                    }
                }
            }
            .navigationTitle("Edit Interests")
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
                    Button("Save") {
                        saveInterests()
                        dismiss()
                    }
                    .disabled(!hasChanges)
                }
            }
            .onAppear {
                // Initialize selected categories when view appears
                let currentCategories = appState.currentUser?.interests.map { $0.category } ?? []
                selectedCategories = Set(currentCategories)
            }
        }
    }

    private func toggleCategory(_ category: InterestCategory) {
        if selectedCategories.contains(category) {
            selectedCategories.remove(category)
        } else {
            selectedCategories.insert(category)
        }
        checkForChanges()
    }

    private func checkForChanges() {
        let currentCategories = Set(appState.currentUser?.interests.map { $0.category } ?? [])
        hasChanges = selectedCategories != currentCategories
    }

    private func saveInterests() {
        guard var user = appState.currentUser else { return }

        // Convert selected categories to UserInterest instances
        let newInterests = Set(selectedCategories.map { category in
            UserInterest(
                name: category.rawValue.capitalized,
                category: category
            )
        })

        user.interests = newInterests
        user.updatedAt = Date()
        appState.currentUser = user
    }
}

struct InterestCategoryRow: View {
    let category: InterestCategory
    let isSelected: Bool
    let onToggle: () -> Void

    var body: some View {
        Button(action: onToggle) {
            HStack {
                VStack(alignment: .leading, spacing: 4) {
                    Text(categoryDisplayName)
                        .font(.body)
                        .foregroundStyle(.primary)

                    Text(categoryDescription)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }

                Spacer()

                if isSelected {
                    Image(systemName: "checkmark.circle.fill")
                        .foregroundStyle(.blue)
                } else {
                    Image(systemName: "circle")
                        .foregroundStyle(.secondary)
                }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    private var categoryDisplayName: String {
        switch category {
        case .nature: return "Nature"
        case .food: return "Food & Dining"
        case .history: return "History"
        case .entertainment: return "Entertainment"
        case .adventure: return "Adventure"
        case .culture: return "Culture"
        case .shopping: return "Shopping"
        case .relaxation: return "Relaxation"
        case .scenic: return "Scenic Views"
        case .wildlife: return "Wildlife"
        }
    }

    private var categoryDescription: String {
        switch category {
        case .nature: return "Natural features, parks, and outdoor spaces"
        case .food: return "Restaurants, cafes, and culinary experiences"
        case .history: return "Historical sites, landmarks, and museums"
        case .entertainment: return "Shows, events, and entertainment venues"
        case .adventure: return "Hiking, water sports, and outdoor activities"
        case .culture: return "Art galleries, cultural sites, and local traditions"
        case .shopping: return "Markets, stores, and shopping districts"
        case .relaxation: return "Spas, beaches, and peaceful retreats"
        case .scenic: return "Viewpoints, landscapes, and photo opportunities"
        case .wildlife: return "Zoos, aquariums, and wildlife viewing"
        }
    }
}

#Preview {
    InterestSelectionView()
        .environment(AppState())
}
