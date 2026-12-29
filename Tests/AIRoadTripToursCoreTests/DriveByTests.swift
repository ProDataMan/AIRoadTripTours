import Testing
import Foundation
@testable import AIRoadTripToursCore

/// A straight route heading due north, about 11.1 km long.
private let northRoute = RoutePolyline(points: [
    GeoLocation(latitude: 37.00, longitude: -122.0),
    GeoLocation(latitude: 37.05, longitude: -122.0),
    GeoLocation(latitude: 37.10, longitude: -122.0),
])

private func poi(_ name: String, _ category: POICategory, lat: Double, lon: Double, tags: Set<String> = []) -> POI {
    POI(name: name, category: category, location: GeoLocation(latitude: lat, longitude: lon), tags: tags)
}

@Suite("Drive-by route geometry", .tags(.small))
struct RouteGeometryTests {

    @Test("Measures route length")
    func length() {
        #expect(abs(northRoute.totalMeters - 11_119) < 30)
    }

    @Test("Projects a point east of a northbound road onto the right side")
    func rightSide() throws {
        let projection = try #require(northRoute.project(GeoLocation(latitude: 37.05, longitude: -121.995)))
        #expect(projection.side == .right)
        #expect(abs(projection.offsetMeters - 444) < 10)
        #expect(abs(projection.alongRouteMeters - 5_560) < 20)
    }

    @Test("Projects a point west of a northbound road onto the left side")
    func leftSide() throws {
        let projection = try #require(northRoute.project(GeoLocation(latitude: 37.02, longitude: -122.004)))
        #expect(projection.side == .left)
    }

    @Test("Treats a point on the road as ahead")
    func onRoad() throws {
        let projection = try #require(northRoute.project(GeoLocation(latitude: 37.07, longitude: -122.0)))
        #expect(projection.side == .ahead)
        #expect(projection.offsetMeters < 1)
    }

    @Test("Interpolates a location along the route")
    func interpolate() throws {
        let midpoint = try #require(northRoute.location(atMeters: northRoute.totalMeters / 2))
        #expect(abs(midpoint.latitude - 37.05) < 0.0005)
        #expect(northRoute.sample(everyMeters: 5_000).count == 4)
    }

    @Test("Hint keeps a route that doubles back on the correct leg")
    func doublesBack() throws {
        // North then back south along a road 100 m to the east.
        let outAndBack = RoutePolyline(points: [
            GeoLocation(latitude: 37.00, longitude: -122.0),
            GeoLocation(latitude: 37.05, longitude: -122.0),
            GeoLocation(latitude: 37.05, longitude: -121.9989),
            GeoLocation(latitude: 37.00, longitude: -121.9989),
        ])
        let car = GeoLocation(latitude: 37.02, longitude: -121.99895)
        let onReturnLeg = try #require(outAndBack.project(car, hint: 2, window: 0))
        #expect(onReturnLeg.segmentIndex == 2)
        #expect(onReturnLeg.alongRouteMeters > 5_560)
    }
}

@Suite("Drive-by tour planning", .tags(.small))
struct DriveByPlannerTests {

    @Test("Keeps big landmarks far from the road and drops small places that are out of view")
    func visibility() {
        let candidates = [
            poi("Corner Café", .cafe, lat: 37.03, lon: -121.998),            // ~180 m off road: hidden
            poi("Bay Bridge", .attraction, lat: 37.06, lon: -121.98, tags: ["bridge"]), // ~1.8 km: visible
            poi("Town Museum", .museum, lat: 37.02, lon: -121.9985),         // ~130 m: visible
        ]
        let plan = DriveByTourPlanner.plan(
            originName: "A", destinationName: "B", route: northRoute, expectedTravelTime: 600, candidates: candidates
        )
        #expect(plan.stops.map(\.poi.name) == ["Town Museum", "Bay Bridge"])
        #expect(plan.hiddenCandidateCount == 1)
    }

    @Test("Merges the same place reported by two sources and keeps both sets of tags")
    func deduplicates() {
        let fromMapKit = poi("The Golden Gate Bridge", .attraction, lat: 37.05, lon: -121.999, tags: ["mapkit"])
        let fromWikipedia = poi("Golden Gate Bridge", .attraction, lat: 37.0505, lon: -121.9992, tags: ["bridge", "wikipedia:Golden Gate Bridge"])
        let merged = DriveByTourPlanner.deduplicate([fromMapKit, fromWikipedia])
        #expect(merged.count == 1)
        #expect(merged[0].tags.isSuperset(of: ["mapkit", "bridge"]))
        #expect(merged[0].wikipediaTitle == "Golden Gate Bridge")
    }

    @Test("Thins out clusters, keeping the more notable stop")
    func spacing() {
        let candidates = [
            poi("Little Park", .park, lat: 37.040, lon: -121.999),
            poi("Grand Lighthouse", .historicSite, lat: 37.041, lon: -121.999, tags: ["lighthouse"]),
        ]
        let plan = DriveByTourPlanner.plan(
            originName: "A", destinationName: "B", route: northRoute, expectedTravelTime: 600,
            candidates: candidates, minimumSpacingMeters: 500
        )
        #expect(plan.stops.map(\.poi.name) == ["Grand Lighthouse"])
    }

    @Test("Normalizes names into stable keys")
    func keys() {
        #expect(POIKey(name: "The Palace of Fine Arts") == POIKey(name: "palace of fine arts"))
        #expect(POIKey(name: "Café Trieste").normalizedName == "cafe trieste")
    }
}

@Suite("Drive-by narration", .tags(.small))
struct DriveByNarrationTests {

