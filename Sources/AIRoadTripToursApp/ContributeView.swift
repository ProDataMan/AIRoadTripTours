import SwiftUI
import AIRoadTripToursCore

/// View displaying contribution guidelines and token rewards program.
@available(iOS 17.0, *)
public struct ContributeView: View {
    @Environment(AppState.self) private var appState

    public init() {}

    public var body: some View {
        List {
            // Token Balance Section
            if let user = appState.currentUser {
                Section {
                    VStack(alignment: .center, spacing: 12) {
                        Image(systemName: "star.circle.fill")
                            .font(.system(size: 60))
                            .foregroundStyle(.yellow)

                        Text("\(user.tokenBalance)")
                            .font(.system(size: 48, weight: .bold))
                            .foregroundStyle(.primary)

                        Text("Tokens")
                            .font(.headline)
                            .foregroundStyle(.secondary)

                        HStack(spacing: 20) {
                            VStack(spacing: 4) {
                                Text("\(user.totalTokensEarned)")
                                    .font(.title3)
                                    .fontWeight(.semibold)
                                Text("Earned")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }

                            Divider()
                                .frame(height: 30)

                            VStack(spacing: 4) {
                                Text("\(user.totalTokensSpent)")
                                    .font(.title3)
                                    .fontWeight(.semibold)
                                Text("Spent")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                        }
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 12)
                }

                Section {
                    Text("Earn tokens by contributing to the AI Road Trip Tours community. Tokens can be used to unlock premium tours and features.")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
            }

            // Contribution Guidelines
            Section("Guidelines") {
                Text("Follow these guidelines to earn tokens and contribute to the community.")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }

            // Photo Upload Guidelines
            Section {
                HStack {
                    Image(systemName: "camera.fill")
                        .foregroundStyle(.blue)
                        .frame(width: 30)

                    VStack(alignment: .leading, spacing: 4) {
                        Text("Add Photos")
                            .font(.headline)
                        Text("+1 token per photo")
                            .font(.caption)
                            .foregroundStyle(.green)
                    }

                    Spacer()
                }

                ForEach(PhotoGuidelines.requirements, id: \.self) { requirement in
                    HStack(alignment: .top, spacing: 8) {
                        Image(systemName: "checkmark.circle.fill")
                            .foregroundStyle(.green)
                            .font(.caption)
                        Text(requirement)
                            .font(.caption)
                    }
                }
            } header: {
                Text("Photo Requirements")
            }

            // Place Review Guidelines
            Section {
                HStack {
                    Image(systemName: "star.fill")
                        .foregroundStyle(.orange)
                        .frame(width: 30)

                    VStack(alignment: .leading, spacing: 4) {
                        Text("Review Places")
                            .font(.headline)
                        Text("+2 tokens per review")
                            .font(.caption)
                            .foregroundStyle(.green)
                    }

                    Spacer()
                }

                ForEach(RewardActionType.placeReview.guidelines, id: \.self) { guideline in
                    HStack(alignment: .top, spacing: 8) {
                        Image(systemName: "checkmark.circle.fill")
                            .foregroundStyle(.green)
                            .font(.caption)
                        Text(guideline)
                            .font(.caption)
                    }
                }
            } header: {
                Text("Review Guidelines")
            }

            // Narration Suggestions
            Section {
                HStack {
                    Image(systemName: "lightbulb.fill")
                        .foregroundStyle(.yellow)
                        .frame(width: 30)

                    VStack(alignment: .leading, spacing: 4) {
                        Text("Suggest Narrations")
                            .font(.headline)
                        Text("+2 tokens per suggestion")
                            .font(.caption)
                            .foregroundStyle(.green)
                    }

                    Spacer()
                }

                ForEach(RewardActionType.narrationSuggestion.guidelines, id: \.self) { guideline in
                    HStack(alignment: .top, spacing: 8) {
                        Image(systemName: "checkmark.circle.fill")
                            .foregroundStyle(.green)
                            .font(.caption)
                        Text(guideline)
                            .font(.caption)
                    }
                }
            } header: {
                Text("Narration Suggestions")
            } footer: {
                Text("Example: 'Best picnic table is down by the river under the tree' with a photo for verification")
                    .font(.caption)
            }

            // Tour Creation
            Section {
                HStack {
                    Image(systemName: "map.fill")
                        .foregroundStyle(.purple)
                        .frame(width: 30)

                    VStack(alignment: .leading, spacing: 4) {
                        Text("Create Tours")
                            .font(.headline)
                        Text("+5 tokens per tour")
                            .font(.caption)
                            .foregroundStyle(.green)
                    }

                    Spacer()
                }

                ForEach(RewardActionType.tourCreation.guidelines, id: \.self) { guideline in
                    HStack(alignment: .top, spacing: 8) {
                        Image(systemName: "checkmark.circle.fill")
                            .foregroundStyle(.green)
                            .font(.caption)
                        Text(guideline)
                            .font(.caption)
                    }
                }
            } header: {
                Text("Tour Creation Guidelines")
            }

            // Tour Reviews
            Section {
                HStack {
                    Image(systemName: "heart.fill")
                        .foregroundStyle(.red)
                        .frame(width: 30)

                    VStack(alignment: .leading, spacing: 4) {
                        Text("Receive Reviews")
                            .font(.headline)
                        Text("+1 token per 5-star review")
                            .font(.caption)
                            .foregroundStyle(.green)
                    }

                    Spacer()
                }

                ForEach(RewardActionType.tourReview.guidelines, id: \.self) { guideline in
                    HStack(alignment: .top, spacing: 8) {
                        Image(systemName: "checkmark.circle.fill")
                            .foregroundStyle(.green)
                            .font(.caption)
                        Text(guideline)
                            .font(.caption)
                    }
                }
            } header: {
                Text("Earning Reviews")
            }

            // Token Usage
            Section("Using Tokens") {
                VStack(alignment: .leading, spacing: 12) {
                    HStack(alignment: .top, spacing: 8) {
                        Image(systemName: "gift.fill")
                            .foregroundStyle(.blue)
                        Text("Unlock premium tours created by the community")
                            .font(.caption)
                    }

                    HStack(alignment: .top, spacing: 8) {
                        Image(systemName: "globe")
                            .foregroundStyle(.blue)
                        Text("Access exclusive content and features")
                            .font(.caption)
                    }

                    HStack(alignment: .top, spacing: 8) {
                        Image(systemName: "sparkles")
                            .foregroundStyle(.blue)
                        Text("Support tour creators and the community")
                            .font(.caption)
                    }
                }
            }
        }
        .navigationTitle("Contribute")
        #if os(iOS)
        .navigationBarTitleDisplayMode(.large)
        #endif
    }
}

#Preview {
    NavigationStack {
        ContributeView()
            .environment(AppState())
    }
}
