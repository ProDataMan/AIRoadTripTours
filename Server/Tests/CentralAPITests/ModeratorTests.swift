import CentralCore
import Fluent
import XCTVapor
@testable import CentralAPI

final class ModeratorRulesTests: XCTestCase {
    private func unmet(_ record: ModeratorRecord, founding: Bool) -> [String] {
        ModeratorRules.requirements(record, foundingPeriod: founding).filter { !$0.met }.map(\.key)
    }

    func testQuizShapeAndScore() {
        XCTAssertEqual(ModeratorQuiz.questions.count, 8)
        for question in ModeratorQuiz.questions {
            XCTAssertTrue(question.options.indices.contains(question.correct))
            XCTAssertEqual(Set(question.options).count, question.options.count)
        }
        // Always picking the same position must not pass.
        for position in 0..<3 { XCTAssertLessThan(ModeratorQuiz.score(.init(repeating: position, count: 8)) ?? 8, 5) }
        let right = ModeratorQuiz.questions.map(\.correct)
        XCTAssertEqual(ModeratorQuiz.score(right), 8)
        XCTAssertNil(ModeratorQuiz.score(Array(right.dropLast())))
        XCTAssertNil(ModeratorQuiz.score(Array(right.dropLast()) + [99]))
    }

    func testFoundingBar() {
        let ok = ModeratorRecord(accountAgeDays: 7, strikes: 0, xp: 0, decidedReviews: 0, agreedReviews: 0, passedQuiz: true)
        XCTAssertEqual(unmet(ok, founding: true), [])
        XCTAssertEqual(unmet(ok, founding: false), ["account_age", "level", "reviews", "agreement"])
        let new = ModeratorRecord(accountAgeDays: 6, strikes: 1, xp: 0, decidedReviews: 0, agreedReviews: 0, passedQuiz: false)
        XCTAssertEqual(unmet(new, founding: true), ["account_age", "strikes", "quiz"])
    }

    func testFullBar() {
        var record = ModeratorRecord(accountAgeDays: 30, strikes: 0, xp: 1_500, decidedReviews: 100, agreedReviews: 85, passedQuiz: true)
        XCTAssertEqual(unmet(record, founding: false), [])
        record.agreedReviews = 84
        XCTAssertEqual(unmet(record, founding: false), ["agreement"])
        record.decidedReviews = 49; record.agreedReviews = 49; record.xp = 1_499
        XCTAssertEqual(unmet(record, founding: false), ["level", "reviews"])
    }
}

final class ModeratorAPITests: XCTestCase {
    private typealias Moderators = RoadTripModeratorController
    private let base = "roadtrip/v1/moderators"
    private struct Person { let id: UUID; let headers: HTTPHeaders }

    private func withApp(_ test: (Application) async throws -> Void) async throws {
        let app = try await Application.make(.testing)
        do {
            try await configure(app)
            app.moderatorFoundingPeriod = true
            try await test(app)
        } catch {
            try await app.asyncShutdown()
            throw error
        }
        try await app.asyncShutdown()
    }

    private func person(_ name: String, role: UserRole = .member, ageDays: Double = 8, on app: Application) async throws -> Person {
        let token = TokenHasher.newToken()
        let user = User(displayName: name, role: role, tokenHash: TokenHasher.hash(token))
        try await user.create(on: app.db)
        user.createdAt = Date().addingTimeInterval(-ageDays * 86_400)
        try await user.save(on: app.db)
        var headers = HTTPHeaders()
        headers.bearerAuthorization = BearerAuthorization(token: token)
        return Person(id: try user.requireID(), headers: headers)
    }

    private func post<Body: Content>(_ path: String, _ body: Body, as who: Person, on app: Application) async throws -> XCTHTTPResponse {
        try await app.sendRequest(.POST, "\(base)/\(path)", headers: who.headers, beforeRequest: { req async throws in
            try req.content.encode(body)
        })
    }

    private func get<Value: Decodable>(_ path: String, _ type: Value.Type, as who: Person, on app: Application) async throws -> Value {
        try await app.sendRequest(.GET, "\(base)/\(path)", headers: who.headers).content.decode(type)
    }

    private func role(_ who: Person, on app: Application) async throws -> String? { try await User.find(who.id, on: app.db)?.role }

    private func quiz(right: Bool, as who: Person, on app: Application) async throws -> XCTHTTPResponse {
        var answers = ModeratorQuiz.questions.map(\.correct)
        if !right { for index in 0..<2 { answers[index] = (answers[index] + 1) % 3 } }
        return try await post("quiz", Moderators.QuizRequest(version: ModeratorQuiz.version, answers: answers), as: who, on: app)
    }