    private func context(previous: [String], next: DriveByContext.Upcoming?) -> DriveByContext {
        DriveByContext(
            listenerName: "Antoine",
            tourTitle: "your tour of the coast",
            previousStopNames: previous,
            next: next,
            destinationName: "Sausalito",
            side: .left,
            secondsUntilAbeam: 31,
            speedMetersPerSecond: 13.4
        )
    }

    @Test("Intro names the listener, the side, the timing and what came before")
    func intro() {
        let text = DriveByNarrationComposer.intro(
            poiName: "the Palace of Fine Arts",
            context: context(previous: ["Hearst Castle"], next: nil)
        )
        #expect(text.hasPrefix("Antoine, look to your left."))
        #expect(text.contains("Coming up in about 30 seconds, you'll see the Palace of Fine Arts."))
        #expect(text.contains("first you saw Hearst Castle, and now… the Palace of Fine Arts!"))
    }

    @Test("Outro points to the next stop with distance and time")
    func outro() {
        let text = DriveByNarrationComposer.outro(
            poiName: "the Palace of Fine Arts",
            context: context(previous: [], next: .init(name: "Sausalito", metersAhead: 6_437))
        )
        #expect(text.contains("keep an eye out for Sausalito, 4 miles ahead, about 8 minutes away."))
    }

    @Test("Outro after the last stop mentions the destination")
    func lastOutro() {
        let text = DriveByNarrationComposer.outro(poiName: "X", context: context(previous: [], next: nil))
        #expect(text.contains("before you reach Sausalito"))
    }

    @Test("Story is reused unchanged between intro and outro")
    func script() {
        let story = "Built for the 1915 Panama-Pacific Exposition, the palace…"
        let script = DriveByNarrationComposer.script(
            poiName: "the Palace of Fine Arts",
            standardText: story,
            communityDetails: [.init(text: "The swans in the lagoon have names.", contributorName: "Maria")],
            context: context(previous: [], next: nil)
        )
        #expect(script.standard == story)
        #expect(script.community == "Here's a detail from fellow traveler Maria: The swans in the lagoon have names.")
        #expect(script.parts.count == 4)
    }

    @Test("Speaks durations and distances the way people say them")
    func spokenUnits() {
        #expect(DriveByNarrationComposer.spokenDuration(seconds: 28) == "about 30 seconds")
        #expect(DriveByNarrationComposer.spokenDuration(seconds: 70) == "about a minute")
        #expect(DriveByNarrationComposer.spokenDuration(seconds: 360) == "about 6 minutes")
        #expect(DriveByNarrationComposer.spokenDuration(seconds: 9_000) == "about 2.5 hours")
        #expect(DriveByNarrationComposer.spokenDistance(meters: 400) == "a quarter mile")
        #expect(DriveByNarrationComposer.spokenDistance(meters: 6_437) == "4 miles")
    }
}

@Suite("Drive-by scheduling", .tags(.small))
struct DriveBySchedulerTests {

    @Test("Cues a stop when it is within the lead time")
    func cues() {
        var scheduler = DriveByScheduler(stopPositions: [1_000, 1_200, 5_000], leadTimeSeconds: 35)
        #expect(scheduler.update(alongRouteMeters: 0, speedMetersPerSecond: 20, isBusy: false) == nil)

        let cue = scheduler.update(alongRouteMeters: 400, speedMetersPerSecond: 20, isBusy: false)
        #expect(cue == DriveByCue(stopIndex: 0, secondsUntilAbeam: 30))
    }

    @Test("Skips stops passed while another narration was playing")
    func skipsPassed() {
        var scheduler = DriveByScheduler(stopPositions: [1_000, 1_200, 5_000], leadTimeSeconds: 35)
        _ = scheduler.update(alongRouteMeters: 400, speedMetersPerSecond: 20, isBusy: false)
        #expect(scheduler.update(alongRouteMeters: 1_300, speedMetersPerSecond: 20, isBusy: true) == nil)
        #expect(scheduler.missedStopIndices == [1])
        let cue = scheduler.update(alongRouteMeters: 4_400, speedMetersPerSecond: 20, isBusy: false)
        #expect(cue?.stopIndex == 2)
        #expect(scheduler.isFinished)
    }

    @Test("Uses a minimum speed when the car is stopped")
    func stoppedCar() {
        var scheduler = DriveByScheduler(stopPositions: [100], leadTimeSeconds: 35)
        #expect(scheduler.update(alongRouteMeters: 0, speedMetersPerSecond: 0, isBusy: false)?.stopIndex == 0)
    }
}

@Suite("Standard narration store", .tags(.small))
struct StandardNarrationStoreTests {

    @Test("Saves to disk and finds the same place again under a new identity")
    func roundTrip() async throws {
        let url = FileManager.default.temporaryDirectory
            .appendingPathComponent(UUID().uuidString)
            .appendingPathComponent("narrations.json")
        let original = poi("Palace of Fine Arts", .historicSite, lat: 37.8029, lon: -122.4484)
        let store = FileStandardNarrationStore(fileURL: url)
        try await store.save(StandardPOINarration(poi: original, text: "The story.", source: .wikipedia))

        // A later search returns the same place with a new UUID and slightly different coordinates.
        let againFromAnotherSearch = poi("The Palace of Fine Arts", .attraction, lat: 37.8031, lon: -122.4480)
        let reopened = FileStandardNarrationStore(fileURL: url)
        let found = await reopened.narration(for: againFromAnotherSearch)
        #expect(found?.text == "The story.")

        let somewhereElse = poi("Palace of Fine Arts", .historicSite, lat: 40.0, lon: -100.0)
        let notFound = await reopened.narration(for: somewhereElse)
        #expect(notFound == nil)
    }
}
