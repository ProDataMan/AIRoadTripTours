import SwiftUI
import AIRoadTripToursCore

/// View for displaying and contributing community facts about a POI.
public struct CommunityFactsView: View {
    let poi: POI
    @State private var facts: [UserContributedFact] = []
    @State private var showingAddFact = false
    @State private var userVotes: [UUID: FactVote] = [:]
    @State private var isLoading = false

    private let narrationRepository: NarrationRepository
    private let userId: String

    public init(poi: POI, narrationRepository: NarrationRepository, userId: String) {
        self.poi = poi
        self.narrationRepository = narrationRepository
        self.userId = userId
    }

    public var body: some View {
        List {
            Section {
                Text("Share interesting facts about this location. Facts with 10+ upvotes will be included in narrations for all users!")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }

            if isLoading {
                ProgressView("Loading facts...")
            } else if facts.isEmpty {
                Section {
                    Text("No community facts yet. Be the first to contribute!")
                        .foregroundStyle(.secondary)
                }
            } else {
                verifiedFactsSection
                unverifiedFactsSection
            }

            Section {
                Button {
                    showingAddFact = true
                } label: {
                    Label("Contribute a Fact", systemImage: "plus.circle.fill")
                        .frame(maxWidth: .infinity)
                }
            }
        }
        .navigationTitle("Community Facts")
        .task {
            await loadFacts()
        }
        .sheet(isPresented: $showingAddFact) {
            AddFactView(poi: poi, narrationRepository: narrationRepository, userId: userId) {
                Task {
                    await loadFacts()
                }
            }
        }
    }

    private var verifiedFactsSection: some View {
        let verifiedFacts = facts.filter { $0.isVerified }
        return Group {
            if !verifiedFacts.isEmpty {
                Section {
                    ForEach(verifiedFacts.sorted(by: { $0.score > $1.score })) { fact in
                        FactRow(
                            fact: fact,
                            userVote: userVotes[fact.id],
                            onVote: { voteType in
                                Task {
                                    await vote(on: fact, voteType: voteType)
                                }
                            }
                        )
                    }
                } header: {
                    HStack {
                        Image(systemName: "checkmark.seal.fill")
                            .foregroundStyle(.green)
                        Text("Verified Facts (10+ upvotes)")
                    }
                }
            }
        }
    }

    private var unverifiedFactsSection: some View {
        let unverifiedFacts = facts.filter { !$0.isVerified && !$0.isHidden }
        return Group {
            if !unverifiedFacts.isEmpty {
                Section {
                    ForEach(unverifiedFacts.sorted(by: { $0.score > $1.score })) { fact in
                        FactRow(
                            fact: fact,
                            userVote: userVotes[fact.id],
                            onVote: { voteType in
                                Task {
                                    await vote(on: fact, voteType: voteType)
                                }
                            }
                        )
                    }
                } header: {
                    Text("Community Contributions")
                }
            }
        }
    }

    private func loadFacts() async {
        isLoading = true
        defer { isLoading = false }

        do {
            facts = try await narrationRepository.getFacts(for: poi.id, includeUnverified: true)

            // Load user's votes
            for fact in facts {
                if let vote = try? await narrationRepository.getUserVote(on: fact.id, userId: userId) {
                    userVotes[fact.id] = vote
                }
            }
        } catch {
            print("Failed to load facts: \(error)")
        }
    }

    private func vote(on fact: UserContributedFact, voteType: VoteType) async {
        do {
            // Remove existing vote if changing vote type
            if let existingVote = userVotes[fact.id] {
                if existingVote.voteType == voteType {
                    // Remove vote if clicking same button
                    try await narrationRepository.removeVote(on: fact.id, userId: userId)
                    userVotes[fact.id] = nil
                } else {
                    // Change vote
                    try await narrationRepository.removeVote(on: fact.id, userId: userId)
                    try await narrationRepository.vote(on: fact.id, userId: userId, voteType: voteType)
                    userVotes[fact.id] = FactVote(factId: fact.id, userId: userId, voteType: voteType)
                }
            } else {
                // New vote
                try await narrationRepository.vote(on: fact.id, userId: userId, voteType: voteType)
                userVotes[fact.id] = FactVote(factId: fact.id, userId: userId, voteType: voteType)
            }

            // Reload facts to show updated counts
            await loadFacts()
        } catch {
            print("Failed to vote: \(error)")
        }
    }
}

/// Row displaying a single community fact with voting buttons.
struct FactRow: View {
    let fact: UserContributedFact
    let userVote: FactVote?
    let onVote: (VoteType) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            // Fact header
            HStack {
                Image(systemName: fact.category.icon)
                    .foregroundStyle(.blue)
                Text(fact.category.rawValue)
                    .font(.caption)
                    .foregroundStyle(.secondary)

                Spacer()

                if fact.isVerified {
                    Label("\(fact.upvotes)", systemImage: "checkmark.seal.fill")
                        .font(.caption)
                        .foregroundStyle(.green)
                }
            }

            // Fact text
            Text(fact.factText)
                .font(.body)

            // Source
            if let source = fact.source {
                Text("Source: \(source)")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .italic()
            }

