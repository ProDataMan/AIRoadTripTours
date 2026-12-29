import MapKit
import SwiftUI
import AIRoadTripToursCore
import AIRoadTripToursServices

/// Why a photo is reported by a traveler or rejected by a moderator.
enum PhotoProblem: String, CaseIterable, Identifiable {
    case face = "Recognizable face"
    case licensePlate = "Readable license plate"
    case wrongPlace = "Wrong place"
    case unsafe = "Unsafe or inappropriate"
    case quality = "Poor quality"

    var id: String { rawValue }

    /// Quality is a moderator's call, not a reason to hide a photo that was already approved.
    static let reportable: [PhotoProblem] = [.face, .licensePlate, .wrongPlace, .unsafe]
}

/// Downloads photos with the account's token and keeps recent ones in memory at the size they're shown.
@available(iOS 17.0, *)
@MainActor
final class SightPhotoLoader {
    static let shared = SightPhotoLoader()
    private let cache = NSCache<NSString, UIImage>()

    private init() {
        cache.totalCostLimit = 80 * 1024 * 1024
    }

    func image(id: UUID, maximumPixels: CGFloat) async throws -> UIImage {
        let key = "\(id.uuidString)-\(Int(maximumPixels))" as NSString
        if let cached = cache.object(forKey: key) { return cached }
        let data = try await CentralAPIClient.shared.photoData(id: id)
        guard let full = UIImage(data: data) else { throw URLError(.cannotDecodeContentData) }
        let scale = min(1, maximumPixels / max(full.size.width, full.size.height, 1))
        let size = CGSize(width: full.size.width * scale, height: full.size.height * scale)
        let image = await full.byPreparingThumbnail(ofSize: size) ?? full
        cache.setObject(image, forKey: key, cost: Int(size.width * size.height) * 4)
        return image
    }

    func clear() { cache.removeAllObjects() }
}

/// One photo, with loading and failure states.
@available(iOS 17.0, *)
struct SightPhotoImage: View {
    let photo: CentralAPIClient.SightPhoto
    let maximumPixels: CGFloat
    var contentMode: ContentMode = .fit
    var onLoad: () -> Void = {}

    @State private var image: UIImage?
    @State private var failed = false
    @State private var attempt = 0

    var body: some View {
        Group {
            if let image {
                Image(uiImage: image)
                    .resizable()
                    .aspectRatio(contentMode: contentMode)
                    .accessibilityLabel(photo.caption ?? "Photo of \(photo.placeName)")
            } else if failed {
                Button { attempt += 1 } label: {
                    Label("Try again", systemImage: "arrow.clockwise").labelStyle(.iconOnly)
                }
                .buttonStyle(.borderless)
                .frame(maxWidth: .infinity, minHeight: 100)
            } else {
                ProgressView().frame(maxWidth: .infinity, minHeight: 100)
            }
        }
        .task(id: attempt) {
            failed = false
            do {
                image = try await SightPhotoLoader.shared.image(id: photo.id, maximumPixels: maximumPixels)
                onLoad()
            } catch {
                if !Task.isCancelled { failed = true }
            }
        }
    }
}

// MARK: - Gallery

/// Approved photos of one sight.
@available(iOS 17.0, *)
struct SightPhotoGalleryView: View {
    let session: DriveTourSession
    let stop: DriveByStop
    @Environment(\.dismiss) private var dismiss

    @State private var photos: [CentralAPIClient.SightPhoto]?
    @State private var errorMessage: String?
    @State private var selected: CentralAPIClient.SightPhoto?
    @State private var isAdding = false

