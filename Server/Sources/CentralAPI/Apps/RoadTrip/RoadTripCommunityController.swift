import CentralCore
import Fluent
import Vapor

struct DetailDTO: Content {
    let id: UUID
    let placeName: String
    let latitude: Double
    let longitude: Double
    let kind: String
    let text: String
    let sourceURL: String?
    let authorName: String
    let status: String
    let reviewCount: Int
    let accuracy: Double
    let usefulness: Double
    let writing: Double
    let interest: Double?
    let positiveShare: Double
    let playCount: Int
    let createdAt: Date?

    init(_ detail: CommunityDetail) throws {
        id = try detail.requireID()
        placeName = detail.placeName
        latitude = detail.latitude
        longitude = detail.longitude
        kind = detail.kind
        text = detail.text
        sourceURL = detail.sourceURL
        authorName = detail.authorName
        status = detail.status
        reviewCount = detail.reviewCount
        accuracy = detail.avgAccuracy
        usefulness = detail.avgUsefulness
        writing = detail.avgWriting
        interest = detail.avgInterest
        positiveShare = detail.positiveShare
        playCount = detail.playCount
        createdAt = detail.createdAt
    }
}

/// Community details: submit, review, verify, narrate, report. Rules: CentralCore.CommunityRules.
struct RoadTripCommunityController: RouteCollection {

    struct SubmitRequest: Content {
        let placeName: String
        let latitude: Double
        let longitude: Double
        let text: String
        let kind: String?
        let sourceURL: String?
    }

    struct ReviewRequest: Content {
        let accuracy: Int
        let usefulness: Int
        let writing: Int
        let interest: Int?
        let unsafe: Bool?
        let outdated: Bool?
        let duplicate: Bool?
        let visited: Bool?
        let comment: String?
    }

    struct VerifyRequest: Content {
        let approved: Bool
        let sourceChecked: Bool?
        let note: String?
    }

    struct ReportRequest: Content {
        let reason: String?
    }

    /// What the app speaks after a story.
    struct NarrationDetail: Content {
        let id: UUID
        let text: String
        let contributorName: String
    }

    func boot(routes: RoutesBuilder) throws {
        let details = routes.grouped("roadtrip", "v1", "details")
            .grouped(UserTokenAuthenticator(), User.guardMiddleware())
        details.post(use: submit)
        details.get("for-place", use: forPlace)
        details.get("mine", use: mine)
        details.get("review-queue", use: reviewQueue)
        details.get("moderation-queue", use: moderationQueue)
        details.post(":detailID", "reviews", use: review)
        details.post(":detailID", "verify", use: verify)
        details.post(":detailID", "report", use: report)
        details.post(":detailID", "played", use: played)
    }

    // MARK: - Submit

    @Sendable
    func submit(req: Request) async throws -> DetailDTO {
        let user = try req.requireUser()
        let body = try req.content.decode(SubmitRequest.self)
        let text = body.text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard (20...400).contains(text.count) else {
            throw Abort(.badRequest, reason: "A community detail is 20–400 characters (about 15–25 seconds spoken).")
        }
        guard (-90...90).contains(body.latitude), (-180...180).contains(body.longitude) else {
            throw Abort(.badRequest, reason: "Invalid coordinates.")
        }
        let kind = DetailKind(rawValue: body.kind ?? "detail") ?? .detail

        let detail = CommunityDetail()
        detail.normalizedName = PlaceName.normalize(body.placeName)
        detail.placeName = body.placeName
        detail.latitude = body.latitude
        detail.longitude = body.longitude
        detail.kind = kind.rawValue
        detail.text = text
        detail.sourceURL = body.sourceURL
        detail.authorID = try user.requireID()
        detail.authorName = user.displayName
        detail.status = DetailStatus.inReview.rawValue
        detail.isHistoryClaim = CommunityText.looksLikeHistoryClaim(text)
        detail.apply(.empty)
        detail.reportCount = 0
        detail.playCount = 0
        try await detail.create(on: req.db)

        try await XPLedger.award(.detailSubmitted, to: user.requireID(), app: roadTripApp, referenceID: detail.id, on: req.db)
        return try DetailDTO(detail)
    }

    // MARK: - Narration

