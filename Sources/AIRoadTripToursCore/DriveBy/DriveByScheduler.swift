import Foundation

/// A signal to start narrating a stop now.
public struct DriveByCue: Sendable, Equatable {
    public let stopIndex: Int
    /// Seconds until the car is level with the stop, at the current speed.
    public let secondsUntilAbeam: Double
}

/// Decides when to start each stop's narration while driving.
///
/// Feed it the car's position along the route and its speed on every location update. It returns a
/// cue when a stop is `leadTimeSeconds` away, so the intro ("in about 30 seconds…") finishes as the
/// place comes into view. Stops that are passed while something else is playing are skipped and
/// reported in `missedStopIndices`, because narrating a place that is already behind you is useless.
public struct DriveByScheduler: Sendable {
    public let stopPositions: [Double]
    /// Start the intro this many seconds before the car is level with the stop.
    public var leadTimeSeconds: Double
    /// Speed used when GPS speed is unknown or the car is stopped (meters per second).
    public var minimumSpeedMetersPerSecond: Double
    /// A stop counts as passed this far beyond it.
    public var passedToleranceMeters: Double

    public private(set) var nextIndex: Int = 0
    public private(set) var missedStopIndices: [Int] = []

    public init(
        stopPositions: [Double],
        leadTimeSeconds: Double = 35,
        minimumSpeedMetersPerSecond: Double = 4,
        passedToleranceMeters: Double = 60
    ) {
        self.stopPositions = stopPositions
        self.leadTimeSeconds = leadTimeSeconds
        self.minimumSpeedMetersPerSecond = minimumSpeedMetersPerSecond
        self.passedToleranceMeters = passedToleranceMeters
    }

    public init(plan: DriveByTourPlan, leadTimeSeconds: Double = 35) {
        self.init(stopPositions: plan.stops.map(\.alongRouteMeters), leadTimeSeconds: leadTimeSeconds)
    }

    public var isFinished: Bool { nextIndex >= stopPositions.count }

    /// - Parameters:
    ///   - alongRouteMeters: The car's current distance along the route.
    ///   - speedMetersPerSecond: Current speed (negative or zero means unknown).
    ///   - isBusy: Whether a narration is still playing.
    /// - Returns: A cue when the next stop's narration should start now.
    public mutating func update(alongRouteMeters: Double, speedMetersPerSecond: Double, isBusy: Bool) -> DriveByCue? {
        // Skip anything already behind the car.
        while nextIndex < stopPositions.count,
              stopPositions[nextIndex] < alongRouteMeters - passedToleranceMeters {
            missedStopIndices.append(nextIndex)
            nextIndex += 1
        }

        guard !isBusy, nextIndex < stopPositions.count else { return nil }

        let speed = max(speedMetersPerSecond, minimumSpeedMetersPerSecond)
        let seconds = (stopPositions[nextIndex] - alongRouteMeters) / speed
        guard seconds <= leadTimeSeconds else { return nil }

        let cue = DriveByCue(stopIndex: nextIndex, secondsUntilAbeam: max(seconds, 0))
        nextIndex += 1
        return cue
    }

    /// Moves straight to a given stop (used by "skip to next stop" in simulation).
    public mutating func reset(toStopIndex index: Int) {
        nextIndex = min(max(index, 0), stopPositions.count)
    }
}