    var body: some View {
        NavigationStack {
            ScrollView {
                if let photos, !photos.isEmpty {
                    LazyVGrid(columns: [GridItem(.adaptive(minimum: 110), spacing: 4)], spacing: 4) {
                        ForEach(photos) { photo in
                            Button { selected = photo } label: {
                                Color.clear
                                    .aspectRatio(1, contentMode: .fit)
                                    .overlay { SightPhotoImage(photo: photo, maximumPixels: 500, contentMode: .fill) }
                                    .clipped()
                                    .contentShape(Rectangle())
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(4)
                }
            }
            .overlay { placeholder }
            .navigationTitle(stop.poi.name)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Done") { dismiss() } }
                ToolbarItem(placement: .primaryAction) {
                    Button { isAdding = true } label: { Label("Add a photo", systemImage: "plus") }
                }
            }
            .task { await load() }
            .refreshable { await load() }
            .sheet(isPresented: $isAdding) { SightPhotoUploadView(session: session, stop: stop) }
            .sheet(item: $selected) { photo in
                SightPhotoDetailView(photo: photo) { photos?.removeAll { $0.id == photo.id } }
            }
        }
    }

    @ViewBuilder private var placeholder: some View {
        if let errorMessage, photos == nil {
            ContentUnavailableView {
                Label("Photos couldn't be loaded", systemImage: "wifi.exclamationmark")
            } description: {
                Text(errorMessage)
            } actions: {
                Button("Try again") { Task { await load() } }
            }
        } else if let photos {
            if photos.isEmpty {
                ContentUnavailableView {
                    Label("No photos yet", systemImage: "photo.on.rectangle.angled")
                } description: {
                    Text("New photos appear here after a moderator checks them.")
                } actions: {
                    Button("Add a photo") { isAdding = true }
                }
            }
        } else {
            ProgressView()
        }
    }

    private func load() async {
        errorMessage = nil
        do {
            photos = try await CentralAPIClient.shared.photos(for: stop.poi)
        } catch {
            if !Task.isCancelled { errorMessage = error.localizedDescription }
        }
    }
}

/// One photo at full size. Travelers can report it; the person who took it can remove it.
@available(iOS 17.0, *)
struct SightPhotoDetailView: View {
    let photo: CentralAPIClient.SightPhoto
    let onRemoved: () -> Void
    @Environment(\.dismiss) private var dismiss

    @State private var isConfirmingRemoval = false
    @State private var isWorking = false
    @State private var message: String?

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    SightPhotoImage(photo: photo, maximumPixels: 2048)
                    if let caption = photo.caption { Text(caption) }
                    Text("Photo by \(photo.contributorName)").font(.footnote).foregroundStyle(.secondary)
                    if let message { Text(message).font(.footnote) }
                }
                .padding()
            }
            .navigationTitle(photo.placeName)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Done") { dismiss() } }
                ToolbarItem(placement: .primaryAction) {
                    if photo.isMine {
                        Button("Remove", role: .destructive) { isConfirmingRemoval = true }.disabled(isWorking)
                    } else {
                        Menu {
                            ForEach(PhotoProblem.reportable) { problem in
                                Button(problem.rawValue) { report(problem) }
                            }
                        } label: {
                            Label("Report this photo", systemImage: "flag")
                        }
                        .disabled(isWorking)
                    }
                }
            }
            .confirmationDialog("Remove your photo?", isPresented: $isConfirmingRemoval, titleVisibility: .visible) {
                Button("Remove photo", role: .destructive) { remove() }
            } message: {
                Text("It's deleted from the server for everyone. This can't be undone.")
            }
        }
    }

    private func report(_ problem: PhotoProblem) {
        run {
            try await CentralAPIClient.shared.reportPhoto(id: photo.id, reason: problem.rawValue)
            message = "Thanks. A moderator checks photos that several travelers report."
        }
    }

    private func remove() {
        run {
            try await CentralAPIClient.shared.deletePhoto(id: photo.id)
            onRemoved()
            dismiss()
        }
    }

    private func run(_ action: @escaping @MainActor () async throws -> Void) {
        isWorking = true
        message = nil
        Task {
            do { try await action() } catch { message = error.localizedDescription }
            isWorking = false
        }
    }
}

// MARK: - Your photos

/// Everything the signed-in user uploaded, with its status and the moderator's reason.
@available(iOS 17.0, *)
struct MySightPhotosView: View {
    @State private var photos: [CentralAPIClient.SightPhoto]?
    @State private var errorMessage: String?
    @State private var removing: CentralAPIClient.SightPhoto?

    var body: some View {
        List {
            if let errorMessage { Text(errorMessage).font(.footnote).foregroundStyle(.red) }
            ForEach(photos ?? []) { photo in
                HStack(spacing: 12) {
                    Group {
                        if photo.status == "rejected" {
                            // The server deletes rejected images.
                            Image(systemName: "photo").foregroundStyle(.secondary).accessibilityHidden(true)
                        } else {
                            SightPhotoImage(photo: photo, maximumPixels: 300, contentMode: .fill)
                        }
                    }
                    .frame(width: 72, height: 72)
                    .clipShape(RoundedRectangle(cornerRadius: 8))
                    VStack(alignment: .leading, spacing: 3) {
                        Text(photo.placeName)
                        Text(statusText(photo)).font(.caption).foregroundStyle(.secondary)
                    }
                }
                .swipeActions {
                    // No destructive role here: it would hide the row before the removal is confirmed.
                    Button("Remove") { removing = photo }.tint(.red)
                }
                .contextMenu {
                    Button("Remove", systemImage: "trash", role: .destructive) { removing = photo }
                }
            }
        }
        .overlay {
            if photos?.isEmpty == true {
                ContentUnavailableView("No photos yet", systemImage: "photo.stack", description: Text("Open a sight in the Drive tab to add one."))
            } else if photos == nil, errorMessage == nil {
                ProgressView()
            }
        }
        .navigationTitle("Your photos")
        .task { await load() }
        .refreshable { await load() }
        .confirmationDialog(
            "Remove your photo?",
            isPresented: Binding(get: { removing != nil }, set: { if !$0 { removing = nil } }),
            titleVisibility: .visible,
            presenting: removing
        ) { photo in
            Button("Remove photo", role: .destructive) { Task { await remove(photo) } }
        } message: { _ in
            Text("It's deleted from the server for everyone. This can't be undone.")
        }
    }

