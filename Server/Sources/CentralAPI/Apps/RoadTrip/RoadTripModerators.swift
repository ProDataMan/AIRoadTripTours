import CentralCore
import Fluent
import Vapor

// MARK: - Models

/// One application and everything that follows from it: decision, probation and how it ended.
final class ModeratorApplication: Model, @unchecked Sendable {
    static let schema = "roadtrip_moderator_applications"

    @ID(key: .id) var id: UUID?
    @Field(key: "user_id") var userID: UUID
    /// The user id while the application is pending, then empty. Unique, so a person can't have two open applications.
    @OptionalField(key: "pending_user_id") var pendingUserID: UUID?
    @Field(key: "status") var status: String
    @Field(key: "motivation") var motivation: String
    @Field(key: "home_area_name") var homeAreaName: String
    /// Businesses and groups the person is connected to. Only the owner sees it.
    @OptionalField(key: "connections") var connections: String?
    @Field(key: "quiz_score") var quizScore: Int
    /// The owner's latest note. The applicant sees it.
    @OptionalField(key: "note") var note: String?
    @OptionalField(key: "probation_ends_at") var probationEndsAt: Date?
    /// When it was declined, or when the person stopped being a moderator.
    @OptionalField(key: "closed_at") var closedAt: Date?
    @Timestamp(key: "created_at", on: .create) var createdAt: Date?

    init() {}

    var applicationStatus: ModeratorApplicationStatus { ModeratorApplicationStatus(rawValue: status) ?? .pending }

    func close(as status: ModeratorApplicationStatus) {
        self.status = status.rawValue
        pendingUserID = nil
        closedAt = Date()
    }
}

final class ModeratorQuizAttempt: Model, @unchecked Sendable {
    static let schema = "roadtrip_moderator_quiz_attempts"

    @ID(key: .id) var id: UUID?
    @Field(key: "user_id") var userID: UUID
    /// 1, 2, 3… Unique per person, so two attempts sent at once can't both count.
    @Field(key: "number") var number: Int
    @Field(key: "quiz_version") var quizVersion: Int
    @Field(key: "score") var score: Int
    @Timestamp(key: "created_at", on: .create) var createdAt: Date?

    init() {}

    var passed: Bool { score >= ModeratorQuiz.passMark }
}

/// One check made during probation, for the owner to mark right or wrong.
final class ModeratorCheck: Model, @unchecked Sendable {
    static let schema = "roadtrip_moderator_checks"

    @ID(key: .id) var id: UUID?
    @Field(key: "application_id") var applicationID: UUID
    @Field(key: "moderator_id") var moderatorID: UUID
    @Field(key: "kind") var kind: String
    @Field(key: "subject_id") var subjectID: UUID
    @Field(key: "place_name") var placeName: String
    /// The detail's text or the photo's caption, as it was when it was checked.
    @OptionalField(key: "text") var text: String?
    @OptionalField(key: "source_url") var sourceURL: String?
    @Field(key: "approved") var approved: Bool
    @OptionalField(key: "note") var note: String?
    @OptionalField(key: "correct") var correct: Bool?
    @OptionalField(key: "audit_note") var auditNote: String?
    @Timestamp(key: "created_at", on: .create) var createdAt: Date?

    init() {}

    enum Kind: String { case detail, photo }
}

