import CentralCore
import Fluent
import XCTVapor
@testable import CentralAPI

final class CommunityRulesTests: XCTestCase {

    private func goodReview(role: UserRole = .member) -> ReviewInput {
        ReviewInput(accuracy: 5, usefulness: 5, writing: 4, interest: 4, reviewerRole: role, reviewerAccountAgeDays: 60)
    }

    func testNeedsFiveReviewsThenModerator() {
        let four = CommunityRules.summarize(Array(repeating: goodReview(), count: 4))
        XCTAssertEqual(CommunityRules.status(current: .inReview, summary: four, verifications: [], requiredVerifications: 1, listenerReports: 0), .inReview)

        let five = CommunityRules.summarize(Array(repeating: goodReview(), count: 5))
        XCTAssertEqual(CommunityRules.status(current: .inReview, summary: five, verifications: [], requiredVerifications: 1, listenerReports: 0), .awaitingVerification)
        XCTAssertEqual(CommunityRules.status(current: .awaitingVerification, summary: five, verifications: [.init(approved: true)], requiredVerifications: 1, listenerReports: 0), .approved)
        XCTAssertEqual(CommunityRules.status(current: .awaitingVerification, summary: five, verifications: [.init(approved: true)], requiredVerifications: 2, listenerReports: 0), .awaitingVerification)
    }

    func testRejectsLowScoresAfterEnoughReviewsAndUnsafeFlags() {
        let poor = ReviewInput(accuracy: 2, usefulness: 2, writing: 2)
        let summary = CommunityRules.summarize(Array(repeating: poor, count: 8))
        XCTAssertEqual(CommunityRules.status(current: .inReview, summary: summary, verifications: [], requiredVerifications: 1, listenerReports: 0), .rejected)

        var unsafe = goodReview()
        unsafe.unsafe = true
        let flagged = CommunityRules.summarize([unsafe, unsafe, goodReview()])
        XCTAssertEqual(CommunityRules.status(current: .inReview, summary: flagged, verifications: [], requiredVerifications: 1, listenerReports: 0), .rejected)
    }

    func testListenerReportsPauseApprovedDetails() {
        let summary = CommunityRules.summarize(Array(repeating: goodReview(), count: 5))
        XCTAssertEqual(CommunityRules.status(current: .approved, summary: summary, verifications: [.init(approved: true)], requiredVerifications: 1, listenerReports: 3), .paused)
        XCTAssertEqual(CommunityRules.status(current: .paused, summary: summary, verifications: [.init(approved: true)], requiredVerifications: 1, listenerReports: 0), .approved)
    }

    func testModeratorsAndVisitorsWeighMore() {
        XCTAssertEqual(goodReview(role: .moderator).weight, 2)
        XCTAssertEqual(ReviewInput(accuracy: 5, usefulness: 5, writing: 5, visited: true).weight, 1.5)
        XCTAssertEqual(ReviewInput(accuracy: 5, usefulness: 5, writing: 5, reviewerAccountAgeDays: 3).weight, 0.5)
    }

    func testCorrectionsAndHistoryNeedTwoModerators() {
        XCTAssertEqual(CommunityRules.requiredVerifications(kind: .correction, isHistoryClaim: false), 2)
        XCTAssertEqual(CommunityRules.requiredVerifications(kind: .detail, isHistoryClaim: true), 2)
        XCTAssertEqual(CommunityRules.requiredVerifications(kind: .detail, isHistoryClaim: false), 1)
        XCTAssertTrue(CommunityText.looksLikeHistoryClaim("It was built for the 1915 exposition."))
        XCTAssertFalse(CommunityText.looksLikeHistoryClaim("The swans have names."))
    }

    func testPlaceNamesNormalize() {
        XCTAssertEqual(PlaceName.normalize("The Palace of Fine Arts"), "palace of fine arts")
        XCTAssertEqual(PlaceName.normalize("Café Trieste"), "cafe trieste")
    }

    func testLevels() {
        XCTAssertEqual(XPLevel.level(forXP: 0), .explorer)
        XCTAssertEqual(XPLevel.level(forXP: 600), .localGuide)
    }
}

final class APITests: XCTestCase {

    private func withApp(_ test: (Application) async throws -> Void) async throws {
        let app = try await Application.make(.testing)
        do {
            try await configure(app)
            try await test(app)
        } catch {
            try await app.asyncShutdown()
            throw error
        }
        try await app.asyncShutdown()
    }

    private func register(_ name: String, on app: Application) async throws -> (id: UUID, token: String) {
        let res = try await app.sendRequest(.POST, "v1/users", beforeRequest: { req async throws in
            try req.content.encode(["displayName": name])
        })
        XCTAssertEqual(res.status, .ok)
        let body = try res.content.decode(AccountController.RegisterResponse.self)
        return (body.user.id, body.token)
    }

    private func auth(_ token: String) -> HTTPHeaders {
        var headers = HTTPHeaders()
        headers.bearerAuthorization = BearerAuthorization(token: token)
        return headers
    }

    func testHealthAndAuthRequired() async throws {
        try await withApp { app in
            try await app.test(.GET, "health", afterResponse: { res async throws in XCTAssertEqual(res.status, .ok) })
            try await app.test(.GET, "v1/me", afterResponse: { res async throws in XCTAssertEqual(res.status, .unauthorized) })
        }
    }