    /// GET /roadtrip/v1/details/for-place?name&lat&lon → up to 2 approved details to speak after the story.
    /// Picks from the top-scoring few and favors the least-played, so regular drivers hear something new.
    @Sendable
    func forPlace(req: Request) async throws -> [NarrationDetail] {
        guard let name = req.query[String.self, at: "name"],
              let lat = req.query[Double.self, at: "lat"],
              let lon = req.query[Double.self, at: "lon"] else {
            throw Abort(.badRequest, reason: "name, lat and lon are required.")
        }
        let candidates = try await CommunityDetail.query(on: req.db)
            .filter(\.$normalizedName == PlaceName.normalize(name))
            .filter(\.$status == DetailStatus.approved.rawValue)
            .filter(\.$kind == DetailKind.detail.rawValue)
            .all()
            .filter {
                PlaceName.distanceMeters(lat1: lat, lon1: lon, lat2: $0.latitude, lon2: $0.longitude) <= PlaceName.matchRadiusMeters
            }

        let top = candidates
            .sorted { CommunityRules.narrationScore($0.summary) > CommunityRules.narrationScore($1.summary) }
            .prefix(CommunityRules.maximumSpokenDetails * 2)
            .sorted { $0.playCount < $1.playCount }
            .prefix(CommunityRules.maximumSpokenDetails)

        return try top.map { NarrationDetail(id: try $0.requireID(), text: $0.text, contributorName: $0.authorName) }
    }

    /// POST /roadtrip/v1/details/:id/played: counts plays, rewards the author on first narration and every 100 plays.
    @Sendable
    func played(req: Request) async throws -> HTTPStatus {
        let detail = try await findDetail(req)
        guard detail.detailStatus == .approved else { return .noContent }
        detail.playCount += 1
        try await detail.save(on: req.db)

        if detail.playCount == 1 {
            try await XPLedger.award(.detailFirstNarrated, to: detail.authorID, app: roadTripApp, referenceID: detail.id, on: req.db)
        } else if detail.playCount % 100 == 0 {
            let earned = try await XPEvent.query(on: req.db)
                .filter(\.$referenceID == detail.id)
                .filter(\.$action == XPAction.detailPlays.rawValue)
                .count()
            if earned < 50 {
                try await XPLedger.award(.detailPlays, to: detail.authorID, app: roadTripApp, referenceID: detail.id, on: req.db)
            }
        }
        return .noContent
    }

    // MARK: - Queues

    @Sendable
    func mine(req: Request) async throws -> [DetailDTO] {
        let user = try req.requireUser()
        return try await CommunityDetail.query(on: req.db)
            .filter(\.$authorID == user.requireID())
            .sort(\.$createdAt, .descending)
            .limit(100)
            .all()
            .map { try DetailDTO($0) }
    }

    /// Details still collecting reviews that this user did not write and has not reviewed,
    /// nearest first when `lat`/`lon` are given (or the user's home).
    @Sendable
    func reviewQueue(req: Request) async throws -> [DetailDTO] {
        let user = try req.requireUser()
        let userID = try user.requireID()
        let reviewed = Set(try await DetailReview.query(on: req.db).filter(\.$reviewerID == userID).all().map(\.detailID))
        let pending = try await CommunityDetail.query(on: req.db)
            .filter(\.$status == DetailStatus.inReview.rawValue)
            .filter(\.$authorID != userID)
            .limit(500)
            .all()
            .filter { detail in detail.id.map { !reviewed.contains($0) } ?? false }
        return try sortedByDistance(pending, req: req, user: user).prefix(50).map { try DetailDTO($0) }
    }

    /// Moderators: details that passed community review and need verification, plus paused ones.
    @Sendable
    func moderationQueue(req: Request) async throws -> [DetailDTO] {
        let user = try req.requireRole(.moderator)
        let userID = try user.requireID()
        let verified = Set(try await DetailVerification.query(on: req.db).filter(\.$moderatorID == userID).all().map(\.detailID))
        let waiting = try await CommunityDetail.query(on: req.db)
            .group(.or) { group in
                group.filter(\.$status == DetailStatus.awaitingVerification.rawValue)
                group.filter(\.$status == DetailStatus.paused.rawValue)
            }
            .filter(\.$authorID != userID)
            .limit(500)
            .all()
            .filter { detail in detail.id.map { !verified.contains($0) } ?? false }
        return try sortedByDistance(waiting, req: req, user: user).prefix(50).map { try DetailDTO($0) }
    }

