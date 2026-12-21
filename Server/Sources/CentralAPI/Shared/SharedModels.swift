import CentralCore
import Fluent
import Vapor

/// A person using any of the prototype apps. One account works across all of them.
final class User: Model, @unchecked Sendable {
    static let schema = "users"

    @ID(key: .id) var id: UUID?
    @Field(key: "display_name") var displayName: String
    @Field(key: "role") var role: String
    /// SHA-256 of the bearer token. The token itself is only shown once, at registration.
    @Field(key: "token_hash") var tokenHash: String
    @Field(key: "xp") var xp: Int
    @OptionalField(key: "home_latitude") var homeLatitude: Double?
    @OptionalField(key: "home_longitude") var homeLongitude: Double?
    @Field(key: "strikes") var strikes: Int
    @Timestamp(key: "created_at", on: .create) var createdAt: Date?

    init() {}

    init(id: UUID? = nil, displayName: String, role: UserRole = .member, tokenHash: String) {
        self.id = id
        self.displayName = displayName
        self.role = role.rawValue
        self.tokenHash = tokenHash
        self.xp = 0
        self.strikes = 0
    }

    var userRole: UserRole { UserRole(rawValue: role) ?? .member }

    var accountAgeDays: Int {
        guard let createdAt else { return 0 }
        return Int(Date().timeIntervalSince(createdAt) / 86_400)
    }
}

extension User: Authenticatable {}

/// Ledger of every XP change, so totals can be audited and reversed.
final class XPEvent: Model, @unchecked Sendable {
    static let schema = "xp_events"

    @ID(key: .id) var id: UUID?
    @Field(key: "user_id") var userID: UUID
    @Field(key: "app") var app: String
    @Field(key: "action") var action: String
    @Field(key: "points") var points: Int
    @OptionalField(key: "reference_id") var referenceID: UUID?
    @Timestamp(key: "created_at", on: .create) var createdAt: Date?

    init() {}

    init(userID: UUID, app: String, action: XPAction, points: Int, referenceID: UUID?) {
        self.userID = userID
        self.app = app
        self.action = action.rawValue
        self.points = points
        self.referenceID = referenceID
    }
}

/// One paid AI call, for the daily cost cap and cost reporting.
final class AICall: Model, @unchecked Sendable {
    static let schema = "ai_calls"

    @ID(key: .id) var id: UUID?
    @Field(key: "app") var app: String
    @Field(key: "purpose") var purpose: String
    @Field(key: "model") var model: String
    @Field(key: "input_tokens") var inputTokens: Int
    @Field(key: "output_tokens") var outputTokens: Int
    @Field(key: "succeeded") var succeeded: Bool
    @Timestamp(key: "created_at", on: .create) var createdAt: Date?

    init() {}

    init(app: String, purpose: String, model: String, inputTokens: Int, outputTokens: Int, succeeded: Bool) {
        self.app = app
        self.purpose = purpose
        self.model = model
        self.inputTokens = inputTokens
        self.outputTokens = outputTokens
        self.succeeded = succeeded
    }
}

struct CreateSharedTables: AsyncMigration {
    func prepare(on database: Database) async throws {
        try await database.schema(User.schema)
            .id()
            .field("display_name", .string, .required)
            .field("role", .string, .required)
            .field("token_hash", .string, .required)
            .field("xp", .int, .required)
            .field("home_latitude", .double)
            .field("home_longitude", .double)
            .field("strikes", .int, .required)
            .field("created_at", .datetime)
            .unique(on: "token_hash")
            .create()

        try await database.schema(XPEvent.schema)
            .id()
            .field("user_id", .uuid, .required, .references(User.schema, "id", onDelete: .cascade))
            .field("app", .string, .required)
            .field("action", .string, .required)
            .field("points", .int, .required)
            .field("reference_id", .uuid)
            .field("created_at", .datetime)
            .create()

        try await database.schema(AICall.schema)
            .id()
            .field("app", .string, .required)
            .field("purpose", .string, .required)
            .field("model", .string, .required)
            .field("input_tokens", .int, .required)
            .field("output_tokens", .int, .required)
            .field("succeeded", .bool, .required)
            .field("created_at", .datetime)
            .create()
    }

    func revert(on database: Database) async throws {
        try await database.schema(AICall.schema).delete()
        try await database.schema(XPEvent.schema).delete()
        try await database.schema(User.schema).delete()
    }
}

// MARK: - XP

enum XPLedger {
    /// Awards XP, respecting the action's daily cap. Returns the points actually awarded.
    @discardableResult
    static func award(
        _ action: XPAction,
        to userID: UUID,
        app: String,
        points: Int? = nil,
        referenceID: UUID? = nil,
        on db: Database
    ) async throws -> Int {
        var amount = points ?? action.points
        guard amount != 0 else { return 0 }

        if let cap = action.dailyCap, amount > 0 {
            let startOfDay = Calendar(identifier: .gregorian).startOfDay(for: Date())
            let today = try await XPEvent.query(on: db)
                .filter(\.$userID == userID)
                .filter(\.$action == action.rawValue)
                .filter(\.$createdAt >= startOfDay)
                .all()
                .reduce(0) { $0 + $1.points }
            amount = min(amount, max(cap - today, 0))
            guard amount > 0 else { return 0 }
        }

        try await XPEvent(userID: userID, app: app, action: action, points: amount, referenceID: referenceID).create(on: db)
        if let user = try await User.find(userID, on: db) {
            user.xp += amount
            try await user.save(on: db)
        }
        return amount
    }
}

// MARK: - Auth

enum TokenHasher {
    static func hash(_ token: String) -> String {
        SHA256.hash(data: Data(token.utf8)).map { String(format: "%02x", $0) }.joined()
    }

    /// A random, URL-safe 43-character token.
    static func newToken() -> String {
        Data([UInt8].random(count: 32)).base64EncodedString()
            .replacingOccurrences(of: "+", with: "-")
            .replacingOccurrences(of: "/", with: "_")
            .replacingOccurrences(of: "=", with: "")
    }
}

struct UserTokenAuthenticator: AsyncBearerAuthenticator {
    func authenticate(bearer: BearerAuthorization, for request: Request) async throws {
        let hash = TokenHasher.hash(bearer.token)
        if let user = try await User.query(on: request.db).filter(\.$tokenHash == hash).first() {
            request.auth.login(user)
        }
    }
}

/// Requires the `X-Admin-Key` header to match `ADMIN_API_KEY`, or a signed-in admin.
struct AdminMiddleware: AsyncMiddleware {
    func respond(to request: Request, chainingTo next: AsyncResponder) async throws -> Response {
        if let expected = Environment.get("ADMIN_API_KEY"), !expected.isEmpty,
           request.headers.first(name: "X-Admin-Key") == expected {
            return try await next.respond(to: request)
        }
        if let user = request.auth.get(User.self), user.userRole == .admin {
            return try await next.respond(to: request)
        }
        throw Abort(.forbidden, reason: "Admin access required.")
    }
}

extension Request {
    func requireUser() throws -> User { try auth.require(User.self) }

    func requireRole(_ role: UserRole) throws -> User {
        let user = try requireUser()
        guard user.userRole >= role else { throw Abort(.forbidden, reason: "Requires the \(role.rawValue) role.") }
        return user
    }
}
