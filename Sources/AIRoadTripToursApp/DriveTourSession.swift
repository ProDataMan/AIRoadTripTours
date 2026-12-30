import Foundation
import CoreLocation
import Observation
import AIRoadTripToursCore
import AIRoadTripToursServices

/// Runs a drive-by tour: plans the route and sights, then narrates each sight as the car
/// (real GPS or a simulated car) approaches it.
///
/// Each sight is spoken in three parts:
/// 1. **Intro**, composed now for this trip (name, left/right, "in about 30 seconds", what you saw before).
/// 2. **Story**, the saved standard narration for the place, the same for every trip.
/// 3. **Outro**, composed now (what's next and how far).
@available(iOS 17.0, *)
@Observable
@MainActor
public final class DriveTourSession {

    public enum Mode: Equatable {
        case idle, planning, ready, simulating, driving, finished
    }

    public struct NowPlaying: Equatable {
        public let stopName: String
        public let part: String
        public let text: String
    }

    // MARK: - Observable state

    public private(set) var mode: Mode = .idle
    public private(set) var statusMessage: String?
    public private(set) var errorMessage: String?
    public private(set) var plan: DriveByTourPlan?
    /// Where each stop's standard narration came from, once it is ready.
    public private(set) var narrationSources: [UUID: StandardPOINarration.Source] = [:]
    public private(set) var carLocation: GeoLocation?
    public private(set) var alongMeters: Double = 0
    public private(set) var nowPlaying: NowPlaying?
    /// What "That's wrong" refers to: the last story or community detail heard. Nil when there's nothing to flag.
    public private(set) var flagTarget: NarrationFlagTarget?
    /// The flag that can still be undone.
    public private(set) var undoableFlag: NarrationFlag?
    public private(set) var flags = DriveTourSession.loadFlags()
    public private(set) var narratedStopIDs: [UUID] = []
    public private(set) var missedStopIDs: Set<UUID> = []
    public private(set) var isOffRoute = false

    public var simulationSpeedMph: Double = 35
    public var listenerName: String?

    // MARK: - Dependencies and internals

    private let corridor = RouteCorridorPOIService()
    private let provider = StandardNarrationProvider()
    private let audio = AVSpeechNarrationAudioService()
    private let feed = DriveLocationFeed()
    @ObservationIgnored private var scheduler: DriveByScheduler?
    @ObservationIgnored private var simulationTask: Task<Void, Never>?
    @ObservationIgnored private var prefetchTask: Task<Void, Never>?
    @ObservationIgnored private var narrationTask: Task<Void, Never>?
    @ObservationIgnored private var isNarrating = false
    @ObservationIgnored private var flagTargetExpiry: Task<Void, Never>?
    @ObservationIgnored private var undoExpiry: Task<Void, Never>?
    @ObservationIgnored private var isSendingReports = false
    @ObservationIgnored private var segmentHint: Int?
    @ObservationIgnored private var currentSpeed: Double = 0

    /// Farther than this from the route counts as off route.
    private let offRouteMeters: Double = 300

    public init() {}

    // MARK: - Planning

    /// Plans a drive. An empty start (or "current location") uses the device's location.
    public func plan(from startText: String, to destinationText: String) async {
        stopDrive()
        prefetchTask?.cancel()
        mode = .planning
        errorMessage = nil
        plan = nil
        narrationSources = [:]
        narratedStopIDs = []
        missedStopIDs = []

        do {
            statusMessage = "Finding your starting point…"
            let trimmedStart = startText.trimmingCharacters(in: .whitespacesAndNewlines)
            let origin: RouteCorridorPOIService.ResolvedPlace
            if trimmedStart.isEmpty || trimmedStart.lowercased() == "current location" {
                let here = try await feed.currentLocation()
                origin = RouteCorridorPOIService.ResolvedPlace(name: "your location", location: here)
            } else {
                origin = try await corridor.resolvePlace(trimmedStart, near: feed.lastKnownLocation)
            }

            statusMessage = "Finding \(destinationText)…"
            let destination = try await corridor.resolvePlace(destinationText, near: origin.location)

            statusMessage = "Planning the route…"
            let route = try await corridor.route(from: origin.location, to: destination.location)

            let candidates = await corridor.findCandidates(along: route.polyline) { [weak self] message in
                Task { @MainActor in self?.statusMessage = message }
            }

            let newPlan = DriveByTourPlanner.plan(
                originName: origin.name,
                destinationName: destination.name,
                route: route.polyline,
                expectedTravelTime: route.expectedTravelTime,
                candidates: candidates
            )
            plan = newPlan
            carLocation = newPlan.route.points.first
            alongMeters = 0
            mode = .ready
            statusMessage = newPlan.stops.isEmpty
                ? "No landmarks visible from the road were found on this route."
                : "\(newPlan.stops.count) sights you'll see from the road. Story narrations are being prepared and saved."
            prefetchNarrations(for: newPlan)
        } catch {
            errorMessage = error.localizedDescription
            statusMessage = nil
            mode = .idle
        }
    }