    private func submit(_ who: Person, on app: Application) async throws -> XCTHTTPResponse {
        try await post("applications", Moderators.ApplyRequest(
            motivation: "I have lived here for twenty years and like checking facts.", homeAreaName: "San Francisco",
            homeLatitude: 37.80291, homeLongitude: -122.44842, connections: "I own a cafe"
        ), as: who, on: app)
    }

    /// Passes the quiz, applies and is approved. Returns the application id.
    private func appoint(_ who: Person, by admin: Person, on app: Application) async throws -> UUID {
        _ = try await quiz(right: true, as: who, on: app)
        let sent = try await submit(who, on: app)
        XCTAssertEqual(sent.status, .ok)
        let id = try sent.content.decode(Moderators.ApplicationDTO.self).id
        let decided = try await post("applications/\(id)/decision", Moderators.DecisionRequest(approved: true, note: "Welcome"), as: admin, on: app)
        XCTAssertEqual(decided.status, .ok)
        return id
    }

    private func endProbation(_ id: UUID, on app: Application) async throws {
        let application = try await ModeratorApplication.find(id, on: app.db)
        application?.probationEndsAt = Date().addingTimeInterval(-60)
        try await application?.save(on: app.db)
    }

    func testQuizIsMarkedByTheServerAndLimitedToOneTryADay() async throws {
        try await withApp { app in
            let maria = try await person("Maria", on: app)
            let program = try await app.sendRequest(.GET, "\(base)/program", headers: maria.headers)
            XCTAssertEqual(program.status, .ok)
            XCTAssertFalse(program.body.string.contains("correct\""), "Answers must stay on the server")

            var early = try await submit(maria, on: app)
            XCTAssertEqual(early.status, .forbidden)

            var res = try await quiz(right: false, as: maria, on: app)
            let result = try res.content.decode(Moderators.QuizResultDTO.self)
            XCTAssertEqual(result.score, 6)
            XCTAssertFalse(result.passed)
            res = try await quiz(right: true, as: maria, on: app)
            XCTAssertEqual(res.status, .tooManyRequests)
            early = try await submit(maria, on: app)
            XCTAssertEqual(early.status, .forbidden)

            let attempt = try await ModeratorQuizAttempt.query(on: app.db).first()
            attempt?.createdAt = Date().addingTimeInterval(-86_401)
            try await attempt?.save(on: app.db)
            res = try await quiz(right: true, as: maria, on: app)
            XCTAssertTrue(try res.content.decode(Moderators.QuizResultDTO.self).passed)
            res = try await quiz(right: true, as: maria, on: app)
            XCTAssertEqual(res.status, .conflict, "Already passed")
            res = try await post("quiz", Moderators.QuizRequest(version: 0, answers: []), as: maria, on: app)
            XCTAssertEqual(res.status, .conflict, "Old quiz version")
        }
    }

    func testApplyingChecksTheBarAndRoundsHome() async throws {
        try await withApp { app in
            let new = try await person("New", ageDays: 6, on: app)
            _ = try await quiz(right: true, as: new, on: app)
            var res = try await submit(new, on: app)
            XCTAssertEqual(res.status, .forbidden)

            let maria = try await person("Maria", on: app)
            _ = try await quiz(right: true, as: maria, on: app)
            app.moderatorFoundingPeriod = false
            res = try await submit(maria, on: app)
            XCTAssertEqual(res.status, .forbidden, "The full bar applies when the founding period is off")
            app.moderatorFoundingPeriod = true

            res = try await post("applications", Moderators.ApplyRequest(
                motivation: "Too short", homeAreaName: "SF", homeLatitude: 1, homeLongitude: 1, connections: nil), as: maria, on: app)
            XCTAssertEqual(res.status, .badRequest)
            res = try await post("applications", Moderators.ApplyRequest(
                motivation: "I like checking facts a lot.", homeAreaName: "SF", homeLatitude: 91, homeLongitude: 1, connections: nil), as: maria, on: app)
            XCTAssertEqual(res.status, .badRequest)

            res = try await submit(maria, on: app)
            XCTAssertEqual(res.status, .ok)
            res = try await submit(maria, on: app)
            XCTAssertEqual(res.status, .conflict)
            let user = try await User.find(maria.id, on: app.db)
            XCTAssertEqual(user?.homeLatitude, 37.80)
            XCTAssertEqual(user?.homeLongitude, -122.45)

            // The database also refuses a second open application, in case two arrive together.
            let twin = ModeratorApplication()
            twin.userID = maria.id; twin.pendingUserID = maria.id
            twin.status = ModeratorApplicationStatus.pending.rawValue
            twin.motivation = "x"; twin.homeAreaName = "x"; twin.quizScore = 8
            do { try await twin.create(on: app.db); XCTFail("Expected a constraint failure") } catch {}
        }
    }