    func testStoriesAreSharedAcrossNameVariants() async throws {
        try await withApp { app in
            let user = try await register("Antoine", on: app)
            try await app.test(.PUT, "roadtrip/v1/stories", headers: auth(user.token), beforeRequest: { req async throws in
                try req.content.encode(RoadTripStoryController.UpsertRequest(
                    name: "Palace of Fine Arts", latitude: 37.8029, longitude: -122.4484, category: "Historic Site",
                    text: "Built for the 1915 Panama-Pacific International Exposition, the palace…", source: "wikipedia", model: nil
                ))
            }, afterResponse: { res async throws in XCTAssertEqual(res.status, .ok) })

            // A worse source never overwrites a better one.
            try await app.test(.PUT, "roadtrip/v1/stories", headers: auth(user.token), beforeRequest: { req async throws in
                try req.content.encode(RoadTripStoryController.UpsertRequest(
                    name: "Palace of Fine Arts", latitude: 37.8029, longitude: -122.4484, category: "Historic Site",
                    text: "This is Palace of Fine Arts, a historic site.", source: "basic", model: nil
                ))
            }, afterResponse: { res async throws in
                let story = try res.content.decode(StoryDTO.self)
                XCTAssertEqual(story.source, "wikipedia")
            })

            try await app.test(.GET, "roadtrip/v1/stories/match?name=The%20Palace%20of%20Fine%20Arts&lat=37.8031&lon=-122.4480",
                               headers: auth(user.token), afterResponse: { res async throws in
                XCTAssertEqual(res.status, .ok)
                let story = try res.content.decode(StoryDTO.self)
                XCTAssertTrue(story.text.hasPrefix("Built for the 1915"))
            })

            try await app.test(.GET, "roadtrip/v1/stories/match?name=Palace%20of%20Fine%20Arts&lat=40.0&lon=-100.0",
                               headers: auth(user.token), afterResponse: { res async throws in XCTAssertEqual(res.status, .notFound) })
        }
    }

    func testCommunityDetailLifecycleAndXP() async throws {
        try await withApp { app in
            let author = try await register("Maria", on: app)
            var reviewers: [(id: UUID, token: String)] = []
            for index in 1...5 { reviewers.append(try await register("Reviewer \(index)", on: app)) }
            let moderator = try await register("Mod", on: app)
            let moderatorUser = try await XCTUnwrapAsync(await User.find(moderator.id, on: app.db))
            moderatorUser.role = UserRole.moderator.rawValue
            try await moderatorUser.save(on: app.db)

            let submitted = try await app.sendRequest(.POST, "roadtrip/v1/details", headers: auth(author.token), beforeRequest: { req async throws in
                try req.content.encode(RoadTripCommunityController.SubmitRequest(
                    placeName: "Palace of Fine Arts", latitude: 37.8029, longitude: -122.4484,
                    text: "The swans in the lagoon are local celebrities, and regulars know them by name.",
                    kind: "detail", sourceURL: nil
                ))
            })
            XCTAssertEqual(submitted.status, .ok)
            let id = try submitted.content.decode(DetailDTO.self).id

            // Authors can't review their own detail.
            try await app.test(.POST, "roadtrip/v1/details/\(id)/reviews", headers: auth(author.token), beforeRequest: { req async throws in
                try req.content.encode(["accuracy": 5, "usefulness": 5, "writing": 5])
            }, afterResponse: { res async throws in XCTAssertEqual(res.status, .forbidden) })

            for reviewer in reviewers {
                try await app.test(.POST, "roadtrip/v1/details/\(id)/reviews", headers: auth(reviewer.token), beforeRequest: { req async throws in
                    try req.content.encode(["accuracy": 5, "usefulness": 5, "writing": 4, "interest": 5])
                }, afterResponse: { res async throws in XCTAssertEqual(res.status, .ok) })
            }

            let afterReviews = try await XCTUnwrapAsync(await CommunityDetail.find(id, on: app.db))
            XCTAssertEqual(afterReviews.status, DetailStatus.awaitingVerification.rawValue)

            try await app.test(.POST, "roadtrip/v1/details/\(id)/verify", headers: auth(moderator.token), beforeRequest: { req async throws in
                try req.content.encode(RoadTripCommunityController.VerifyRequest(approved: true, sourceChecked: false, note: nil))
            }, afterResponse: { res async throws in
                XCTAssertEqual(res.status, .ok)
                XCTAssertEqual(try res.content.decode(DetailDTO.self).status, DetailStatus.approved.rawValue)
            })

            try await app.test(.GET, "roadtrip/v1/details/for-place?name=The%20Palace%20of%20Fine%20Arts&lat=37.803&lon=-122.448",
                               headers: auth(author.token), afterResponse: { res async throws in
                let details = try res.content.decode([RoadTripCommunityController.NarrationDetail].self)
                XCTAssertEqual(details.map(\.contributorName), ["Maria"])
            })

            try await app.test(.POST, "roadtrip/v1/details/\(id)/played", headers: auth(author.token), afterResponse: { res async throws in
                XCTAssertEqual(res.status, .noContent)
            })

            let authorUser = try await XCTUnwrapAsync(await User.find(author.id, on: app.db))
            XCTAssertEqual(authorUser.xp, 2 + 20 + 10) // submitted + approved + first narrated
            let reviewerUser = try await XCTUnwrapAsync(await User.find(reviewers[0].id, on: app.db))
            XCTAssertEqual(reviewerUser.xp, 2 + 1) // review + consensus bonus
            let modUser = try await XCTUnwrapAsync(await User.find(moderator.id, on: app.db))
            XCTAssertEqual(modUser.xp, 5)
        }
    }
}

private func XCTUnwrapAsync<T>(_ value: T?, file: StaticString = #filePath, line: UInt = #line) async throws -> T {
    try XCTUnwrap(value, file: file, line: line)
}
