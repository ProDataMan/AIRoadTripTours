import CentralCore
import Fluent
import Vapor

struct UserDTO: Content {
    let id: UUID
    let displayName: String
    let role: String
    let xp: Int
    let level: String
    let homeLatitude: Double?
    let homeLongitude: Double?

    init(_ user: User) throws {
        id = try user.requireID()
        displayName = user.displayName
        role = user.role
        xp = user.xp
        level = XPLevel.level(forXP: user.xp).rawValue
        homeLatitude = user.homeLatitude
        homeLongitude = user.homeLongitude
    }
}

struct AccountController: RouteCollection {
    struct RegisterRequest: Content {
        let displayName: String
    }

    struct RegisterResponse: Content {
        let user: UserDTO
        /// Bearer token. Shown once; store it in the Keychain.
        let token: String
    }

    struct UpdateMeRequest: Content {
        let displayName: String?
        let homeLatitude: Double?
        let homeLongitude: Double?
    }

    struct XPEventDTO: Content {
        let action: String
        let app: String
        let points: Int
        let referenceID: UUID?
        let createdAt: Date?
    }

    func boot(routes: RoutesBuilder) throws {
        let v1 = routes.grouped("v1")
        v1.post("users", use: register)

        let authed = v1.grouped(UserTokenAuthenticator(), User.guardMiddleware())
        authed.get("me", use: me)
        authed.patch("me", use: updateMe)
        authed.get("me", "xp", use: xpHistory)
    }

    @Sendable
    func register(req: Request) async throws -> RegisterResponse {
        if let key = Environment.get("REGISTRATION_KEY"), !key.isEmpty,
           req.headers.first(name: "X-Registration-Key") != key {
            throw Abort(.forbidden, reason: "A registration key is required.")
        }
        let body = try req.content.decode(RegisterRequest.self)
        let name = body.displayName.trimmingCharacters(in: .whitespacesAndNewlines)
        guard (1...40).contains(name.count) else {
            throw Abort(.badRequest, reason: "Display name must be 1–40 characters.")
        }
        let token = TokenHasher.newToken()
        let user = User(displayName: name, tokenHash: TokenHasher.hash(token))
        try await user.create(on: req.db)
        return RegisterResponse(user: try UserDTO(user), token: token)
    }

    @Sendable
    func me(req: Request) async throws -> UserDTO {
        try UserDTO(try req.requireUser())
    }

    @Sendable
    func updateMe(req: Request) async throws -> UserDTO {
        let user = try req.requireUser()
        let body = try req.content.decode(UpdateMeRequest.self)
        if let name = body.displayName?.trimmingCharacters(in: .whitespacesAndNewlines), (1...40).contains(name.count) {
            user.displayName = name
        }
        if let lat = body.homeLatitude, let lon = body.homeLongitude {
            user.homeLatitude = lat
            user.homeLongitude = lon
        }
        try await user.save(on: req.db)
        return try UserDTO(user)
    }

    @Sendable
    func xpHistory(req: Request) async throws -> [XPEventDTO] {
        let user = try req.requireUser()
        return try await XPEvent.query(on: req.db)
            .filter(\.$userID == user.requireID())
            .sort(\.$createdAt, .descending)
            .limit(100)
            .all()
            .map { XPEventDTO(action: $0.action, app: $0.app, points: $0.points, referenceID: $0.referenceID, createdAt: $0.createdAt) }
    }
}

struct AdminController: RouteCollection {
    struct RoleRequest: Content {
        let role: String
    }

    struct Stats: Content {
        let users: Int
        let stories: Int
        let detailsByStatus: [String: Int]
        let aiCallsToday: Int
        let aiCallsLast30Days: Int
    }

    func boot(routes: RoutesBuilder) throws {
        let admin = routes.grouped("v1", "admin")
            .grouped(UserTokenAuthenticator())
            .grouped(AdminMiddleware())
        admin.get("stats", use: stats)
        admin.get("users", use: users)
        admin.post("users", ":userID", "role", use: setRole)
    }

    @Sendable
    func stats(req: Request) async throws -> Stats {
        var byStatus: [String: Int] = [:]
        for status in DetailStatus.allCases {
            byStatus[status.rawValue] = try await CommunityDetail.query(on: req.db).filter(\.$status == status.rawValue).count()
        }
        let startOfDay = Calendar(identifier: .gregorian).startOfDay(for: Date())
        return Stats(
            users: try await User.query(on: req.db).count(),
            stories: try await Story.query(on: req.db).count(),
            detailsByStatus: byStatus,
            aiCallsToday: try await AICall.query(on: req.db).filter(\.$createdAt >= startOfDay).count(),
            aiCallsLast30Days: try await AICall.query(on: req.db).filter(\.$createdAt >= Date().addingTimeInterval(-30 * 86_400)).count()
        )
    }

    @Sendable
    func users(req: Request) async throws -> [UserDTO] {
        try await User.query(on: req.db).sort(\.$xp, .descending).limit(200).all().map { try UserDTO($0) }
    }

    @Sendable
    func setRole(req: Request) async throws -> UserDTO {
        guard let id = req.parameters.get("userID", as: UUID.self),
              let user = try await User.find(id, on: req.db) else { throw Abort(.notFound) }
        let body = try req.content.decode(RoleRequest.self)
        guard let role = UserRole(rawValue: body.role) else { throw Abort(.badRequest, reason: "Unknown role.") }
        user.role = role.rawValue
        try await req.db.transaction { db in
            try await user.save(on: db)
            try await ModeratorProgram.roleChanged(of: user, on: db)
        }
        return try UserDTO(user)
    }
}
