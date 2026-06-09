import SwiftUI
import AIRoadTripToursCore
import AIRoadTripToursServices

/// Main view for managing a collaborative tour.
@available(iOS 17.0, *)
public struct CollaborativeTourView: View {
    @Environment(AppState.self) private var appState
    @State private var tour: CollaborativeTour
    @State private var showInviteSheet = false
    @State private var showContributionReview = false
    @State private var selectedContribution: TourContribution?

    private let marketplaceService = MarketplaceService()

    public init(tour: CollaborativeTour) {
        self._tour = State(initialValue: tour)
    }

    public var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    // Tour Header
                    VStack(alignment: .leading, spacing: 8) {
                        Text(tour.title)
                            .font(.title)
                            .bold()

                        Text(tour.description)
                            .font(.body)
                            .foregroundStyle(.secondary)

                        HStack {
                            Label("\(tour.pois.count) POIs", systemImage: "mappin.circle.fill")
                            Text("•")
                            Label("\(tour.contributors.count) Contributors", systemImage: "person.2.fill")
                            Text("•")
                            Label("v\(tour.version)", systemImage: "clock.arrow.circlepath")
                        }
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    }
                    .padding(.horizontal)

                    // Pending Contributions
                    if !tour.pendingContributions.isEmpty {
                        VStack(alignment: .leading, spacing: 12) {
                            HStack {
                                Text("Pending Contributions")
                                    .font(.headline)

                                Spacer()

                                Text("\(tour.pendingContributions.count)")
                                    .font(.caption)
                                    .padding(.horizontal, 8)
                                    .padding(.vertical, 4)
                                    .background(Color.orange.opacity(0.2))
                                    .foregroundStyle(.orange)
                                    .cornerRadius(12)
                            }
                            .padding(.horizontal)

                            ForEach(tour.pendingContributions) { contribution in
                                ContributionRow(contribution: contribution)
                                    .padding(.horizontal)
                                    .onTapGesture {
                                        selectedContribution = contribution
                                        showContributionReview = true
                                    }
                            }
                        }
                    }

                    // Contributors
                    VStack(alignment: .leading, spacing: 12) {
                        HStack {
                            Text("Contributors")
                                .font(.headline)

                            Spacer()

                            Button {
                                showInviteSheet = true
                            } label: {
                                Label("Invite", systemImage: "person.badge.plus")
                                    .font(.caption)
                            }
                        }
                        .padding(.horizontal)

                        ForEach(tour.contributors) { contributor in
                            ContributorRow(contributor: contributor)
                                .padding(.horizontal)
                        }
                    }

                    // POIs
                    VStack(alignment: .leading, spacing: 12) {
                        Text("Points of Interest")
                            .font(.headline)
                            .padding(.horizontal)

                        ForEach(tour.pois) { poi in
                            CollaborativePOIRow(poi: poi)
                                .padding(.horizontal)
                        }

                        Button {
                            // TODO: Add POI
                        } label: {
                            Label("Add POI", systemImage: "plus.circle")
                                .frame(maxWidth: .infinity)
                                .padding()
                                .background(Color.blue.opacity(0.1))
                                .foregroundStyle(.blue)
                                .cornerRadius(12)
                        }
                        .padding(.horizontal)
                    }
                }
                .padding(.vertical)
            }
            .navigationTitle("Collaborative Tour")
            #if os(iOS)
            .navigationBarTitleDisplayMode(.inline)
            #endif
            .toolbar {
                ToolbarItem(placement: .primaryAction) {
                    Menu {
                        Button {
                            // TODO: Edit tour details
                        } label: {
                            Label("Edit Details", systemImage: "pencil")
                        }

                        Button {
                            // TODO: Manage permissions
                        } label: {
                            Label("Manage Permissions", systemImage: "lock.shield")
                        }

                        Divider()

                        Button(role: .destructive) {
                            // TODO: Delete tour
                        } label: {
                            Label("Delete Tour", systemImage: "trash")
                        }
                    } label: {
                        Image(systemName: "ellipsis.circle")
                    }
                }
            }
            .sheet(isPresented: $showInviteSheet) {
                InviteCollaboratorSheet(tour: tour)
            }
            .sheet(item: $selectedContribution) { contribution in
                ContributionReviewSheet(
                    contribution: contribution,
                    onAccept: { acceptContribution(contribution) },
                    onReject: { rejectContribution(contribution) }
                )
            }
        }
    }

    private func acceptContribution(_ contribution: TourContribution) {
        // TODO: Apply contribution to tour
        tour.pendingContributions.removeAll { $0.id == contribution.id }
        var accepted = contribution
        // Update status would happen here
        tour.acceptedContributions.append(accepted)
        tour.version += 1
    }

    private func rejectContribution(_ contribution: TourContribution) {
        tour.pendingContributions.removeAll { $0.id == contribution.id }
    }
}

// MARK: - Contribution Row