    /// Writes (or loads) every stop's standard narration in route order, so they are ready before the car gets there.
    private func prefetchNarrations(for plan: DriveByTourPlan) {
        prefetchTask?.cancel()
        let provider = self.provider
        prefetchTask = Task { [weak self] in
            for stop in plan.stops {
                if Task.isCancelled { return }
                let narration = await provider.narration(for: stop.poi)
                self?.narrationSources[stop.id] = narration.source
            }
        }
    }

    // MARK: - Driving

    /// Drives a simulated car along the route at `simulationSpeedMph`, in real time.
    public func startSimulation() {
        guard let plan else { return }
        beginDrive(plan)
        mode = .simulating
        simulationTask = Task { [weak self] in
            while !Task.isCancelled {
                try? await Task.sleep(for: .seconds(1))
                guard let self, !Task.isCancelled else { return }
                let speed = self.simulationSpeedMph * 0.44704
                let along = min(self.alongMeters + speed, plan.route.totalMeters)
                self.update(along: along, location: plan.route.location(atMeters: along), speed: speed)
                if along >= plan.route.totalMeters {
                    self.finishDrive()
                    return
                }
            }
        }
    }

    /// Follows the device's GPS.
    public func startLiveDrive() {
        guard let plan else { return }
        beginDrive(plan)
        mode = .driving
        feed.onUpdate = { [weak self] location, speed in
            self?.handleGPS(location, speed: speed)
        }
        feed.startUpdates()
    }

    public func stopDrive() {
        simulationTask?.cancel()
        simulationTask = nil
        feed.stopUpdates()
        cancelNarration()
        if mode == .simulating || mode == .driving {
            mode = plan == nil ? .idle : .ready
        }
    }

    /// Simulation only: jump to just before the next sight, so testing doesn't take the whole drive.
    public func skipToNextStop() {
        guard mode == .simulating, let plan, var scheduler else { return }
        let index = scheduler.nextIndex
        guard index < plan.stops.count else { return }
        cancelNarration()
        let speed = simulationSpeedMph * 0.44704
        let target = max(plan.stops[index].alongRouteMeters - speed * (scheduler.leadTimeSeconds + 5), alongMeters)
        alongMeters = target
        carLocation = plan.route.location(atMeters: target)
        scheduler.reset(toStopIndex: index)
        self.scheduler = scheduler
    }

    /// Plays one stop's full narration as if approaching it now at the route's average speed.
    public func preview(_ stop: DriveByStop) {
        guard let plan, let index = plan.stops.firstIndex(of: stop) else { return }
        cancelNarration()
        narrate(stopIndex: index, in: plan, isPreview: true)
    }

    private func beginDrive(_ plan: DriveByTourPlan) {
        stopDrive()
        scheduler = DriveByScheduler(plan: plan)
        alongMeters = 0
        segmentHint = nil
        currentSpeed = 0
        narratedStopIDs = []
        missedStopIDs = []
        isOffRoute = false
        carLocation = plan.route.points.first
    }

    private func finishDrive() {
        simulationTask?.cancel()
        simulationTask = nil
        feed.stopUpdates()
        mode = .finished
        statusMessage = "You've arrived. \(narratedStopIDs.count) sights narrated."
    }

    private func handleGPS(_ location: GeoLocation, speed: Double) {
        guard let plan, let projection = plan.route.project(location, hint: segmentHint) else { return }
        isOffRoute = projection.offsetMeters > offRouteMeters
        guard !isOffRoute else {
            carLocation = location
            // Search the whole route next time, in case the driver rejoins it somewhere else.
            segmentHint = nil
            return
        }
        segmentHint = projection.segmentIndex
        update(along: projection.alongRouteMeters, location: location, speed: max(speed, 0))
        if projection.alongRouteMeters >= plan.route.totalMeters - 50 {
            finishDrive()
        }
    }