struct CreateRoadTripModerators: AsyncMigration {
    func prepare(on database: Database) async throws {
        try await database.schema(ModeratorApplication.schema)
            .id()
            .field("user_id", .uuid, .required, .references(User.schema, "id", onDelete: .cascade))
            .field("pending_user_id", .uuid)
            .field("status", .string, .required)
            .field("motivation", .string, .required)
            .field("home_area_name", .string, .required)
            .field("connections", .string)
            .field("quiz_score", .int, .required)
            .field("note", .string)
            .field("probation_ends_at", .datetime)
            .field("closed_at", .datetime)
            .field("created_at", .datetime)
            .unique(on: "pending_user_id")
            .create()

        try await database.schema(ModeratorQuizAttempt.schema)
            .id()
            .field("user_id", .uuid, .required, .references(User.schema, "id", onDelete: .cascade))
            .field("number", .int, .required)
            .field("quiz_version", .int, .required)
            .field("score", .int, .required)
            .field("created_at", .datetime)
            .unique(on: "user_id", "number")
            .create()

        try await database.schema(ModeratorCheck.schema)
            .id()
            .field("application_id", .uuid, .required, .references(ModeratorApplication.schema, "id", onDelete: .cascade))
            .field("moderator_id", .uuid, .required, .references(User.schema, "id", onDelete: .cascade))
            .field("kind", .string, .required)
            .field("subject_id", .uuid, .required)
            .field("place_name", .string, .required)
            .field("text", .string)
            .field("source_url", .string)
            .field("approved", .bool, .required)
            .field("note", .string)
            .field("correct", .bool)
            .field("audit_note", .string)
            .field("created_at", .datetime)
            .create()
    }

    func revert(on database: Database) async throws {
        try await database.schema(ModeratorCheck.schema).delete()
        try await database.schema(ModeratorQuizAttempt.schema).delete()
        try await database.schema(ModeratorApplication.schema).delete()
    }
}

// MARK: - Program

extension Application {
    private struct FoundingPeriodKey: StorageKey { typealias Value = Bool }

    /// On unless `MODERATOR_FOUNDING_PERIOD` is `false`. See `ModeratorRules.requirements`.
    var moderatorFoundingPeriod: Bool {
        get { storage[FoundingPeriodKey.self] ?? (Environment.get("MODERATOR_FOUNDING_PERIOD") != "false") }
        set { storage[FoundingPeriodKey.self] = newValue }
    }
}

enum ModeratorProgram {
    static func latestApplication(of userID: UUID, on db: Database) async throws -> ModeratorApplication? {
        try await ModeratorApplication.query(on: db)
            .filter(\.$userID == userID)
            .sort(\.$createdAt, .descending)
            .first()
    }

    static func passedAttempt(of userID: UUID, on db: Database) async throws -> ModeratorQuizAttempt? {
        try await ModeratorQuizAttempt.query(on: db)
            .filter(\.$userID == userID)
            .filter(\.$quizVersion == ModeratorQuiz.version)
            .filter(\.$score >= ModeratorQuiz.passMark)
            .first()
    }

    static func record(for user: User, on db: Database) async throws -> ModeratorRecord {
        let userID = try user.requireID()
        let reviews = try await DetailReview.query(on: db).filter(\.$reviewerID == userID).all()
        let details = reviews.isEmpty ? [] : try await CommunityDetail.query(on: db)
            .filter(\.$id ~~ reviews.map(\.detailID))
            .all()
        let outcomes: [UUID: Bool] = details.reduce(into: [:]) { result, detail in
            guard let id = detail.id else { return }
            switch detail.detailStatus {
            case .approved, .paused: result[id] = true
            case .rejected: result[id] = false
            default: break
            }
        }
        var decided = 0
        var agreed = 0
        for review in reviews {
            guard let approved = outcomes[review.detailID] else { continue }
            let input = ReviewInput(
                accuracy: review.accuracy, usefulness: review.usefulness, writing: review.writing,
                unsafe: review.unsafe, duplicate: review.duplicate
            )
            decided += 1
            if input.isPositive == approved { agreed += 1 }
        }
        return ModeratorRecord(
            accountAgeDays: user.accountAgeDays, strikes: user.strikes, xp: user.xp,
            decidedReviews: decided, agreedReviews: agreed,
            passedQuiz: try await passedAttempt(of: userID, on: db) != nil
        )
    }