struct ContributionRow: View {
    let contribution: TourContribution

    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: iconForType(contribution.type))
                .foregroundStyle(.blue)
                .frame(width: 32, height: 32)
                .background(Color.blue.opacity(0.1))
                .cornerRadius(8)

            VStack(alignment: .leading, spacing: 4) {
                Text(contribution.type.rawValue)
                    .font(.subheadline)
                    .fontWeight(.semibold)

                Text("by \(contribution.contributorName)")
                    .font(.caption)
                    .foregroundStyle(.secondary)

                Text(contribution.createdAt, style: .relative)
                    .font(.caption2)
                    .foregroundStyle(.secondary)
            }

            Spacer()

            ContributionStatusBadge(status: contribution.status)
        }
        .padding()
        .background(.thinMaterial)
        .cornerRadius(12)
    }

    private func iconForType(_ type: ContributionType) -> String {
        switch type {
        case .addPOI: return "mappin.circle.fill"
        case .editPOI: return "pencil.circle.fill"
        case .removePOI: return "minus.circle.fill"
        case .updateRoute: return "map.fill"
        case .addNarration: return "text.bubble.fill"
        case .editDescription: return "doc.text.fill"
        case .addTags: return "tag.fill"
        }
    }
}

private struct ContributionStatusBadge: View {
    let status: ContributionStatus

    var body: some View {
        Text(status.rawValue)
            .font(.caption2)
            .padding(.horizontal, 8)
            .padding(.vertical, 4)
            .background(color.opacity(0.2))
            .foregroundStyle(color)
            .cornerRadius(12)
    }

    private var color: Color {
        switch status {
        case .pending: return .orange
        case .accepted: return .green
        case .rejected: return .red
        }
    }
}

// MARK: - Contributor Row

struct ContributorRow: View {
    let contributor: TourContributor

    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: "person.circle.fill")
                .font(.title2)
                .foregroundStyle(.blue)

            VStack(alignment: .leading, spacing: 4) {
                Text(contributor.userName)
                    .font(.subheadline)
                    .fontWeight(.semibold)

                Text(contributor.role.rawValue)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }

            Spacer()

            VStack(alignment: .trailing, spacing: 4) {
                Text("\(contributor.contributionCount)")
                    .font(.subheadline)
                    .fontWeight(.semibold)
                Text("contributions")
                    .font(.caption2)
                    .foregroundStyle(.secondary)
            }
        }
        .padding()
        .background(.thinMaterial)
        .cornerRadius(12)
    }
}

// MARK: - POI Row

private struct CollaborativePOIRow: View {
    let poi: POI

    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: "mappin.circle.fill")
                .foregroundStyle(.red)
                .font(.title3)

            VStack(alignment: .leading, spacing: 4) {
                Text(poi.name)
                    .font(.subheadline)
                    .fontWeight(.semibold)

                if let description = poi.description {
                    Text(description)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .lineLimit(2)
                }
            }

            Spacer()
        }
        .padding()
        .background(.thinMaterial)
        .cornerRadius(12)
    }
}

// MARK: - Invite Collaborator Sheet

@available(iOS 17.0, *)
struct InviteCollaboratorSheet: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(AppState.self) private var appState

    let tour: CollaborativeTour

    @State private var inviteeId = ""
    @State private var selectedRole: ContributorRole = .contributor
    @State private var selectedPermissions: Set<TourPermission> = [.addPOI, .editRoute]
    @State private var message = ""

    private let marketplaceService = MarketplaceService()

    var body: some View {
        NavigationStack {
            Form {
                Section("Invite User") {
                    TextField("User ID", text: $inviteeId)
                        .textContentType(.username)

                    TextField("Personal Message (Optional)", text: $message, axis: .vertical)
                        .lineLimit(2...4)
                }

                Section("Role") {
                    Picker("Role", selection: $selectedRole) {
                        ForEach([ContributorRole.editor, .contributor, .viewer], id: \.self) { role in
                            Text(role.rawValue).tag(role)
                        }
                    }
                    .pickerStyle(.segmented)
                }

                Section("Permissions") {
                    ForEach([TourPermission.edit, .addPOI, .removePOI, .editRoute, .editMetadata], id: \.self) { permission in
                        Toggle(permission.rawValue, isOn: Binding(
                            get: { selectedPermissions.contains(permission) },
                            set: { isOn in
                                if isOn {
                                    selectedPermissions.insert(permission)
                                } else {
                                    selectedPermissions.remove(permission)
                                }
                            }
                        ))
                    }
                }
            }
            .navigationTitle("Invite Collaborator")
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
                    Button("Send Invite") {
                        Task {
                            await sendInvite()
                        }
                    }
                    .disabled(inviteeId.isEmpty)
                }
            }
        }
    }

    private func sendInvite() async {
        guard let user = appState.currentUser,
              let inviteeUUID = UUID(uuidString: inviteeId) else {
            return
        }

        _ = await marketplaceService.inviteCollaborator(
            tourId: tour.id,
            tourTitle: tour.title,
            inviterId: user.id,
            inviterName: user.displayName,
            inviteeId: inviteeUUID,
            role: selectedRole,
            permissions: selectedPermissions,
            message: message.isEmpty ? nil : message
        )

        dismiss()
    }
}