    // MARK: - Review, verify, report

    @Sendable
    func review(req: Request) async throws -> DetailDTO {
        let user = try req.requireUser()
        let userID = try user.requireID()
        let detail = try await findDetail(req)
        guard detail.authorID != userID else { throw Abort(.forbidden, reason: "You can't review your own detail.") }
        guard detail.detailStatus == .inReview || detail.detailStatus == .awaitingVerification else {
            throw Abort(.conflict, reason: "This detail is no longer open for review.")
        }
        let body = try req.content.decode(ReviewRequest.self)
        for score in [body.accuracy, body.usefulness, body.writing] + (body.interest.map { [$0] } ?? []) {
            guard (1...5).contains(score) else { throw Abort(.badRequest, reason: "Ratings are 1–5.") }
        }
        if try await DetailReview.query(on: req.db)
            .filter(\.$detailID == detail.requireID())
            .filter(\.$reviewerID == userID)
            .first() != nil {
            throw Abort(.conflict, reason: "You've already reviewed this detail.")
        }

        let review = DetailReview()
        review.detailID = try detail.requireID()
        review.reviewerID = userID
        review.accuracy = body.accuracy
        review.usefulness = body.usefulness
        review.writing = body.writing
        review.interest = body.interest
        review.unsafe = body.unsafe ?? false
        review.outdated = body.outdated ?? false
        review.duplicate = body.duplicate ?? false
        review.visited = body.visited ?? false
        review.comment = body.comment
        try await review.create(on: req.db)

        try await XPLedger.award(.review, to: userID, app: roadTripApp, referenceID: detail.id, on: req.db)
        try await CommunityWorkflow.recompute(detail, on: req.db)
        return try DetailDTO(detail)
    }

    @Sendable
    func verify(req: Request) async throws -> DetailDTO {
        let moderator = try req.requireRole(.moderator)
        let moderatorID = try moderator.requireID()
        let detail = try await findDetail(req)
        guard detail.authorID != moderatorID else {
            throw Abort(.forbidden, reason: "Moderators can't verify their own details.")
        }
        guard [.awaitingVerification, .paused, .inReview].contains(detail.detailStatus) else {
            throw Abort(.conflict, reason: "This detail is not waiting for verification.")
        }
        let body = try req.content.decode(VerifyRequest.self)

        if let existing = try await DetailVerification.query(on: req.db)
            .filter(\.$detailID == detail.requireID())
            .filter(\.$moderatorID == moderatorID)
            .first() {
            guard detail.detailStatus == .paused else { throw Abort(.conflict, reason: "You've already verified this detail.") }
            // Re-verifying a paused detail replaces the earlier decision.
            try await existing.delete(on: req.db)
        }

        let verification = DetailVerification()
        verification.detailID = try detail.requireID()
        verification.moderatorID = moderatorID
        verification.approved = body.approved
        verification.sourceChecked = body.sourceChecked ?? false
        verification.note = body.note
        try await verification.create(on: req.db)
        try await ModeratorProgram.recordCheck(of: detail, approved: body.approved, note: body.note, by: moderator, on: req.db)

        if detail.detailStatus == .paused, body.approved {
            // A moderator cleared the listener reports: reset them so the detail goes back into narration.
            try await DetailReport.query(on: req.db).filter(\.$detailID == detail.requireID()).delete()
            detail.reportCount = 0
        }

        try await XPLedger.award(
            verification.sourceChecked ? .moderatorVerificationWithSource : .moderatorVerification,
            to: moderatorID, app: roadTripApp, referenceID: detail.id, on: req.db
        )
        try await CommunityWorkflow.recompute(detail, on: req.db)
        return try DetailDTO(detail)
    }

    /// A listener's "that's wrong". Three reports pause an approved detail until a moderator re-verifies it.
    @Sendable
    func report(req: Request) async throws -> DetailDTO {
        let user = try req.requireUser()
        let detail = try await findDetail(req)
        let body = try? req.content.decode(ReportRequest.self)
        let alreadyReported = try await DetailReport.query(on: req.db)
            .filter(\.$detailID == detail.requireID())
            .filter(\.$userID == user.requireID())
            .first() != nil
        if !alreadyReported {
            let report = DetailReport()
            report.detailID = try detail.requireID()
            report.userID = try user.requireID()
            report.reason = body?.reason
            try await report.create(on: req.db)
            detail.reportCount += 1
            try await CommunityWorkflow.recompute(detail, on: req.db)
        }
        return try DetailDTO(detail)
    }

