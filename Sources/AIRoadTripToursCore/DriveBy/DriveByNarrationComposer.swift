import Foundation

/// Trip-specific facts used to wrap a standard narration in a custom intro and outro.
public struct DriveByContext: Sendable, Equatable {
    public struct Upcoming: Sendable, Equatable {
        public let name: String
        /// Distance from this stop to the next one, along the route.
        public let metersAhead: Double

        public init(name: String, metersAhead: Double) {
            self.name = name
            self.metersAhead = metersAhead
        }
    }

    /// First name to address the listener by, or `nil` for no name.
    public var listenerName: String?
    /// Short name of the trip, e.g. "your drive to Sausalito" or "your tour of the coast".
    public var tourTitle: String
    /// Names of the places already narrated on this trip, oldest first.
    public var previousStopNames: [String]
    /// The next place after this one, if any.
    public var next: Upcoming?
    /// Final destination name, used in the outro after the last stop.
    public var destinationName: String
    public var side: RoadSide
    /// Seconds until the car is level with the place (`nil` when unknown).
    public var secondsUntilAbeam: Double?
    /// Current or expected speed in meters per second, used for "minutes ahead" in the outro.
    public var speedMetersPerSecond: Double

    public init(
        listenerName: String?,
        tourTitle: String,
        previousStopNames: [String],
        next: Upcoming?,
        destinationName: String,
        side: RoadSide,
        secondsUntilAbeam: Double?,
        speedMetersPerSecond: Double
    ) {
        self.listenerName = listenerName
        self.tourTitle = tourTitle
        self.previousStopNames = previousStopNames
        self.next = next
        self.destinationName = destinationName
        self.side = side
        self.secondsUntilAbeam = secondsUntilAbeam
        self.speedMetersPerSecond = speedMetersPerSecond
    }
}

/// The three parts that are spoken for one place.
public struct DriveByNarrationScript: Sendable, Equatable {
    public let intro: String
    public let standard: String
    /// Approved community details, spoken after the story. Empty when there are none.
    public let community: String
    public let outro: String

    public init(intro: String, standard: String, community: String = "", outro: String) {
        self.intro = intro
        self.standard = standard
        self.community = community
        self.outro = outro
    }

    public var parts: [String] { [intro, standard, community, outro].filter { !$0.isEmpty } }
    public var fullText: String { parts.joined(separator: "\n\n") }
}

/// Builds the dynamic intro and outro around a reusable standard narration.
///
/// These are templates rather than AI calls on purpose: they cost nothing, need no network,
/// and are ready instantly at the moment the car approaches the place, so the timing
/// ("in about 30 seconds") stays true.
public enum DriveByNarrationComposer {

    /// A community detail that has passed review and verification and may be spoken.
    public struct CommunityDetail: Sendable, Equatable {
        public let text: String
        /// Contributor's display name, credited aloud.
        public let contributorName: String?

        public init(text: String, contributorName: String?) {
            self.text = text
            self.contributorName = contributorName
        }
    }

    /// At most this many community details are spoken per place, so the narration stays short.
    public static let maximumCommunityDetails = 2

    public static func script(
        poiName: String,
        standardText: String,
        communityDetails: [CommunityDetail] = [],
        context: DriveByContext
    ) -> DriveByNarrationScript {
        DriveByNarrationScript(
            intro: intro(poiName: poiName, context: context),
            standard: standardText.trimmingCharacters(in: .whitespacesAndNewlines),
            community: community(communityDetails),
            outro: outro(poiName: poiName, context: context)
        )
    }

    /// "Here's a detail from fellow traveler Maria: …" Kept separate from the saved story, so
    /// details can be added, edited or withdrawn without rewriting the story.
    public static func community(_ details: [CommunityDetail]) -> String {
        communitySegments(details).joined(separator: " ")
    }