    /// When the person may apply again, if a decline or removal still blocks them.
    static func reapplyDate(after application: ModeratorApplication?) -> Date? {
        guard let application, [.declined, .removed].contains(application.applicationStatus),
              let closedAt = application.closedAt else { return nil }
        let date = closedAt.addingTimeInterval(Double(ModeratorRules.reapplyAfterDays) * 86_400)
        return date > Date() ? date : nil
    }

    static func recordCheck(of detail: CommunityDetail, approved: Bool, note: String?, by moderator: User, on db: Database) async throws {
        try await record(
            .detail, subjectID: detail.requireID(), placeName: detail.placeName, text: detail.text,
            sourceURL: detail.sourceURL, approved: approved, note: note, by: moderator, on: db
        )
    }

    static func recordCheck(of photo: SightPhoto, approved: Bool, note: String?, by moderator: User, on db: Database) async throws {
        try await record(
            .photo, subjectID: photo.requireID(), placeName: photo.placeName, text: photo.caption,
            sourceURL: nil, approved: approved, note: note, by: moderator, on: db
        )
    }

    /// Keeps a check for the owner to audit. Only for moderators on probation, however long that has run.
    private static func record(
        _ kind: ModeratorCheck.Kind, subjectID: UUID, placeName: String, text: String?,
        sourceURL: String?, approved: Bool, note: String?, by moderator: User, on db: Database
    ) async throws {
        let moderatorID = try moderator.requireID()
        guard let application = try await latestApplication(of: moderatorID, on: db),
              application.applicationStatus == .probation else { return }
        let check = ModeratorCheck()
        check.applicationID = try application.requireID()
        check.moderatorID = moderatorID
        check.kind = kind.rawValue
        check.subjectID = subjectID
        check.placeName = placeName
        check.text = text
        check.sourceURL = sourceURL
        check.approved = approved
        check.note = note
        try await check.create(on: db)
    }

    /// Takes back an approval the owner marked wrong. Rejections stay: the image is gone, and a rejected detail is final.
    static func undoApproval(_ check: ModeratorCheck, on db: Database) async throws {
        switch ModeratorCheck.Kind(rawValue: check.kind) {
        case .photo:
            guard let photo = try await SightPhoto.find(check.subjectID, on: db),
                  photo.status == PhotoStatus.approved.rawValue else { return }
            photo.status = PhotoStatus.inReview.rawValue
            try await photo.save(on: db)
        case .detail:
            guard let detail = try await CommunityDetail.find(check.subjectID, on: db) else { return }
            // Without this the wrong approval would still count toward the number a detail needs.
            try await DetailVerification.query(on: db)
                .filter(\.$detailID == check.subjectID)
                .filter(\.$moderatorID == check.moderatorID)
                .delete()
            if detail.detailStatus == .approved {
                detail.status = DetailStatus.paused.rawValue
                // At the report limit, so a later report can't switch it back to approved.
                detail.reportCount = max(detail.reportCount, CommunityRules.reportsToPause)
                try await detail.save(on: db)
            }
        case nil:
            return
        }
    }

    /// Keeps applications in step when an admin changes a role directly.
    static func roleChanged(of user: User, on db: Database) async throws {
        guard let application = try await latestApplication(of: user.requireID(), on: db) else { return }
        let status = application.applicationStatus
        if user.userRole < .moderator, status == .probation || status == .confirmed {
            application.close(as: .removed)
        } else if user.userRole >= .moderator, status == .pending || (status == .probation && user.userRole > .moderator) {
            application.status = ModeratorApplicationStatus.confirmed.rawValue
            application.pendingUserID = nil
        } else {
            return
        }
        try await application.save(on: db)
    }
}

// MARK: - Routes

/// Applying to be a moderator, and the owner's side: decisions, probation and audits.
struct RoadTripModeratorController: RouteCollection {
    struct QuestionDTO: Content { let text: String; let options: [String] }

    struct QuizDTO: Content {
        let version: Int
        let passMark: Int
        let questions: [QuestionDTO]
        let passed: Bool
        let lastScore: Int?
        /// Set after a failed attempt, until the next one is allowed.
        let retryAt: Date?
    }

