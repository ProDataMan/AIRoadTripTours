import Fluent
import FluentPostgresDriver
import FluentSQLiteDriver
import NIOSSL
import PostgresKit
import Vapor

/// Configuration, all from environment variables (see Server/README.md):
///
/// - `DB_HOST`, `DB_PORT`, `DB_USER`, `DB_PASSWORD`, `DB_NAME`, `DB_TLS` (`require` by default, or `disable`).
///   Without `DB_HOST` the service uses SQLite (`SQLITE_PATH`, default `central.sqlite`), or in-memory SQLite in tests.
/// - `ADMIN_API_KEY`: enables the admin endpoints.
/// - `REGISTRATION_KEY`: when set, creating an account needs this key (keeps strangers out of a prototype).
/// - `XAI_API_KEY`, `XAI_MODEL` (default `grok-4`), `AI_DAILY_LIMIT` (default 100): server-side story writing.
/// - `PHOTO_CONTAINER_SAS_URL` (private Azure Blob container) or `PHOTO_DIR` (local folder): sight photos.
///   In production, uploads are off until one is set. In development they go to `photos/`.
/// - `MODERATOR_FOUNDING_PERIOD`: `false` switches moderator applications to the full bar (see `ModeratorRules`).
/// - `AUTO_MIGRATE`: `false` to skip migrations at startup.
public func configure(_ app: Application) async throws {
    if let host = Environment.get("DB_HOST") {
        let tls: PostgresConnection.Configuration.TLS
        if Environment.get("DB_TLS") == "disable" {
            tls = .disable
        } else {
            tls = .require(try NIOSSLContext(configuration: .makeClientConfiguration()))
        }
        let configuration = SQLPostgresConfiguration(
            hostname: host,
            port: Environment.get("DB_PORT").flatMap(Int.init) ?? 5432,
            username: Environment.get("DB_USER") ?? "central_api",
            password: Environment.get("DB_PASSWORD") ?? "",
            database: Environment.get("DB_NAME") ?? "prototypes",
            tls: tls
        )
        // The Postgres server is shared with other apps (Burstable B1ms allows ~50 connections), so stay small.
        app.databases.use(
            .postgres(configuration: configuration, maxConnectionsPerEventLoop: 1, connectionPoolTimeout: .seconds(20)),
            as: .psql
        )
    } else if app.environment == .testing {
        app.databases.use(.sqlite(.memory), as: .sqlite)
    } else {
        app.databases.use(.sqlite(.file(Environment.get("SQLITE_PATH") ?? "central.sqlite")), as: .sqlite)
    }

    app.migrations.add(CreateSharedTables())
    app.migrations.add(CreateRoadTripTables())
    app.migrations.add(CreateRoadTripPhotos())
    app.migrations.add(CreateRoadTripModerators())

    if Environment.get("AUTO_MIGRATE") != "false" {
        try await app.autoMigrate()
    }

    app.middleware.use(FileMiddleware(publicDirectory: app.directory.publicDirectory, defaultFile: "index.html"))
    app.routes.defaultMaxBodySize = "256kb"

    try app.configurePhotoStore()
    try routes(app)
}

func routes(_ app: Application) throws {
    app.get("health") { _ in ["status": "ok"] }

    try app.register(collection: AccountController())
    try app.register(collection: AdminController())
    try app.register(collection: RoadTripStoryController())
    try app.register(collection: RoadTripCommunityController())
    try app.register(collection: RoadTripPhotoController())
    try app.register(collection: RoadTripModeratorController())
}