// MARK: - Contribution Review Sheet

struct ContributionReviewSheet: View {
    @Environment(\.dismiss) private var dismiss
    let contribution: TourContribution
    let onAccept: () -> Void
    let onReject: () -> Void

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    // Contribution Header
                    VStack(alignment: .leading, spacing: 8) {
                        Text(contribution.type.rawValue)
                            .font(.title2)
                            .bold()

                        HStack {
                            Image(systemName: "person.circle.fill")
                                .foregroundStyle(.blue)
                            Text(contribution.contributorName)
                                .font(.subheadline)
                                .foregroundStyle(.secondary)
                        }

                        Text(contribution.createdAt, style: .relative)
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                    .padding()

                    Divider()

                    // Contribution Details
                    VStack(alignment: .leading, spacing: 12) {
                        Text("Changes")
                            .font(.headline)

                        Text("Review the proposed changes before accepting or rejecting this contribution.")
                            .font(.body)
                            .foregroundStyle(.secondary)

                        // TODO: Display contribution data based on type
                    }
                    .padding()
                }
            }
            .navigationTitle("Review Contribution")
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
                HStack(spacing: 16) {
                    Button(role: .destructive) {
                        onReject()
                        dismiss()
                    } label: {
                        Label("Reject", systemImage: "xmark.circle.fill")
                            .frame(maxWidth: .infinity)
                            .padding()
                            .background(Color.red.opacity(0.1))
                            .foregroundStyle(.red)
                            .cornerRadius(12)
                    }

                    Button {
                        onAccept()
                        dismiss()
                    } label: {
                        Label("Accept", systemImage: "checkmark.circle.fill")
                            .frame(maxWidth: .infinity)
                            .padding()
                            .background(Color.green)
                            .foregroundStyle(.white)
                            .cornerRadius(12)
                    }
                }
                .padding()
                .background(.ultraThinMaterial)
            }
        }
    }
}

// MARK: - Invitations View

@available(iOS 17.0, *)
public struct TourInvitationsView: View {
    @Environment(AppState.self) private var appState
    @State private var invitations: [TourInvitation] = []

    private let marketplaceService = MarketplaceService()

    public init() {}

    public var body: some View {
        List {
            if invitations.isEmpty {
                ContentUnavailableView(
                    "No Invitations",
                    systemImage: "envelope",
                    description: Text("You'll see collaboration invitations here")
                )
            } else {
                ForEach(invitations) { invitation in
                    InvitationRow(invitation: invitation)
                }
            }
        }
        .navigationTitle("Invitations")
        .task {
            await loadInvitations()
        }
    }

    private func loadInvitations() async {
        // TODO: Fetch invitations from backend
        invitations = []
    }
}

struct InvitationRow: View {
    let invitation: TourInvitation

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(invitation.tourTitle)
                .font(.headline)

            HStack {
                Image(systemName: "person.circle.fill")
                    .foregroundStyle(.blue)
                Text("from \(invitation.inviterName)")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }

            Text("Role: \(invitation.role.rawValue)")
                .font(.caption)
                .foregroundStyle(.secondary)

            if invitation.status == .pending {
                HStack(spacing: 12) {
                    Button(role: .destructive) {
                        // TODO: Decline invitation
                    } label: {
                        Text("Decline")
                            .font(.caption)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 6)
                            .background(Color.red.opacity(0.1))
                            .foregroundStyle(.red)
                            .cornerRadius(8)
                    }

                    Button {
                        // TODO: Accept invitation
                    } label: {
                        Text("Accept")
                            .font(.caption)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 6)
                            .background(Color.green)
                            .foregroundStyle(.white)
                            .cornerRadius(8)
                    }
                }
            } else {
                ContributionStatusBadge(status: invitationStatusToContributionStatus(invitation.status))
            }
        }
        .padding(.vertical, 8)
    }

    private func invitationStatusToContributionStatus(_ status: InvitationStatus) -> ContributionStatus {
        switch status {
        case .pending: return .pending
        case .accepted: return .accepted
        case .declined, .expired: return .rejected
        }
    }
}

#Preview("Collaborative Tour") {
    CollaborativeTourView(tour: CollaborativeTour(
        title: "Oregon Coast Explorer",
        description: "A community-curated tour of the stunning Oregon coastline",
        ownerId: UUID(),
        contributors: [
            TourContributor(
                userId: UUID(),
                userName: "Sarah Johnson",
                role: .editor,
                permissions: [.edit, .addPOI, .editRoute],
                contributionCount: 12
            )
        ],
        category: .coastal
    ))
    .environment(AppState())
}

#Preview("Invitations") {
    TourInvitationsView()
        .environment(AppState())
}