    private func update(along: Double, location: GeoLocation?, speed: Double) {
        alongMeters = along
        if let location { carLocation = location }
        currentSpeed = speed

        guard var scheduler, let plan else { return }
        let cue = scheduler.update(alongRouteMeters: along, speedMetersPerSecond: speed, isBusy: isNarrating)
        for index in scheduler.missedStopIndices where index < plan.stops.count {
            missedStopIDs.insert(plan.stops[index].id)
        }
        self.scheduler = scheduler

        if let cue {
            narrate(stopIndex: cue.stopIndex, in: plan, isPreview: false)
        }
    }

    // MARK: - Narration

    private func narrate(stopIndex: Int, in plan: DriveByTourPlan, isPreview: Bool) {
        isNarrating = true
        // A new sight: a tap must not flag the previous one.
        flagTargetExpiry?.cancel()
        flagTarget = nil
        let stop = plan.stops[stopIndex]
        let provider = self.provider

        narrationTask = Task { [weak self] in
            let standard = await provider.narration(for: stop.poi)
            var community: [CentralAPIClient.NarrationDetail] = []
            if CentralAPIClient.Settings.isConfigured, CentralAPIClient.Settings.hasToken {
                community = (try? await CentralAPIClient.shared.narrationDetails(for: stop.poi)) ?? []
            }
            guard let self, !Task.isCancelled else { return }
            community.removeAll { self.flags.isMuted(detailID: $0.id) }
            let details = community.map { DriveByNarrationComposer.CommunityDetail(text: $0.text, contributorName: $0.contributorName) }
            self.narrationSources[stop.id] = standard.source

            // Recompute timing now: fetching the story may have taken a moment.
            let speed = self.currentSpeed > 3 ? self.currentSpeed : plan.averageSpeedMetersPerSecond
            let seconds: Double = isPreview
                ? 30
                : max((stop.alongRouteMeters - self.alongMeters) / speed, 0)

            let previousNames: [String]
            if isPreview {
                previousNames = plan.stops[..<stopIndex].map(\.poi.name)
            } else {
                previousNames = self.narratedStopIDs.compactMap { id in
                    plan.stops.first(where: { $0.id == id })?.poi.name
                }
            }

            var upcoming: DriveByContext.Upcoming?
            if stopIndex + 1 < plan.stops.count {
                let next = plan.stops[stopIndex + 1]
                upcoming = DriveByContext.Upcoming(
                    name: next.poi.name,
                    metersAhead: next.alongRouteMeters - stop.alongRouteMeters
                )
            }

            let context = DriveByContext(
                listenerName: self.listenerName,
                tourTitle: plan.tourTitle,
                previousStopNames: previousNames,
                next: upcoming,
                destinationName: plan.destinationName,
                side: stop.side,
                secondsUntilAbeam: seconds,
                speedMetersPerSecond: speed
            )
            let script = DriveByNarrationComposer.script(
                poiName: stop.poi.name,
                standardText: standard.text,
                communityDetails: details,
                context: context
            )

            // Each community detail plays on its own, so "That's wrong" knows which one was meant.
            var parts: [(label: String, text: String, flag: NarrationFlagTarget?)] = [
                ("Intro", script.intro, nil),
                ("Story", script.standard, NarrationFlagTarget(stop: stop, kind: .story, text: script.standard)),
            ]
            for (detail, text) in zip(community, DriveByNarrationComposer.communitySegments(details)) {
                let kind = NarrationFlagTarget.Kind.detail(id: detail.id, contributorName: detail.contributorName)
                parts.append(("Community", text, NarrationFlagTarget(stop: stop, kind: kind, text: detail.text)))
            }
            parts.append(("Outro", script.outro, nil))
            let canFlag = CentralAPIClient.Settings.isConfigured && CentralAPIClient.Settings.hasToken

            for part in parts where !part.text.isEmpty {
                if Task.isCancelled { break }
                if canFlag, let target = part.flag { self.flagTarget = target }
                self.nowPlaying = NowPlaying(stopName: stop.poi.name, part: part.label, text: part.text)
                let narration = Narration(
                    poiId: stop.poi.id,
                    poiName: stop.poi.name,
                    title: "\(part.label): \(stop.poi.name)",
                    content: part.text,
                    durationSeconds: DriveByNarrationComposer.estimatedSpeakingSeconds(part.text)
                )
                do {
                    try await self.audio.play(narration)
                } catch {
                    break
                }
                if part.label == "Story" {
                    await provider.recordPlayback(of: standard)
                }
                if case .detail(let id, _) = part.flag?.kind, !isPreview {
                    await CentralAPIClient.shared.recordDetailPlayed(id: id)
                }
            }

            if !isPreview, !self.narratedStopIDs.contains(stop.id) {
                self.narratedStopIDs.append(stop.id)
            }
            // A cancelled narration was already cleaned up, and another one may be playing by now.
            guard !Task.isCancelled else { return }
            self.nowPlaying = nil
            self.isNarrating = false
            self.expireFlagTarget()
            await self.sendFlagReports()
        }
    }

