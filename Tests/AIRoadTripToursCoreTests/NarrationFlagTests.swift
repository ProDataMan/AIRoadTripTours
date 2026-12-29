import Testing
import Foundation
@testable import AIRoadTripToursCore

@Suite("Flagging narration", .tags(.small))
struct NarrationFlagTests {
    private let start = Date(timeIntervalSince1970: 1_800_000_000)

    private func stop(_ name: String) -> DriveByStop {
        let poi = POI(name: name, category: .historicSite, location: GeoLocation(latitude: 37, longitude: -122))
        return DriveByStop(poi: poi, alongRouteMeters: 100, offsetMeters: 20, side: .left)
    }

    private func detail(_ id: UUID = UUID()) -> NarrationFlagTarget {
        NarrationFlagTarget(stop: stop("Pier 39"), kind: .detail(id: id, contributorName: "Maria"), text: "Sea lions own the dock.")
    }

    private func story(_ name: String = "Pier 39", text: String = "Opened in 1978.") -> NarrationFlagTarget {
        NarrationFlagTarget(stop: stop(name), kind: .story, text: text)
    }

    @Test("A detail is muted at once and reported after the undo time")
    func detailReport() throws {
        var list = NarrationFlagList()
        let id = UUID()
        let flagAdded = list.flag(detail(id), at: start)
        let flag = try #require(flagAdded)
        #expect(list.isMuted(detailID: id))
        #expect(list.reportsToSend(at: start.addingTimeInterval(4.9)).isEmpty)
        #expect(list.reportsToSend(at: start.addingTimeInterval(5)).map(\.id) == [flag.id])
        list.markReported(flag.id, at: start.addingTimeInterval(6))
        #expect(list.reportsToSend(at: start.addingTimeInterval(60)).isEmpty)
        #expect(list.isMuted(detailID: id), "Still muted after the report is sent")
        #expect(list.stories(at: start.addingTimeInterval(60)).isEmpty)
    }

    @Test("Undo takes back a flag, but not a report that was sent")
    func undo() throws {
        var list = NarrationFlagList()
        let id = UUID()
        let firstAdded = list.flag(detail(id), at: start)
        let first = try #require(firstAdded)
        list.undo(first.id)
        #expect(!list.isMuted(detailID: id))
        #expect(list.reportsToSend(at: start.addingTimeInterval(60)).isEmpty)
        let secondAdded = list.flag(detail(id), at: start)
        let second = try #require(secondAdded)
        list.markReported(second.id, at: start.addingTimeInterval(5))
        list.undo(second.id)
        #expect(list.isMuted(detailID: id))
    }

    @Test("The same thing is flagged once, even on a later trip")
    func duplicates() {
        var list = NarrationFlagList()
        let id = UUID()
        let targets = [
            detail(id), detail(id), story("The Pier 39"), story("Pier 39"),
            story("Pier 39", text: "A rewritten story."), story("Coit Tower"),
        ]
        let added = targets.map { list.flag($0, at: start) != nil }
        #expect(added == [true, false, true, false, true, true])
        #expect(list.contains(detail(id)))
    }

    @Test("Stories wait on the phone, newest first, and are never reported")
    func stories() throws {
        var list = NarrationFlagList()
        let olderAdded = list.flag(story("Coit Tower"), at: start)
        let older = try #require(olderAdded)
        let newerAdded = list.flag(story("Pier 39"), at: start.addingTimeInterval(100))
        let newer = try #require(newerAdded)
        #expect(list.stories(at: start.addingTimeInterval(102)).map(\.id) == [older.id], "Not listed while Undo is showing")
        let later = start.addingTimeInterval(200)
        #expect(list.stories(at: later).map(\.id) == [newer.id, older.id])
        #expect(list.reportsToSend(at: later).isEmpty)
        list.remove(newer.id)
        #expect(list.stories(at: later).map(\.id) == [older.id])
    }

    @Test("Signing out drops reports that weren't sent, and keeps the rest")
    func signOut() throws {
        var list = NarrationFlagList()
        let sent = UUID(), unsent = UUID()
        let flagAdded = list.flag(detail(sent), at: start)
        let flag = try #require(flagAdded)
        list.markReported(flag.id, at: start)
        _ = list.flag(detail(unsent), at: start)
        _ = list.flag(story(), at: start)
        list.removeUnsentReports()
        let later = start.addingTimeInterval(60)
        #expect(list.reportsToSend(at: later).isEmpty)
        #expect(list.isMuted(detailID: sent))
        #expect(!list.isMuted(detailID: unsent))
        #expect(list.stories(at: later).count == 1)
    }

    @Test("Survives being saved and loaded inside the undo time")
    func persistence() throws {
        var list = NarrationFlagList()
        _ = list.flag(detail(), at: start)
        _ = list.flag(story(), at: start)
        let loaded = try JSONDecoder().decode(NarrationFlagList.self, from: JSONEncoder().encode(list))
        #expect(loaded == list)
        #expect(loaded.reportsToSend(at: start.addingTimeInterval(60)).count == 1)
    }

    @Test("Community details are read one at a time")
    func segments() {
        let details: [DriveByNarrationComposer.CommunityDetail] = [
            .init(text: "One.", contributorName: "Maria"), .init(text: "Two.", contributorName: nil), .init(text: "Three.", contributorName: "Sam"),
        ]
        let segments = DriveByNarrationComposer.communitySegments(details)
        #expect(segments == ["Here's a detail from fellow traveler Maria: One.", "And from a fellow traveler: Two."])
        #expect(DriveByNarrationComposer.community(details) == segments.joined(separator: " "))
    }
}