    struct QuizRequest: Content { let version: Int; let answers: [Int] }
    struct QuizResultDTO: Content { let score: Int; let passed: Bool; let retryAt: Date? }

    struct ApplicationDTO: Content {
        let id: UUID
        let status: String
        let note: String?
        let quizScore: Int
        let homeAreaName: String
        let motivation: String
        let submittedAt: Date?
        let probationEndsAt: Date?

        init(_ application: ModeratorApplication) throws {
            id = try application.requireID()
            status = application.status
            note = application.note
            quizScore = application.quizScore
            homeAreaName = application.homeAreaName
            motivation = application.motivation
            submittedAt = application.createdAt
            probationEndsAt = application.probationEndsAt
        }
    }

    struct ProgramDTO: Content {
        let isModerator: Bool
        let canStepDown: Bool
        let canApply: Bool
        /// Set while a decline or removal blocks a new application.
        let reapplyAt: Date?
        let foundingPeriod: Bool
        let requirements: [ModeratorRequirement]
        let guidelines: [String]
        let quiz: QuizDTO
        let application: ApplicationDTO?
    }

    struct ApplyRequest: Content {
        let motivation: String
        let homeAreaName: String
        let homeLatitude: Double
        let homeLongitude: Double
        let connections: String?
    }

    /// One application as the owner sees it.
    struct ReviewDTO: Content {
        let application: ApplicationDTO
        let name: String
        let connections: String?
        let level: String
        let requirements: [ModeratorRequirement]
        let checksRight: Int
        let checksWrong: Int
        let checksWaiting: Int
        let canConfirm: Bool
    }

    struct DecisionRequest: Content { let approved: Bool; let note: String? }
    struct ProbationRequest: Content { let action: String; let note: String? }

    struct AuditDTO: Content {
        let id: UUID
        let moderatorName: String
        let kind: String
        let subjectID: UUID
        let placeName: String
        let text: String?
        let sourceURL: String?
        let approved: Bool
        let note: String?
        let checkedAt: Date?
    }

    struct AuditRequest: Content { let correct: Bool; let note: String? }

    func boot(routes: RoutesBuilder) throws {
        let group = routes.grouped("roadtrip", "v1", "moderators").grouped(UserTokenAuthenticator())
        let authed = group.grouped(User.guardMiddleware())
        authed.get("program", use: program)
        authed.post("quiz", use: takeQuiz)
        authed.post("applications", use: apply)
        authed.post("step-down", use: stepDown)

        let admin = group.grouped(AdminMiddleware())
        admin.get("applications", use: applications)
        admin.post("applications", ":applicationID", "decision", use: decide)
        admin.post("applications", ":applicationID", "probation", use: updateProbation)
        admin.get("audits", use: audits)
        admin.post("audits", ":checkID", use: audit)
    }

    // MARK: Applying

    @Sendable
    func program(req: Request) async throws -> ProgramDTO {
        let user = try req.requireUser()
        let userID = try user.requireID()
        let founding = req.application.moderatorFoundingPeriod
        let record = try await ModeratorProgram.record(for: user, on: req.db)
        let requirements = ModeratorRules.requirements(record, foundingPeriod: founding)
        let application = try await ModeratorProgram.latestApplication(of: userID, on: req.db)
        let reapplyAt = ModeratorProgram.reapplyDate(after: application)
        let last = try await lastAttempt(of: userID, on: req.db)
        let isModerator = user.userRole >= .moderator
        return ProgramDTO(
            isModerator: isModerator,
            canStepDown: isModerator && user.userRole != .admin,
            canApply: !isModerator && application?.applicationStatus != .pending && reapplyAt == nil && requirements.allSatisfy(\.met),
            reapplyAt: reapplyAt,
            foundingPeriod: founding,
            requirements: requirements,
            guidelines: ModeratorRules.guidelines,
            quiz: QuizDTO(
                version: ModeratorQuiz.version, passMark: ModeratorQuiz.passMark,
                questions: ModeratorQuiz.questions.map { QuestionDTO(text: $0.text, options: $0.options) },
                passed: record.passedQuiz, lastScore: last?.score,
                retryAt: record.passedQuiz ? nil : retryDate(after: last)
            ),
            application: try application.map(ApplicationDTO.init)
        )
    }

