import SwiftUI
import MapKit
import AIRoadTripToursCore
import AIRoadTripToursServices

/// Enter a start and a destination, see every sight you'll pass that's visible from the road,
/// then hear them narrated as you drive (or in a simulated drive).
@available(iOS 17.0, *)
public struct DriveTourView: View {
    @Environment(AppState.self) private var appState
    @State private var session = DriveTourSession()
    @State private var startText = ""
    @State private var destinationText = ""
    @State private var cameraPosition: MapCameraPosition = .automatic
    @State private var showServerSettings = false
    @State private var composing: ComposeTarget?
    @State private var addingPhotoTo: DriveByStop?
    @State private var viewingPhotosOf: DriveByStop?

    private struct ComposeTarget: Identifiable {
        let stop: DriveByStop
        let isCorrection: Bool
        /// Set when correcting a story that was flagged while listening.
        var flag: NarrationFlag?
        var id: String { flag?.id.uuidString ?? "\(stop.id)-\(isCorrection)" }
    }

    private let simulationSpeeds: [Double] = [25, 35, 45, 55, 65]

    public init() {}

    public var body: some View {
        NavigationStack {
            List {
                tripSection

                if session.mode != .driving, session.mode != .simulating, !session.flaggedStories.isEmpty {
                    flaggedStoriesSection
                }

                if let plan = session.plan {
                    mapSection(plan)
                    driveSection(plan)
                    if session.nowPlaying != nil || session.flagTarget != nil || session.undoableFlag != nil {
                        nowPlayingSection
                    }
                    stopsSection(plan)
                }
            }
            .navigationTitle("Drive A → B")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        showServerSettings = true
                    } label: {
                        if let account = session.account {
                            Label("\(account.xp) XP", systemImage: "person.crop.circle.badge.checkmark")
                                .labelStyle(.titleAndIcon)
                        } else {
                            Label("Server", systemImage: "person.crop.circle")
                        }
                    }
                }
            }
            .sheet(isPresented: $showServerSettings) {
                ServerSettingsView(session: session, defaultName: firstName)
            }
            .sheet(item: $composing) { target in
                CommunityDetailComposerView(
                    session: session, stop: target.stop, isCorrection: target.isCorrection, heardText: target.flag?.target.text
                ) {
                    if let flag = target.flag { session.removeFlag(flag) }
                }
            }
            .sheet(item: $addingPhotoTo) { stop in
                SightPhotoUploadView(session: session, stop: stop)
            }
            .sheet(item: $viewingPhotosOf) { stop in
                SightPhotoGalleryView(session: session, stop: stop)
            }
            .task { await session.refreshAccount() }
        }
    }

    // MARK: - Sections

    private var tripSection: some View {
        Section {
            TextField("Start (leave blank for current location)", text: $startText)
                .textInputAutocapitalization(.words)
            TextField("Destination", text: $destinationText)
                .textInputAutocapitalization(.words)
                .submitLabel(.go)
                .onSubmit(planTrip)

            Button(action: planTrip) {
                Label("Find what I'll see", systemImage: "binoculars.fill")
            }
            .disabled(destinationText.trimmingCharacters(in: .whitespaces).isEmpty || session.mode == .planning)

            if session.mode == .planning {
                HStack(spacing: 8) {
                    ProgressView()
                    Text(session.statusMessage ?? "Planning…")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }
            } else if let status = session.statusMessage {
                Text(status)
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }

            if let error = session.errorMessage {
                Text(error)
                    .font(.footnote)
                    .foregroundStyle(.red)
            }
        } header: {
            Text("Trip")
        } footer: {
            Text("Only places likely to be visible from the road are kept. The story for each place is written once and saved for future trips; the intro and outro are made fresh for every drive.")
        }
    }

    private func mapSection(_ plan: DriveByTourPlan) -> some View {
        Section {
            Map(position: $cameraPosition) {
                MapPolyline(coordinates: plan.route.points.map(\.coordinate))
                    .stroke(.blue, lineWidth: 4)
                ForEach(plan.stops) { stop in
                    Marker(stop.poi.name, systemImage: icon(for: stop.poi.category), coordinate: stop.poi.location.coordinate)
                        .tint(session.narratedStopIDs.contains(stop.id) ? .green : .orange)
                }
                if let car = session.carLocation {
                    Annotation("You", coordinate: car.coordinate) {
                        Image(systemName: "car.fill")
                            .foregroundStyle(.white)
                            .padding(6)
                            .background(.blue, in: Circle())
                    }
                }
            }
            .frame(height: 280)
            .listRowInsets(EdgeInsets())
        } footer: {
            Text("\(plan.originName) → \(plan.destinationName) · \(miles(plan.route.totalMeters)) mi · about \(Int((plan.expectedTravelTime / 60).rounded())) min")
        }
    }

    private func driveSection(_ plan: DriveByTourPlan) -> some View {
        Section("Drive") {
            switch session.mode {
            case .simulating, .driving:
                LabeledContent("Progress", value: "\(miles(session.alongMeters)) of \(miles(plan.route.totalMeters)) mi")
                if session.isOffRoute {
                    Label("You're off the planned route", systemImage: "exclamationmark.triangle.fill")
                        .foregroundStyle(.orange)
                }
                if session.mode == .simulating {
                    Button {
                        session.skipToNextStop()
                    } label: {
                        Label("Skip ahead to the next sight", systemImage: "forward.end.fill")
                    }
                }
                Button(role: .destructive) {
                    session.stopDrive()
                } label: {
                    Label("Stop", systemImage: "stop.fill")
                }
            default:
                Picker("Simulated speed", selection: $session.simulationSpeedMph) {
                    ForEach(simulationSpeeds, id: \.self) { speed in
                        Text("\(Int(speed)) mph").tag(speed)
                    }
                }
                Button {
                    session.listenerName = firstName
                    session.startSimulation()
                } label: {
                    Label("Simulate the drive", systemImage: "play.circle.fill")
                }
                .disabled(plan.stops.isEmpty)
                Button {
                    session.listenerName = firstName
                    session.startLiveDrive()
                } label: {
                    Label("Start real drive (GPS)", systemImage: "location.fill")
                }
                .disabled(plan.stops.isEmpty)
            }
        }
    }

    private var nowPlayingSection: some View {
        Section(session.nowPlaying.map { "Now playing · \($0.part)" } ?? "Just played") {
            if let playing = session.nowPlaying {
                VStack(alignment: .leading, spacing: 6) {
                    Text(playing.stopName).font(.headline)
                    Text(playing.text).font(.callout)
                }
            }
            if session.undoableFlag != nil {
                HStack {
                    Label("Flagged", systemImage: "checkmark.circle.fill").font(.headline)
                    Spacer()
                    Button("Undo") { session.undoFlag() }
                        .buttonStyle(.bordered)
                        .controlSize(.large)
                }
                .frame(minHeight: 64)
            } else if let target = session.flagTarget {
                flagButton(target)
            }
        }
        .sensoryFeedback(.success, trigger: session.undoableFlag?.id) { _, new in new != nil }
    }

    /// One large button and no questions, because the listener may be driving.
    private func flagButton(_ target: NarrationFlagTarget) -> some View {
        let isFlagged = session.flags.contains(target)
        return VStack(spacing: 6) {
            Button { session.flagCurrent() } label: {
                Label(isFlagged ? "Flagged" : "That's wrong", systemImage: isFlagged ? "checkmark" : "hand.thumbsdown.fill")
                    .font(.title3.weight(.semibold))
                    .frame(maxWidth: .infinity, minHeight: 48)
            }
            .buttonStyle(.borderedProminent)
            .tint(.orange)
            .controlSize(.large)
            .disabled(isFlagged)
            Text(flagSubject(target)).font(.caption).foregroundStyle(.secondary)
        }
        .accessibilityElement(children: .combine)
    }

    private func flagSubject(_ target: NarrationFlagTarget) -> String {
        switch target.kind {
        case .story: return "The story of \(target.stop.poi.name)"
        case .detail(_, let contributorName): return "The detail from \(contributorName)"
        }
    }

    private var flaggedStoriesSection: some View {
        Section {
            ForEach(session.flaggedStories) { flag in
                VStack(alignment: .leading, spacing: 8) {
                    Text(flag.target.stop.poi.name).font(.headline)
                    Text(flag.target.text).font(.callout).foregroundStyle(.secondary).lineLimit(3)
                    HStack {
                        Button("Write a correction") {
                            composing = ComposeTarget(stop: flag.target.stop, isCorrection: true, flag: flag)
                        }
                        .buttonStyle(.bordered)
                        Button("Dismiss") { session.removeFlag(flag) }
                            .buttonStyle(.borderless)
                            .padding(.leading, 8)
                    }
                }
                .padding(.vertical, 4)
            }
        } header: {
            Text("You flagged these")
        } footer: {
            Text("Stories you marked as wrong while listening. They're only on this phone until you send a correction.")
        }
    }

    private func stopsSection(_ plan: DriveByTourPlan) -> some View {
        Section {
            ForEach(plan.stops) { stop in
                stopRow(stop)
                    .contentShape(Rectangle())
                    .onTapGesture {
                        session.listenerName = firstName
                        session.preview(stop)
                    }
                    .contextMenu {
                        Button {
                            session.listenerName = firstName
                            session.preview(stop)
                        } label: { Label("Hear narration", systemImage: "play.fill") }
                        if session.account != nil {
                            Button {
                                composing = ComposeTarget(stop: stop, isCorrection: false)
                            } label: { Label("Add a community detail", systemImage: "text.bubble") }
                            Button {
                                composing = ComposeTarget(stop: stop, isCorrection: true)
                            } label: { Label("Suggest a correction", systemImage: "exclamationmark.bubble") }
                            Button {
                                viewingPhotosOf = stop
                            } label: { Label("See photos", systemImage: "photo.on.rectangle.angled") }
                            Button {
                                addingPhotoTo = stop
                            } label: { Label("Add a photo", systemImage: "photo.badge.plus") }
                        }
                    }
            }
        } header: {
            Text("\(plan.stops.count) sights in order")
        } footer: {
            Text("Tap a sight to hear its full narration (intro, story, community details, outro). Touch and hold to add a community detail or photo, or suggest a correction (needs the server). While it plays, tap \"That's wrong\" to flag a mistake. \(plan.hiddenCandidateCount) nearby places were skipped as not visible from the road or too close to another sight.")
        }
    }

    private func stopRow(_ stop: DriveByStop) -> some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: statusIcon(for: stop))
                .foregroundStyle(statusColor(for: stop))
                .frame(width: 22)
            VStack(alignment: .leading, spacing: 3) {
                Text(stop.poi.name).font(.body.weight(.medium))
                Text("Mile \(miles(stop.alongRouteMeters)) · \(sideText(stop.side)) · \(offsetText(stop.offsetMeters))")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                Text(stop.poi.category.rawValue + " · " + sourceText(for: stop))
                    .font(.caption2)
                    .foregroundStyle(.secondary)
            }
            if session.account != nil {
                Spacer(minLength: 0)
                Button {
                    viewingPhotosOf = stop
                } label: {
                    Image(systemName: "photo.on.rectangle.angled")
                        .frame(minWidth: 44, minHeight: 44)
                }
                .buttonStyle(.borderless)
                .accessibilityLabel("Photos of \(stop.poi.name)")
            }
        }
    }

    // MARK: - Actions and formatting

    private func planTrip() {
        let start = startText
        let destination = destinationText
        guard !destination.trimmingCharacters(in: .whitespaces).isEmpty else { return }
        cameraPosition = .automatic
        Task { await session.plan(from: start, to: destination) }
    }

    private var firstName: String? {
        appState.currentUser?.displayName
            .split(separator: " ")
            .first
            .map(String.init)
    }

    private func miles(_ meters: Double) -> String {
        String(format: "%.1f", meters / 1_609.344)
    }

    private func offsetText(_ meters: Double) -> String {
        meters < RoutePolyline.onRoadThresholdMeters
            ? "on the road"
            : meters < 400 ? "\(Int((meters / 10).rounded() * 10)) m off road" : "\(miles(meters)) mi off road"
    }

    private func sideText(_ side: RoadSide) -> String {
        switch side {
        case .left: return "Left"
        case .right: return "Right"
        case .ahead: return "Ahead"
        }
    }

    private func sourceText(for stop: DriveByStop) -> String {
        switch session.narrationSources[stop.id] {
        case .ai?: return "Story saved (AI)"
        case .wikipedia?: return "Story saved (from Wikipedia, CC BY-SA)"
        case .basic?: return "Short story saved"
        case nil: return "Writing story…"
        }
    }

    private func statusIcon(for stop: DriveByStop) -> String {
        if session.nowPlaying?.stopName == stop.poi.name { return "speaker.wave.2.fill" }
        if session.narratedStopIDs.contains(stop.id) { return "checkmark.circle.fill" }
        if session.missedStopIDs.contains(stop.id) { return "minus.circle" }
        return stop.side == .left ? "arrow.up.left.circle" : stop.side == .right ? "arrow.up.right.circle" : "arrow.up.circle"
    }

    private func statusColor(for stop: DriveByStop) -> Color {
        if session.nowPlaying?.stopName == stop.poi.name { return .blue }
        if session.narratedStopIDs.contains(stop.id) { return .green }
        if session.missedStopIDs.contains(stop.id) { return .gray }
        return .orange
    }

    private func icon(for category: POICategory) -> String {
        switch category {
        case .museum: return "building.columns.fill"
        case .park, .hiking: return "tree.fill"
        case .beach, .lake, .waterfall: return "water.waves"
        case .scenic: return "mountain.2.fill"
        case .historicSite: return "building.2.fill"
        case .entertainment: return "star.fill"
        case .restaurant, .cafe: return "fork.knife"
        default: return "mappin"
        }
    }
}