    func testFullBarCountsReviewsThatMatchedTheOutcome() async throws {
        try await withApp { app in
            let maria = try await person("Maria", on: app)
            let author = try await person("Author", on: app)
            for (status, accuracy) in [(DetailStatus.approved, 5), (.rejected, 5), (.paused, 5), (.inReview, 5), (.rejected, 1)] {
                let detail = Self.detail(by: author.id, status: status)
                try await detail.create(on: app.db)
                try await Self.review(of: detail.requireID(), by: maria.id, accuracy: accuracy).create(on: app.db)
            }
            let user = try await User.find(maria.id, on: app.db)
            let reviewer = try XCTUnwrap(user)
            let record = try await ModeratorProgram.record(for: reviewer, on: app.db)
            XCTAssertEqual(record.decidedReviews, 4)
            XCTAssertEqual(record.agreedReviews, 3)
        }
    }

    func testOnlyAdminsDecideAndADeclineMeansAWait() async throws {
        try await withApp { app in
            let admin = try await person("Owner", role: .admin, on: app)
            let mod = try await person("Mod", role: .moderator, on: app)
            let maria = try await person("Maria", on: app)
            _ = try await quiz(right: true, as: maria, on: app)
            let id = try await submit(maria, on: app).content.decode(Moderators.ApplicationDTO.self).id
            let decline = Moderators.DecisionRequest(approved: false, note: "Please review more first")

            for outsider in [maria, mod] {
                let decision = try await post("applications/\(id)/decision", decline, as: outsider, on: app)
                XCTAssertEqual(decision.status, .forbidden)
                for path in ["applications", "audits"] {
                    let list = try await app.sendRequest(.GET, "\(base)/\(path)", headers: outsider.headers)
                    XCTAssertEqual(list.status, .forbidden)
                }
            }
            let waiting = try await get("applications", [Moderators.ReviewDTO].self, as: admin, on: app)
            XCTAssertEqual(waiting.map(\.application.id), [id])
            XCTAssertEqual(waiting.first?.connections, "I own a cafe")
            XCTAssertEqual(waiting.first?.application.quizScore, 8)

            var res = try await post("applications/\(id)/decision", decline, as: admin, on: app)
            XCTAssertEqual(res.status, .ok)
            res = try await post("applications/\(id)/decision", Moderators.DecisionRequest(approved: true, note: nil), as: admin, on: app)
            XCTAssertEqual(res.status, .conflict)
            let after = try await role(maria, on: app)
            XCTAssertEqual(after, "member")

            let program = try await get("program", Moderators.ProgramDTO.self, as: maria, on: app)
            XCTAssertEqual(program.application?.note, "Please review more first")
            XCTAssertFalse(program.canApply)
            XCTAssertNotNil(program.reapplyAt)
            res = try await submit(maria, on: app)
            XCTAssertEqual(res.status, .forbidden)
            let old = try await ModeratorApplication.find(id, on: app.db)
            old?.closedAt = Date().addingTimeInterval(-30 * 86_400 - 60)
            try await old?.save(on: app.db)
            res = try await submit(maria, on: app)
            XCTAssertEqual(res.status, .ok)
        }
    }