            // Metadata
            HStack {
                Text("by \(fact.userName)")
                    .font(.caption2)
                    .foregroundStyle(.secondary)

                Spacer()

                Text(fact.createdAt, style: .relative)
                    .font(.caption2)
                    .foregroundStyle(.secondary)
            }

            // Voting buttons
            HStack(spacing: 16) {
                Button {
                    onVote(.upvote)
                } label: {
                    Label("\(fact.upvotes)", systemImage: "hand.thumbsup.fill")
                        .font(.caption)
                        .foregroundStyle(userVote?.voteType == .upvote ? .blue : .secondary)
                }

                Button {
                    onVote(.downvote)
                } label: {
                    Label("\(fact.downvotes)", systemImage: "hand.thumbsdown.fill")
                        .font(.caption)
                        .foregroundStyle(userVote?.voteType == .downvote ? .red : .secondary)
                }

                Spacer()

                Menu {
                    Button(role: .destructive) {
                        onVote(.flagInaccurate)
                    } label: {
                        Label("Flag as Inaccurate", systemImage: "exclamationmark.triangle")
                    }

                    Button(role: .destructive) {
                        onVote(.flagSpam)
                    } label: {
                        Label("Flag as Spam", systemImage: "flag")
                    }
                } label: {
                    Image(systemName: "ellipsis.circle")
                        .foregroundStyle(.secondary)
                }
            }
        }
        .padding(.vertical, 4)
    }
}

/// Sheet for adding a new community fact.
struct AddFactView: View {
    let poi: POI
    let narrationRepository: NarrationRepository
    let userId: String
    let onSubmit: () -> Void

    @Environment(\.dismiss) private var dismiss

    @State private var factText = ""
    @State private var source = ""
    @State private var category: FactCategory = .general
    @State private var isSubmitting = false

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Text("Share an interesting fact about \(poi.name)")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }

                Section("Your Fact") {
                    TextEditor(text: $factText)
                        .frame(height: 100)
                        .overlay(alignment: .topLeading) {
                            if factText.isEmpty {
                                Text("Enter your fact here...")
                                    .foregroundStyle(.secondary)
                                    .padding(8)
                                    .allowsHitTesting(false)
                            }
                        }
                }

                Section("Source (Optional)") {
                    TextField("e.g., Wikipedia, local museum, etc.", text: $source)
                }

                Section("Category") {
                    Picker("Category", selection: $category) {
                        ForEach(FactCategory.allCases, id: \.self) { category in
                            Label(category.rawValue, systemImage: category.icon)
                                .tag(category)
                        }
                    }
                }
            }
            .navigationTitle("Add Fact")
            #if canImport(UIKit)
            .navigationBarTitleDisplayMode(.inline)
            #endif
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") {
                        dismiss()
                    }
                }

                ToolbarItem(placement: .confirmationAction) {
                    Button("Submit") {
                        Task {
                            await submitFact()
                        }
                    }
                    .disabled(factText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || isSubmitting)
                }
            }
        }
    }

    private func submitFact() async {
        isSubmitting = true
        defer { isSubmitting = false }

        let fact = UserContributedFact(
            poiId: poi.id,
            userId: userId,
            userName: "Current User", // Replace with actual user name
            factText: factText.trimmingCharacters(in: .whitespacesAndNewlines),
            source: source.isEmpty ? nil : source,
            category: category
        )

        do {
            try await narrationRepository.submitFact(fact)
            onSubmit()
            dismiss()
        } catch {
            print("Failed to submit fact: \(error)")
        }
    }
}

#Preview {
    CommunityFactsView(
        poi: POI(
            id: UUID(),
            name: "Grand Canyon",
            category: .park,
            location: GeoLocation(latitude: 36.1069, longitude: -112.1129)
        ),
        narrationRepository: MockNarrationRepository(),
        userId: "user123"
    )
}

// Mock repository for preview
final class MockNarrationRepository: NarrationRepository, @unchecked Sendable {
    func getNarration(for poi: POI, userWantsUnverifiedFacts: Bool, context: NarrationContext) async throws -> POINarration {
        fatalError("Not implemented")
    }

    func saveNarration(_ narration: POINarration) async throws {}

    func recordNarrationUsage(narrationId: UUID) async throws {}

    func reportNarrationInaccuracy(narrationId: UUID, userId: String, reason: String) async throws {}

    func rateNarration(narrationId: UUID, userId: String, rating: Int) async throws {}

    func getFacts(for poiId: UUID, includeUnverified: Bool) async throws -> [UserContributedFact] {
        return []
    }

    func getVerifiedFacts(for poiId: UUID) async throws -> [UserContributedFact] {
        return []
    }

    func submitFact(_ fact: UserContributedFact) async throws {}

    func updateFact(_ fact: UserContributedFact) async throws {}

    func deleteFact(id: UUID) async throws {}

    func vote(on factId: UUID, userId: String, voteType: VoteType) async throws {}

    func removeVote(on factId: UUID, userId: String) async throws {}

    func getUserVote(on factId: UUID, userId: String) async throws -> FactVote? {
        return nil
    }

    func getNarrationStats(for poiId: UUID) async throws -> NarrationStats {
        return NarrationStats(currentNarration: nil, verifiedFactsCount: 0, unverifiedFactsCount: 0, totalFacts: 0, averageFactScore: 0)
    }
}