    // MARK: - "That's wrong"

    /// How long the button stays after the narration ends.
    private static let flagSecondsAfterNarration: Double = 15
    private static let flagsKey = "driveTour.narrationFlags"

    /// Stories the listener flagged and hasn't corrected or dismissed.
    public var flaggedStories: [NarrationFlag] {
        // Reading `undoableFlag` refreshes the list when the undo time ends.
        flags.stories(at: Date()).filter { $0.id != undoableFlag?.id }
    }

    /// Flags the last story or community detail heard. Narration keeps playing.
    public func flagCurrent() {
        guard let target = flagTarget, let flag = flags.flag(target, at: Date()) else { return }
        saveFlags()
        undoableFlag = flag
        undoExpiry?.cancel()
        undoExpiry = Task { [weak self] in
            // A little longer than the undo time, so the flag counts as settled.
            try? await Task.sleep(for: .seconds(NarrationFlagList.undoSeconds + 0.1))
            guard let self, !Task.isCancelled else { return }
            self.undoableFlag = nil
            await self.sendFlagReports()
        }
    }

    public func undoFlag() {
        guard let flag = undoableFlag else { return }
        undoExpiry?.cancel()
        undoableFlag = nil
        flags.undo(flag.id)
        saveFlags()
    }

    /// Removes a flagged story after a correction was sent, or because the listener dismissed it.
    public func removeFlag(_ flag: NarrationFlag) {
        flags.remove(flag.id)
        saveFlags()
    }

    /// Sends reports that are due. Without a signal they stay for the next try.
    public func sendFlagReports() async {
        guard !isSendingReports, CentralAPIClient.Settings.isConfigured, CentralAPIClient.Settings.hasToken else { return }
        isSendingReports = true
        defer { isSendingReports = false }
        for flag in flags.reportsToSend(at: Date()) {
            guard case .detail(let id, _) = flag.target.kind else { continue }
            do {
                try await CentralAPIClient.shared.reportDetail(id: id, reason: "Flagged while listening")
            } catch CentralAPIClient.ClientError.server(let code, _) where (400..<500).contains(code) && ![401, 408, 429].contains(code) {
                // Refused for good, for example because the detail was removed. Don't try again.
            } catch {
                return
            }
            flags.markReported(flag.id, at: Date())
            saveFlags()
        }
    }

    private func expireFlagTarget() {
        flagTargetExpiry?.cancel()
        flagTargetExpiry = Task { [weak self] in
            try? await Task.sleep(for: .seconds(Self.flagSecondsAfterNarration))
            guard !Task.isCancelled else { return }
            self?.flagTarget = nil
        }
    }

    private static func loadFlags() -> NarrationFlagList {
        guard let data = UserDefaults.standard.data(forKey: flagsKey),
              let list = try? JSONDecoder().decode(NarrationFlagList.self, from: data) else { return NarrationFlagList() }
        return list
    }

    private func saveFlags() {
        UserDefaults.standard.set(try? JSONEncoder().encode(flags), forKey: Self.flagsKey)
    }

    // MARK: - Server account and community details

    /// Signed-in account on the Central API, if any.
    public private(set) var account: CentralAPIClient.Account?

    public var isServerConfigured: Bool { CentralAPIClient.Settings.isConfigured }

    public func refreshAccount() async {
        guard CentralAPIClient.Settings.isConfigured, CentralAPIClient.Settings.hasToken else {
            account = nil
            return
        }
        account = try? await CentralAPIClient.shared.me()
        await sendFlagReports()
    }