    // MARK: - Helpers

    private func findDetail(_ req: Request) async throws -> CommunityDetail {
        guard let id = req.parameters.get("detailID", as: UUID.self),
              let detail = try await CommunityDetail.find(id, on: req.db) else { throw Abort(.notFound) }
        return detail
    }

    private func sortedByDistance(_ details: [CommunityDetail], req: Request, user: User) -> [CommunityDetail] {
        let lat = req.query[Double.self, at: "lat"] ?? user.homeLatitude
        let lon = req.query[Double.self, at: "lon"] ?? user.homeLongitude
        guard let lat, let lon else {
            return details.sorted { ($0.createdAt ?? .distantPast) < ($1.createdAt ?? .distantPast) }
        }
        return details.sorted {
            PlaceName.distanceMeters(lat1: lat, lon1: lon, lat2: $0.latitude, lon2: $0.longitude)
                < PlaceName.distanceMeters(lat1: lat, lon1: lon, lat2: $1.latitude, lon2: $1.longitude)
        }
    }
}

enum CommunityText {
    /// Mentions of a year ("in 1915", "since 2003") make a claim historical, which needs two moderator checks.
    static func looksLikeHistoryClaim(_ text: String) -> Bool {
        text.range(of: #"\b(1[0-9]{3}|20[0-9]{2})\b"#, options: .regularExpression) != nil
    }
}

enum CommunityWorkflow {
    /// Re-applies the rules after a review, verification or report, and pays out XP on status changes.
    static func recompute(_ detail: CommunityDetail, on db: Database) async throws {
        let detailID = try detail.requireID()
        let reviews = try await DetailReview.query(on: db).filter(\.$detailID == detailID).all()
        let reviewerIDs = Array(Set(reviews.map(\.reviewerID)))
        let reviewers = try await User.query(on: db).filter(\.$id ~~ reviewerIDs).all()
        let reviewerByID = Dictionary(uniqueKeysWithValues: reviewers.compactMap { user in user.id.map { ($0, user) } })

        let inputs: [(review: DetailReview, input: ReviewInput)] = reviews.map { review in
            let reviewer = reviewerByID[review.reviewerID]
            return (review, ReviewInput(
                accuracy: review.accuracy, usefulness: review.usefulness, writing: review.writing,
                interest: review.interest, unsafe: review.unsafe, outdated: review.outdated,
                duplicate: review.duplicate, visited: review.visited,
                reviewerRole: reviewer?.userRole ?? .member,
                reviewerAccountAgeDays: reviewer?.accountAgeDays ?? 0
            ))
        }
        let summary = CommunityRules.summarize(inputs.map(\.input))
        detail.apply(summary)

        let verifications = try await DetailVerification.query(on: db).filter(\.$detailID == detailID).all()
        let previous = detail.detailStatus
        let next = CommunityRules.status(
            current: previous,
            summary: summary,
            verifications: verifications.map { VerificationInput(approved: $0.approved) },
            requiredVerifications: CommunityRules.requiredVerifications(kind: detail.detailKind, isHistoryClaim: detail.isHistoryClaim),
            listenerReports: detail.reportCount
        )
        detail.status = next.rawValue
        try await detail.save(on: db)

        guard next != previous else { return }

        // First approval pays the author.
        if next == .approved, previous != .paused {
            let action: XPAction = detail.detailKind == .correction ? .correctionAccepted : .detailApproved
            try await XPLedger.award(action, to: detail.authorID, app: roadTripApp, referenceID: detailID, on: db)
        }

        // Final decision: reviewers who agreed with it get a small bonus.
        let isFinal = (next == .approved && previous != .paused) || next == .rejected
        if isFinal {
            let approved = next == .approved
            for entry in inputs where entry.input.isPositive == approved {
                try await XPLedger.award(.reviewConsensusBonus, to: entry.review.reviewerID, app: roadTripApp, referenceID: detailID, on: db)
            }
        }
    }
}