    @Sendable
    func takeQuiz(req: Request) async throws -> QuizResultDTO {
        let userID = try req.requireUser().requireID()
        let body = try req.content.decode(QuizRequest.self)
        guard body.version == ModeratorQuiz.version else {
            throw Abort(.conflict, reason: "The quiz has changed. Open it again to see the new questions.")
        }
        guard let score = ModeratorQuiz.score(body.answers) else {
            throw Abort(.badRequest, reason: "Answer every question.")
        }
        guard try await ModeratorProgram.passedAttempt(of: userID, on: req.db) == nil else {
            throw Abort(.conflict, reason: "You've already passed the quiz.")
        }
        let last = try await lastAttempt(of: userID, on: req.db)
        guard retryDate(after: last) == nil else {
            throw Abort(.tooManyRequests, reason: "You can try the quiz again 24 hours after your last attempt.")
        }
        let attempt = ModeratorQuizAttempt()
        attempt.userID = userID
        attempt.number = (last?.number ?? 0) + 1
        attempt.quizVersion = ModeratorQuiz.version
        attempt.score = score
        do {
            try await attempt.create(on: req.db)
        } catch let error as any DatabaseError where error.isConstraintFailure {
            throw Abort(.conflict, reason: "That attempt was already sent.")
        }
        return QuizResultDTO(score: score, passed: attempt.passed, retryAt: attempt.passed ? nil : retryDate(after: attempt))
    }