    /// The same text, one entry per detail, so each can be played and flagged on its own.
    public static func communitySegments(_ details: [CommunityDetail]) -> [String] {
        details.prefix(maximumCommunityDetails).enumerated().map { index, detail in
            let text = detail.text.trimmingCharacters(in: .whitespacesAndNewlines)
            let credit = detail.contributorName.map { "fellow traveler \($0)" } ?? "a fellow traveler"
            return index == 0
                ? "Here's a detail from \(credit): \(text)"
                : "And from \(credit): \(text)"
        }
    }

    /// "Antoine, look to your left. Coming up in about 30 seconds is the Palace of Fine Arts.
    ///  On your tour of the coast, first you saw Hearst Castle, and now… the Palace of Fine Arts!"
    public static func intro(poiName: String, context: DriveByContext) -> String {
        var sentences: [String] = []

        let look = "look \(context.side.spokenDirection)"
        if let name = context.listenerName?.trimmingCharacters(in: .whitespaces), !name.isEmpty {
            sentences.append("\(name), \(look).")
        } else {
            sentences.append("\(look.prefix(1).uppercased())\(look.dropFirst()).")
        }

        if let seconds = context.secondsUntilAbeam, seconds >= 5 {
            sentences.append("Coming up in \(spokenDuration(seconds: seconds)), you'll see \(poiName).")
        } else {
            sentences.append("You're passing \(poiName) right now.")
        }

        switch context.previousStopNames.count {
        case 0:
            sentences.append("It's the first highlight on \(context.tourTitle).")
        case 1:
            sentences.append("On \(context.tourTitle), first you saw \(context.previousStopNames[0]), and now… \(poiName)!")
        default:
            let recent = context.previousStopNames.suffix(2)
            sentences.append("On \(context.tourTitle), you've seen \(recent.first!) and \(recent.last!), and now… \(poiName)!")
        }

        return sentences.joined(separator: " ")
    }

    /// "As we leave the Palace of Fine Arts behind, keep an eye out for Sausalito, 4 miles ahead, about 6 minutes away."
    public static func outro(poiName: String, context: DriveByContext) -> String {
        if let next = context.next {
            let seconds = next.metersAhead / max(context.speedMetersPerSecond, 1)
            return "As we leave \(poiName) behind, keep an eye out for \(next.name), \(spokenDistance(meters: next.metersAhead)) ahead, \(spokenDuration(seconds: seconds)) away."
        }
        return "That's the last highlight before you reach \(context.destinationName). Enjoy the rest of the drive."
    }

    // MARK: - Spoken units

    /// Rounds a duration the way a person would say it: "about 30 seconds", "about a minute", "about 6 minutes".
    public static func spokenDuration(seconds: Double) -> String {
        let s = max(seconds, 0)
        switch s {
        case ..<50:
            let rounded = max(5, Int((s / 5).rounded()) * 5)
            return "about \(rounded) seconds"
        case ..<90:
            return "about a minute"
        case ..<3_300:
            return "about \(Int((s / 60).rounded())) minutes"
        default:
            let hours = s / 3_600
            if hours < 1.25 { return "about an hour" }
            let halves = (hours * 2).rounded() / 2
            let text = halves.truncatingRemainder(dividingBy: 1) == 0 ? "\(Int(halves))" : String(format: "%.1f", halves)
            return "about \(text) hours"
        }
    }

    /// US road-trip style distance: "a quarter mile", "half a mile", "4 miles".
    public static func spokenDistance(meters: Double) -> String {
        let miles = meters / 1_609.344
        switch miles {
        case ..<0.15: return "a few hundred feet"
        case ..<0.375: return "a quarter mile"
        case ..<0.75: return "half a mile"
        case ..<1.5: return "a mile"
        default: return "\(Int(miles.rounded())) miles"
        }
    }

    /// Approximate time to speak `text` at a normal narration pace (about 155 words per minute).
    public static func estimatedSpeakingSeconds(_ text: String) -> Double {
        let words = text.split(whereSeparator: { $0.isWhitespace }).count
        return Double(words) / 155 * 60
    }
}
