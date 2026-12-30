import Foundation

/// The part of a narration that "That's wrong" refers to.
public struct NarrationFlagTarget: Codable, Sendable, Equatable {
    public enum Kind: Codable, Sendable, Equatable {
        case story
        case detail(id: UUID, contributorName: String)
    }

    public let stop: DriveByStop
    public let kind: Kind
    /// What was read out.
    public let text: String

    public init(stop: DriveByStop, kind: Kind, text: String) {
        self.stop = stop
        self.kind = kind
        self.text = text
    }

    /// Whether both are the same detail, or the same version of the same place's story.
    func isSame(as other: NarrationFlagTarget) -> Bool {
        switch (kind, other.kind) {
        case (.detail(let id, _), .detail(let otherID, _)): return id == otherID
        case (.story, .story): return stop.key == other.stop.key && text == other.text
        default: return false
        }
    }
}

public struct NarrationFlag: Codable, Sendable, Equatable, Identifiable {
    public let id: UUID
    public let target: NarrationFlagTarget
    public let flaggedAt: Date
    /// When the server got the report. Only details are reported.
    public internal(set) var reportedAt: Date?
}

/// Everything the listener flagged on this phone.
///
/// Flagged details stop playing here at once, and are reported once the undo time is over.
/// Flagged stories wait for the listener to write a correction or dismiss them.
public struct NarrationFlagList: Codable, Sendable, Equatable {
    public static let undoSeconds: TimeInterval = 5

    private var flags: [NarrationFlag] = []

    public init() {}

    public func contains(_ target: NarrationFlagTarget) -> Bool {
        flags.contains { $0.target.isSame(as: target) }
    }

    /// Adds a flag, or returns nil if the same thing was already flagged.
    public mutating func flag(_ target: NarrationFlagTarget, at date: Date) -> NarrationFlag? {
        guard !contains(target) else { return nil }
        let flag = NarrationFlag(id: UUID(), target: target, flaggedAt: date, reportedAt: nil)
        flags.append(flag)
        return flag
    }

    /// Takes back a flag. A report that was already sent stays.
    public mutating func undo(_ id: UUID) {
        flags.removeAll { $0.id == id && $0.reportedAt == nil }
    }

    public mutating func remove(_ id: UUID) {
        flags.removeAll { $0.id == id }
    }

    public func isMuted(detailID: UUID) -> Bool {
        flags.contains {
            if case .detail(let id, _) = $0.target.kind { return id == detailID }
            return false
        }
    }

    /// Details whose undo time is over and that the server doesn't know about yet.
    public func reportsToSend(at date: Date) -> [NarrationFlag] {
        flags.filter { $0.target.kind != .story && $0.reportedAt == nil && isSettled($0, at: date) }
    }

    public mutating func markReported(_ id: UUID, at date: Date) {
        guard let index = flags.firstIndex(where: { $0.id == id }) else { return }
        flags[index].reportedAt = date
    }

    /// Stories to correct or dismiss, newest first.
    public func stories(at date: Date) -> [NarrationFlag] {
        flags.filter { $0.target.kind == .story && isSettled($0, at: date) }.sorted { $0.flaggedAt > $1.flaggedAt }
    }

    /// For signing out: these must not go out under another account.
    public mutating func removeUnsentReports() {
        flags.removeAll { $0.target.kind != .story && $0.reportedAt == nil }
    }

    private func isSettled(_ flag: NarrationFlag, at date: Date) -> Bool {
        date.timeIntervalSince(flag.flaggedAt) >= Self.undoSeconds
    }
}