    @Sendable
    func apply(req: Request) async throws -> ApplicationDTO {
        let user = try req.requireUser()
        let userID = try user.requireID()
        guard user.userRole < .moderator else { throw Abort(.conflict, reason: "You're already a moderator.") }

        let latest = try await ModeratorProgram.latestApplication(of: userID, on: req.db)
        guard latest?.applicationStatus != .pending else {
            throw Abort(.conflict, reason: "Your application is already waiting for a decision.")
        }
        guard ModeratorProgram.reapplyDate(after: latest) == nil else {
            throw Abort(.forbidden, reason: "You can apply again \(ModeratorRules.reapplyAfterDays) days after the last decision.")
        }
        let record = try await ModeratorProgram.record(for: user, on: req.db)
        let missing = ModeratorRules.requirements(record, foundingPeriod: req.application.moderatorFoundingPeriod).filter { !$0.met }
        guard missing.isEmpty else {
            throw Abort(.forbidden, reason: "Still needed: " + missing.map(\.label).joined(separator: ", ") + ".")
        }

        let body = try req.content.decode(ApplyRequest.self)
        let motivation = body.motivation.trimmingCharacters(in: .whitespacesAndNewlines)
        let area = body.homeAreaName.trimmingCharacters(in: .whitespacesAndNewlines)
        let connections = (body.connections ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        guard ModeratorRules.motivationLength.contains(motivation.count) else {
            throw Abort(.badRequest, reason: "Tell us why in 20–1,000 characters.")
        }
        guard (1...80).contains(area.count), (-90...90).contains(body.homeLatitude), (-180...180).contains(body.homeLongitude) else {
            throw Abort(.badRequest, reason: "Choose your home area.")
        }
        guard connections.count <= ModeratorRules.maximumConnectionsLength else {
            throw Abort(.badRequest, reason: "Keep your connections under \(ModeratorRules.maximumConnectionsLength) characters.")
        }

        let application = ModeratorApplication()
        application.userID = userID
        application.pendingUserID = userID
        application.status = ModeratorApplicationStatus.pending.rawValue
        application.motivation = motivation
        application.homeAreaName = area
        application.connections = connections.isEmpty ? nil : connections
        application.quizScore = try await ModeratorProgram.passedAttempt(of: userID, on: req.db)?.score ?? 0
        // About 1 km: enough to sort the queues by distance, without storing where someone lives.
        user.homeLatitude = (body.homeLatitude * 100).rounded() / 100
        user.homeLongitude = (body.homeLongitude * 100).rounded() / 100
        do {
            try await req.db.transaction { db in
                try await application.create(on: db)
                try await user.save(on: db)
            }
        } catch let error as any DatabaseError where error.isConstraintFailure {
            throw Abort(.conflict, reason: "Your application is already waiting for a decision.")
        }
        return try ApplicationDTO(application)
    }

    @Sendable
    func stepDown(req: Request) async throws -> HTTPStatus {
        let user = try req.requireRole(.moderator)
        guard user.userRole != .admin else {
            throw Abort(.forbidden, reason: "Admins can't step down here. Change the role with the admin command.")
        }
        let application = try await ModeratorProgram.latestApplication(of: user.requireID(), on: req.db)
        user.role = UserRole.member.rawValue
        application?.close(as: .steppedDown)
        try await req.db.transaction { db in
            try await user.save(on: db)
            try await application?.save(on: db)
        }
        return .noContent
    }

    // MARK: Owner

    /// Applications waiting for a decision and moderators on probation, oldest first.
    @Sendable
    func applications(req: Request) async throws -> [ReviewDTO] {
        let open = try await ModeratorApplication.query(on: req.db)
            .filter(\.$status ~~ [ModeratorApplicationStatus.pending.rawValue, ModeratorApplicationStatus.probation.rawValue])
            .sort(\.$createdAt, .ascending)
            .limit(100)
            .all()
        var result: [ReviewDTO] = []
        for application in open {
            guard let user = try await User.find(application.userID, on: req.db) else { continue }
            let checks = try await ModeratorCheck.query(on: req.db)
                .filter(\.$applicationID == application.requireID())
                .all()
            let record = try await ModeratorProgram.record(for: user, on: req.db)
            result.append(ReviewDTO(
                application: try ApplicationDTO(application),
                name: user.displayName,
                connections: application.connections,
                level: XPLevel.level(forXP: user.xp).rawValue,
                // The owner sees the full bar even in the founding period, to judge how much history there is.
                requirements: ModeratorRules.requirements(record, foundingPeriod: false),
                checksRight: checks.filter { $0.correct == true }.count,
                checksWrong: checks.filter { $0.correct == false }.count,
                checksWaiting: checks.filter { $0.correct == nil }.count,
                canConfirm: probationIsOver(application)
            ))
        }
        return result
    }

    @Sendable
    func decide(req: Request) async throws -> ApplicationDTO {
        let application = try await findApplication(req)
        guard application.applicationStatus == .pending else {
            throw Abort(.conflict, reason: "This application was already decided.")
        }
        let body = try req.content.decode(DecisionRequest.self)
        application.note = clean(body.note)
        if body.approved {
            guard let user = try await User.find(application.userID, on: req.db) else { throw Abort(.notFound) }
            application.status = ModeratorApplicationStatus.probation.rawValue
            application.pendingUserID = nil
            application.probationEndsAt = Date().addingTimeInterval(Double(ModeratorRules.probationDays) * 86_400)
            user.role = UserRole.moderator.rawValue
            try await req.db.transaction { db in
                try await application.save(on: db)
                try await user.save(on: db)
            }
        } else {
            application.close(as: .declined)
            try await application.save(on: req.db)
        }
        return try ApplicationDTO(application)
    }

    @Sendable
    func updateProbation(req: Request) async throws -> ApplicationDTO {
        let application = try await findApplication(req)
        guard application.applicationStatus == .probation,
              let user = try await User.find(application.userID, on: req.db) else {
            throw Abort(.conflict, reason: "This person is not on probation.")
        }
        let body = try req.content.decode(ProbationRequest.self)
        switch body.action {
        case "confirm":
            guard probationIsOver(application) else {
                throw Abort(.conflict, reason: "Probation isn't over yet.")
            }
            application.status = ModeratorApplicationStatus.confirmed.rawValue
        case "extend":
            let from = max(application.probationEndsAt ?? Date(), Date())
            application.probationEndsAt = from.addingTimeInterval(Double(ModeratorRules.probationDays) * 86_400)
        case "remove":
            application.close(as: .removed)
            user.role = UserRole.member.rawValue
        default:
            throw Abort(.badRequest, reason: "Unknown action.")
        }
        application.note = clean(body.note)
        try await req.db.transaction { db in
            try await application.save(on: db)
            try await user.save(on: db)
            if body.action == "confirm" {
                try await XPLedger.award(
                    .moderatorAuditPassed, to: application.userID, app: roadTripApp, referenceID: application.id, on: db
                )
            }
        }
        return try ApplicationDTO(application)
    }

    /// Checks nobody has marked yet, oldest first.
    @Sendable
    func audits(req: Request) async throws -> [AuditDTO] {
        let checks = try await ModeratorCheck.query(on: req.db)
            .filter(\.$correct == nil)
            .sort(\.$createdAt, .ascending)
            .limit(50)
            .all()
        let moderators = checks.isEmpty ? [] : try await User.query(on: req.db)
            .filter(\.$id ~~ Set(checks.map(\.moderatorID)))
            .all()
        let names = Dictionary(uniqueKeysWithValues: moderators.compactMap { user in user.id.map { ($0, user.displayName) } })
        return try checks.map { check in
            AuditDTO(
                id: try check.requireID(), moderatorName: names[check.moderatorID] ?? "", kind: check.kind,
                subjectID: check.subjectID, placeName: check.placeName, text: check.text, sourceURL: check.sourceURL,
                approved: check.approved, note: check.note, checkedAt: check.createdAt
            )
        }
    }

    @Sendable
    func audit(req: Request) async throws -> HTTPStatus {
        guard let id = req.parameters.get("checkID", as: UUID.self),
              let check = try await ModeratorCheck.find(id, on: req.db) else { throw Abort(.notFound) }
        guard check.correct == nil else { throw Abort(.conflict, reason: "This check was already marked.") }
        let body = try req.content.decode(AuditRequest.self)
        check.correct = body.correct
        check.auditNote = clean(body.note)
        try await req.db.transaction { db in
            try await check.save(on: db)
            if !body.correct, check.approved { try await ModeratorProgram.undoApproval(check, on: db) }
        }
        return .noContent
    }

    // MARK: Helpers

    private func findApplication(_ req: Request) async throws -> ModeratorApplication {
        guard let id = req.parameters.get("applicationID", as: UUID.self),
              let application = try await ModeratorApplication.find(id, on: req.db) else { throw Abort(.notFound) }
        return application
    }

    private func lastAttempt(of userID: UUID, on db: Database) async throws -> ModeratorQuizAttempt? {
        try await ModeratorQuizAttempt.query(on: db)
            .filter(\.$userID == userID)
            .sort(\.$number, .descending)
            .first()
    }

    private func retryDate(after attempt: ModeratorQuizAttempt?) -> Date? {
        // A new quiz version can be taken straight away.
        guard let attempt, attempt.quizVersion == ModeratorQuiz.version, let taken = attempt.createdAt else { return nil }
        let date = taken.addingTimeInterval(ModeratorQuiz.retryAfter)
        return date > Date() ? date : nil
    }

    private func probationIsOver(_ application: ModeratorApplication) -> Bool {
        guard application.applicationStatus == .probation, let end = application.probationEndsAt else { return false }
        return end <= Date()
    }

    private func clean(_ note: String?) -> String? {
        let text = (note ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        return text.isEmpty ? nil : String(text.prefix(ModeratorRules.maximumNoteLength))
    }
}