    func testProbationAuditsEveryCheckUntilTheOwnerDecides() async throws {
        try await withApp { app in
            let admin = try await person("Owner", role: .admin, on: app)
            let maria = try await person("Maria", on: app)
            let author = try await person("Author", on: app)
            let id = try await appoint(maria, by: admin, on: app)
            let appointed = try await role(maria, on: app)
            XCTAssertEqual(appointed, "moderator")

            // Past the end date but undecided: still audited.
            try await endProbation(id, on: app)
            let detailID = try await reviewedDetail(by: author.id, on: app)
            try await verify(detailID, as: maria, on: app)
            var status = try await CommunityDetail.find(detailID, on: app.db)?.status
            XCTAssertEqual(status, "approved")

            var audits = try await get("audits", [Moderators.AuditDTO].self, as: admin, on: app)
            XCTAssertEqual(audits.map(\.subjectID), [detailID])
            XCTAssertEqual(audits.first?.moderatorName, "Maria")
            let wrong = Moderators.AuditRequest(correct: false, note: "The date is off")
            var res = try await post("audits/\(audits[0].id)", wrong, as: admin, on: app)
            XCTAssertEqual(res.status, .noContent)
            res = try await post("audits/\(audits[0].id)", wrong, as: admin, on: app)
            XCTAssertEqual(res.status, .conflict)
            status = try await CommunityDetail.find(detailID, on: app.db)?.status
            XCTAssertEqual(status, "paused", "A wrong approval leaves narration")
            // One more report must not bring it back.
            _ = try await app.sendRequest(.POST, "roadtrip/v1/details/\(detailID)/report", headers: admin.headers)
            status = try await CommunityDetail.find(detailID, on: app.db)?.status
            XCTAssertEqual(status, "paused")
            try await verify(detailID, as: admin, on: app)
            status = try await CommunityDetail.find(detailID, on: app.db)?.status
            XCTAssertEqual(status, "approved")
            audits = try await get("audits", [Moderators.AuditDTO].self, as: admin, on: app)
            XCTAssertTrue(audits.isEmpty, "The owner's own checks aren't audited")

            let review = try await get("applications", [Moderators.ReviewDTO].self, as: admin, on: app).first
            XCTAssertEqual(review?.checksRight, 0)
            XCTAssertEqual(review?.checksWrong, 1)
            XCTAssertEqual(review?.checksWaiting, 0)

            let before = try await User.find(maria.id, on: app.db)?.xp ?? 0
            res = try await post("applications/\(id)/probation", Moderators.ProbationRequest(action: "confirm", note: nil), as: admin, on: app)
            XCTAssertEqual(res.status, .ok)
            let after = try await User.find(maria.id, on: app.db)?.xp ?? 0
            XCTAssertEqual(after - before, 15)
            let next = try await reviewedDetail(by: author.id, on: app)
            try await verify(next, as: maria, on: app)
            audits = try await get("audits", [Moderators.AuditDTO].self, as: admin, on: app)
            XCTAssertTrue(audits.isEmpty)
        }
    }

    func testWrongPhotoApprovalGoesBackToTheQueue() async throws {
        try await withApp { app in
            let admin = try await person("Owner", role: .admin, on: app)
            let maria = try await person("Maria", on: app)
            let author = try await person("Author", on: app)
            _ = try await appoint(maria, by: admin, on: app)
            let photo = SightPhoto()
            photo.normalizedName = "pier"; photo.placeName = "Pier"; photo.latitude = 1; photo.longitude = 1
            photo.authorID = author.id; photo.authorName = "Author"; photo.status = PhotoStatus.inReview.rawValue
            photo.sha256 = "x"; photo.byteCount = 1; photo.width = 1; photo.height = 1; photo.licenseVersion = 1
            photo.caption = "Sunset"
            try await photo.create(on: app.db)
            let photoID = try photo.requireID()
            let res = try await app.sendRequest(.POST, "roadtrip/v1/photos/\(photoID)/moderate", headers: maria.headers, beforeRequest: { req async throws in
                try req.content.encode(RoadTripPhotoController.ModerateRequest(approved: true, note: nil))
            })
            XCTAssertEqual(res.status, .ok)
            let waiting = try await get("audits", [Moderators.AuditDTO].self, as: admin, on: app)
            let audit = try XCTUnwrapOne(waiting)
            XCTAssertEqual(audit.kind, "photo")
            XCTAssertEqual(audit.text, "Sunset")
            _ = try await post("audits/\(audit.id)", Moderators.AuditRequest(correct: false, note: nil), as: admin, on: app)
            let status = try await SightPhoto.find(photoID, on: app.db)?.status
            XCTAssertEqual(status, PhotoStatus.inReview.rawValue)
        }
    }