    public func connectServer(url: String, displayName: String, registrationKey: String?) async throws {
        CentralAPIClient.Settings.setBaseURL(url)
        if !CentralAPIClient.Settings.hasToken {
            account = try await CentralAPIClient.shared.register(displayName: displayName, registrationKey: registrationKey)
        } else {
            account = try await CentralAPIClient.shared.me()
        }
    }

    public func signOutOfServer() {
        SightPhotoLoader.shared.clear()
        CentralAPIClient.Settings.setToken(nil)
        account = nil
        undoExpiry?.cancel()
        undoableFlag = nil
        flagTarget = nil
        flags.removeUnsentReports()
        saveFlags()
    }

    /// Sends a community detail (or a story correction) for review. Earns XP on the server.
    public func submitCommunityDetail(for stop: DriveByStop, text: String, isCorrection: Bool, sourceURL: String?) async throws {
        _ = try await CentralAPIClient.shared.submitDetail(for: stop.poi, text: text, isCorrection: isCorrection, sourceURL: sourceURL)
        await refreshAccount()
    }

    /// Uploads a photo of a sight for a moderator to check.
    public func submitPhoto(for stop: DriveByStop, photo: PreparedSightPhoto, caption: String?) async throws {
        _ = try await CentralAPIClient.shared.uploadPhoto(for: stop.poi, photo: photo, caption: caption)
    }

    private func cancelNarration() {
        narrationTask?.cancel()
        narrationTask = nil
        let audio = self.audio
        Task { await audio.stop() }
        nowPlaying = nil
        isNarrating = false
        if flagTarget != nil { expireFlagTarget() }
    }
}

// MARK: - Location feed

/// Thin CLLocationManager wrapper that reports location and speed for navigation-grade tracking.
@MainActor
final class DriveLocationFeed: NSObject, CLLocationManagerDelegate {
    private let manager = CLLocationManager()
    private var oneShot: CheckedContinuation<GeoLocation, Error>?
    private var isTracking = false

    /// Called on every update with the location and speed in meters per second (negative when unknown).
    var onUpdate: (@MainActor (GeoLocation, Double) -> Void)?

    override init() {
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyBestForNavigation
        manager.distanceFilter = 10
        manager.activityType = .automotiveNavigation
    }

    var lastKnownLocation: GeoLocation? {
        manager.location.map { GeoLocation(latitude: $0.coordinate.latitude, longitude: $0.coordinate.longitude) }
    }

    /// The current location, asking for permission first if needed.
    func currentLocation() async throws -> GeoLocation {
        if let recent = manager.location, abs(recent.timestamp.timeIntervalSinceNow) < 120 {
            return GeoLocation(latitude: recent.coordinate.latitude, longitude: recent.coordinate.longitude)
        }
        if manager.authorizationStatus == .notDetermined {
            manager.requestWhenInUseAuthorization()
        }
        if let pending = oneShot {
            oneShot = nil
            pending.resume(throwing: DriveByPlanningError.locationUnavailable)
        }
        return try await withCheckedThrowingContinuation { continuation in
            oneShot = continuation
            manager.requestLocation()
        }
    }

    func startUpdates() {
        if manager.authorizationStatus == .notDetermined {
            manager.requestWhenInUseAuthorization()
        }
        manager.allowsBackgroundLocationUpdates = true
        manager.pausesLocationUpdatesAutomatically = false
        isTracking = true
        manager.startUpdatingLocation()
    }

    func stopUpdates() {
        guard isTracking else { return }
        isTracking = false
        onUpdate = nil
        manager.stopUpdatingLocation()
        manager.allowsBackgroundLocationUpdates = false
    }

    private func deliver(_ location: GeoLocation, speed: Double) {
        if let pending = oneShot {
            oneShot = nil
            pending.resume(returning: location)
        }
        if isTracking { onUpdate?(location, speed) }
    }

    private func fail() {
        if let pending = oneShot {
            oneShot = nil
            pending.resume(throwing: DriveByPlanningError.locationUnavailable)
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let last = locations.last else { return }
        let latitude = last.coordinate.latitude
        let longitude = last.coordinate.longitude
        let speed = last.speed
        Task { @MainActor in
            self.deliver(GeoLocation(latitude: latitude, longitude: longitude), speed: speed)
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        Task { @MainActor in
            self.fail()
        }
    }
}