    private func statusText(_ photo: CentralAPIClient.SightPhoto) -> String {
        switch photo.status {
        case "approved": return "Visible to other travelers"
        case "rejected": return "Not accepted" + (photo.moderatorNote.map { ": \($0)" } ?? "")
        default: return "Waiting for a moderator"
        }
    }

    private func load() async {
        errorMessage = nil
        do {
            photos = try await CentralAPIClient.shared.myPhotos()
        } catch {
            if !Task.isCancelled { errorMessage = error.localizedDescription }
        }
    }

    private func remove(_ photo: CentralAPIClient.SightPhoto) async {
        do {
            try await CentralAPIClient.shared.deletePhoto(id: photo.id)
            photos?.removeAll { $0.id == photo.id }
        } catch {
            errorMessage = error.localizedDescription
        }
    }
}

// MARK: - Moderation

/// Moderators approve new and reported photos, or reject them with a reason.
@available(iOS 17.0, *)
struct PhotoModerationView: View {
    let session: DriveTourSession

    @State private var queue: [CentralAPIClient.PhotoToReview]?
    @State private var errorMessage: String?

    var body: some View {
        List {
            if let errorMessage { Text(errorMessage).font(.footnote).foregroundStyle(.red) }
            ForEach(queue ?? []) { item in
                Section {
                    PhotoReviewCard(item: item) { approved, note in
                        await decide(item, approved: approved, note: note)
                    }
                }
            }
        }
        .overlay {
            if queue?.isEmpty == true {
                ContentUnavailableView("All caught up", systemImage: "checkmark.shield", description: Text("There are no photos to check."))
            } else if queue == nil, errorMessage == nil {
                ProgressView()
            }
        }
        .navigationTitle("Photos to check")
        .task { await load() }
        .refreshable { await load() }
    }

    private func load() async {
        errorMessage = nil
        do {
            queue = try await CentralAPIClient.shared.photosToReview()
        } catch {
            if !Task.isCancelled { errorMessage = error.localizedDescription }
        }
    }

    private func decide(_ item: CentralAPIClient.PhotoToReview, approved: Bool, note: String?) async {
        do {
            try await CentralAPIClient.shared.moderatePhoto(id: item.id, approved: approved, note: note)
            queue?.removeAll { $0.id == item.id }
            await session.refreshAccount()
        } catch {
            // Most likely another moderator got there first, so show what's still waiting.
            let reason = error.localizedDescription
            await load()
            errorMessage = reason
        }
    }
}

@available(iOS 17.0, *)
private struct PhotoReviewCard: View {
    let item: CentralAPIClient.PhotoToReview
    let onDecision: (_ approved: Bool, _ note: String?) async -> Void

    @State private var hasLoaded = false
    @State private var isWorking = false
    @State private var rejecting: PhotoProblem?

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(item.photo.placeName).font(.headline)
            if item.reportCount > 0 {
                Label(reportText, systemImage: "flag.fill").font(.footnote).foregroundStyle(.orange)
            }
            SightPhotoImage(photo: item.photo, maximumPixels: 2048) { hasLoaded = true }
            if let caption = item.photo.caption { Text(caption) }
            Text("By \(item.photo.contributorName)").font(.footnote).foregroundStyle(.secondary)
            Button("Show the place in Maps", systemImage: "map") { openMap() }
                .buttonStyle(.borderless)
                .font(.footnote)
            HStack {
                Button("Approve") { decide(approved: true, note: nil) }
                    .buttonStyle(.borderedProminent)
                    .disabled(!hasLoaded || isWorking)
                Menu("Reject") {
                    ForEach(PhotoProblem.allCases) { problem in
                        Button(problem.rawValue) { rejecting = problem }
                    }
                }
                .disabled(isWorking)
                .padding(.horizontal, 12)
                if isWorking { ProgressView() }
            }
        }
        .padding(.vertical, 4)
        .confirmationDialog(
            "Reject this photo?",
            isPresented: Binding(get: { rejecting != nil }, set: { if !$0 { rejecting = nil } }),
            titleVisibility: .visible,
            presenting: rejecting
        ) { problem in
            Button("Reject and delete image", role: .destructive) { decide(approved: false, note: problem.rawValue) }
        } message: { problem in
            Text("Reason: \(problem.rawValue). The image is deleted for good, and the person who uploaded it sees the reason.")
        }
    }

    private var reportText: String {
        let people = item.reportCount == 1 ? "1 traveler" : "\(item.reportCount) travelers"
        let reasons = Set(item.reportReasons).sorted().joined(separator: ", ")
        return "Reported by \(people)" + (reasons.isEmpty ? "" : ": \(reasons)")
    }

    private func decide(approved: Bool, note: String?) {
        isWorking = true
        Task {
            await onDecision(approved, note)
            isWorking = false
        }
    }

    private func openMap() {
        let coordinate = CLLocationCoordinate2D(latitude: item.latitude, longitude: item.longitude)
        let mapItem = MKMapItem(placemark: MKPlacemark(coordinate: coordinate))
        mapItem.name = item.photo.placeName
        mapItem.openInMaps()
    }
}