    func testExtendRemoveAndStepDown() async throws {
        try await withApp { app in
            let admin = try await person("Owner", role: .admin, on: app)
            let maria = try await person("Maria", on: app)
            let id = try await appoint(maria, by: admin, on: app)
            func act(_ action: String) async throws -> XCTHTTPResponse {
                try await post("applications/\(id)/probation", Moderators.ProbationRequest(action: action, note: "Note"), as: admin, on: app)
            }
            let start = try await ModeratorApplication.find(id, on: app.db)?.probationEndsAt
            var res = try await act("confirm")
            XCTAssertEqual(res.status, .conflict, "Too early to confirm")
            res = try await act("promote")
            XCTAssertEqual(res.status, .badRequest)
            res = try await act("extend")
            XCTAssertEqual(res.status, .ok)
            let end = try await ModeratorApplication.find(id, on: app.db)?.probationEndsAt
            XCTAssertEqual(end?.timeIntervalSince(try XCTUnwrap(start)) ?? 0, 30 * 86_400, accuracy: 2)
            res = try await act("remove")
            XCTAssertEqual(res.status, .ok)
            var now = try await role(maria, on: app)
            XCTAssertEqual(now, "member")
            let program = try await get("program", Moderators.ProgramDTO.self, as: maria, on: app)
            XCTAssertEqual(program.application?.status, "removed")
            XCTAssertNotNil(program.reapplyAt)

            let sam = try await person("Sam", on: app)
            _ = try await appoint(sam, by: admin, on: app)
            res = try await app.sendRequest(.POST, "\(base)/step-down", headers: sam.headers)
            XCTAssertEqual(res.status, .noContent)
            now = try await role(sam, on: app)
            XCTAssertEqual(now, "member")
            res = try await submit(sam, on: app)
            XCTAssertEqual(res.status, .ok, "No wait after stepping down")
            for refused in [admin, maria] {
                res = try await app.sendRequest(.POST, "\(base)/step-down", headers: refused.headers)
                XCTAssertEqual(res.status, .forbidden)
            }
        }
    }

    func testAdminRoleCommandKeepsApplicationsInStep() async throws {
        try await withApp { app in
            let admin = try await person("Owner", role: .admin, on: app)
            func setRole(_ who: Person, _ role: String) async throws {
                let res = try await app.sendRequest(.POST, "v1/admin/users/\(who.id)/role", headers: admin.headers, beforeRequest: { req async throws in
                    try req.content.encode(["role": role])
                })
                XCTAssertEqual(res.status, .ok)
            }
            let maria = try await person("Maria", on: app)
            let id = try await appoint(maria, by: admin, on: app)
            try await setRole(maria, "moderator")
            var status = try await ModeratorApplication.find(id, on: app.db)?.status
            XCTAssertEqual(status, "probation")
            try await setRole(maria, "member")
            status = try await ModeratorApplication.find(id, on: app.db)?.status
            XCTAssertEqual(status, "removed")

            let sam = try await person("Sam", on: app)
            _ = try await quiz(right: true, as: sam, on: app)
            let pending = try await submit(sam, on: app).content.decode(Moderators.ApplicationDTO.self).id
            try await setRole(sam, "moderator")
            status = try await ModeratorApplication.find(pending, on: app.db)?.status
            XCTAssertEqual(status, "confirmed")
        }
    }

    // MARK: - Helpers

    private func verify(_ id: UUID, as who: Person, on app: Application) async throws {
        let res = try await app.sendRequest(.POST, "roadtrip/v1/details/\(id)/verify", headers: who.headers, beforeRequest: { req async throws in
            try req.content.encode(RoadTripCommunityController.VerifyRequest(approved: true, sourceChecked: false, note: nil))
        })
        XCTAssertEqual(res.status, .ok)
    }

    /// A detail that five travelers liked, waiting for a moderator.
    private func reviewedDetail(by author: UUID, on app: Application) async throws -> UUID {
        let detail = Self.detail(by: author, status: .awaitingVerification)
        try await detail.create(on: app.db)
        let id = try detail.requireID()
        for index in 1...5 {
            let reviewer = try await person("Reviewer \(index)", ageDays: 60, on: app)
            try await Self.review(of: id, by: reviewer.id, accuracy: 5).create(on: app.db)
        }
        return id
    }

    private static func review(of detailID: UUID, by reviewerID: UUID, accuracy: Int) -> DetailReview {
        let review = DetailReview()
        review.detailID = detailID; review.reviewerID = reviewerID
        review.accuracy = accuracy; review.usefulness = 5; review.writing = 5
        review.unsafe = false; review.outdated = false; review.duplicate = false; review.visited = false
        return review
    }

    private func XCTUnwrapOne<Value>(_ values: [Value]) throws -> Value {
        XCTAssertEqual(values.count, 1)
        return try XCTUnwrap(values.first)
    }

    private static func detail(by author: UUID, status: DetailStatus) -> CommunityDetail {
        let detail = CommunityDetail()
        detail.normalizedName = "pier"; detail.placeName = "Pier"; detail.latitude = 1; detail.longitude = 1
        detail.kind = DetailKind.detail.rawValue; detail.text = "Sea lions moved in and never left."
        detail.authorID = author; detail.authorName = "Author"; detail.status = status.rawValue
        detail.isHistoryClaim = false; detail.reportCount = 0; detail.playCount = 0
        detail.apply(.empty)
        return detail
    }
}
