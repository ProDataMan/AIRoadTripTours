import CentralCore
import Fluent
import Vapor

final class SightPhoto: Model, @unchecked Sendable {
    static let schema = "roadtrip_photos"

    @ID(key: .id) var id: UUID?
    @Field(key: "normalized_name") var normalizedName: String
    @Field(key: "place_name") var placeName: String
    @Field(key: "latitude") var latitude: Double
    @Field(key: "longitude") var longitude: Double
    @Field(key: "author_id") var authorID: UUID
    @Field(key: "author_name") var authorName: String
    @Field(key: "status") var status: String
    @Field(key: "sha256") var sha256: String
    @Field(key: "byte_count") var byteCount: Int
    @Field(key: "width") var width: Int
    @Field(key: "height") var height: Int
    @OptionalField(key: "caption") var caption: String?
    /// The upload terms this photo was shared under (`PhotoRules.licenseVersion`).
    @Field(key: "license_version") var licenseVersion: Int
    // For later 3-D reconstruction. Never returned by the API.
    @OptionalField(key: "captured_latitude") var capturedLatitude: Double?
    @OptionalField(key: "captured_longitude") var capturedLongitude: Double?
    @OptionalField(key: "heading") var heading: Double?
    @OptionalField(key: "taken_at") var takenAt: Date?
    @OptionalField(key: "setting") var setting: String?
    @OptionalField(key: "device") var device: String?
    @OptionalField(key: "moderator_id") var moderatorID: UUID?
    @OptionalField(key: "moderator_note") var moderatorNote: String?
    @Timestamp(key: "created_at", on: .create) var createdAt: Date?

    init() {}

    func storageKey() throws -> String { "\(try requireID().uuidString.lowercased()).jpg" }
}

final class PhotoReport: Model, @unchecked Sendable {
    static let schema = "roadtrip_photo_reports"

    @ID(key: .id) var id: UUID?
    @Field(key: "photo_id") var photoID: UUID
    @Field(key: "user_id") var userID: UUID
    @OptionalField(key: "reason") var reason: String?
    @Timestamp(key: "created_at", on: .create) var createdAt: Date?

    init() {}
}

struct CreateRoadTripPhotos: AsyncMigration {
    func prepare(on database: Database) async throws {
        try await database.schema(SightPhoto.schema)
            .id()
            .field("normalized_name", .string, .required)
            .field("place_name", .string, .required)
            .field("latitude", .double, .required)
            .field("longitude", .double, .required)
            .field("author_id", .uuid, .required, .references(User.schema, "id", onDelete: .cascade))
            .field("author_name", .string, .required)
            .field("status", .string, .required)
            .field("sha256", .string, .required)
            .field("byte_count", .int, .required)
            .field("width", .int, .required)
            .field("height", .int, .required)
            .field("caption", .string)
            .field("license_version", .int, .required)
            .field("captured_latitude", .double)
            .field("captured_longitude", .double)
            .field("heading", .double)
            .field("taken_at", .datetime)
            .field("setting", .string)
            .field("device", .string)
            .field("moderator_id", .uuid)
            .field("moderator_note", .string)
            .field("created_at", .datetime)
            .create()

        try await database.schema(PhotoReport.schema)
            .id()
            .field("photo_id", .uuid, .required, .references(SightPhoto.schema, "id", onDelete: .cascade))
            .field("user_id", .uuid, .required, .references(User.schema, "id", onDelete: .cascade))
            .field("reason", .string)
            .field("created_at", .datetime)
            .unique(on: "photo_id", "user_id")
            .create()
    }

    func revert(on database: Database) async throws {
        try await database.schema(PhotoReport.schema).delete()
        try await database.schema(SightPhoto.schema).delete()
    }
}

struct PhotoDTO: Content {
    let id: UUID
    let placeName: String
    let caption: String?
    let contributorName: String
    let status: String
    let width: Int
    let height: Int
    let moderatorNote: String?
    let createdAt: Date?
    /// Whether the person asking uploaded it, and so can remove it.
    let isMine: Bool

    init(_ photo: SightPhoto, viewerID: UUID) throws {
        id = try photo.requireID()
        placeName = photo.placeName
        caption = photo.caption
        contributorName = photo.authorName
        status = photo.status
        width = photo.width
        height = photo.height
        // The note is for the author; nobody else needs to read it.
        moderatorNote = photo.authorID == viewerID ? photo.moderatorNote : nil
        createdAt = photo.createdAt
        isMine = photo.authorID == viewerID
    }
}

/// What a moderator needs to decide on a photo.
struct PhotoReviewDTO: Content {
    let photo: PhotoDTO
    /// Where the place is, not where the photo was taken: the capture location stays private.
    let latitude: Double
    let longitude: Double
    /// How many people reported it since it was last approved. Zero for a new upload.
    let reportCount: Int
    let reportReasons: [String]
}

/// Photos of sights: upload, moderator check, gallery. Images are private until a moderator approves them.
struct RoadTripPhotoController: RouteCollection {
    /// Query parameters of an upload. The body is the JPEG itself.
    struct UploadQuery: Content {
        let placeName: String
        let lat: Double
        let lon: Double
        let licenseVersion: Int
        var caption: String?
        var capturedLat: Double?
        var capturedLon: Double?
        var heading: Double?
        /// Seconds since 1970.
        var takenAt: Double?
        var setting: PhotoSetting?
        var device: String?
    }

    struct ModerateRequest: Content {
        let approved: Bool
        let note: String?
    }

    struct ReportRequest: Content {
        let reason: String?
    }

    func boot(routes: RoutesBuilder) throws {
        let photos = routes.grouped("roadtrip", "v1", "photos")
            .grouped(UserTokenAuthenticator(), User.guardMiddleware())
        photos.on(.POST, body: .collect(maxSize: ByteCount(value: PhotoRules.maximumBytes)), use: upload)
        photos.get("for-place", use: forPlace)
        photos.get("mine", use: mine)
        photos.get("moderation-queue", use: moderationQueue)
        photos.get(":photoID", "image", use: image)
        photos.post(":photoID", "moderate", use: moderate)
        photos.post(":photoID", "report", use: report)
        photos.delete(":photoID", use: remove)
    }

    // MARK: - Upload

    @Sendable
    func upload(req: Request) async throws -> PhotoDTO {
        let store = try requireStore(req)
        let user = try req.requireUser()
        let userID = try user.requireID()
        let query = try req.query.decode(UploadQuery.self)

        let normalizedName = PlaceName.normalize(query.placeName)
        guard !normalizedName.isEmpty, query.placeName.count <= 200 else {
            throw Abort(.badRequest, reason: "A place name is required.")
        }
        guard isCoordinate(query.lat, query.lon) else { throw Abort(.badRequest, reason: "Invalid coordinates.") }
        guard query.licenseVersion == PhotoRules.licenseVersion else {
            throw Abort(.badRequest, reason: "Please accept the current photo terms before uploading.")
        }
        let caption = query.caption?.trimmingCharacters(in: .whitespacesAndNewlines)
        guard (caption?.count ?? 0) <= PhotoRules.maximumCaptionLength else {
            throw Abort(.badRequest, reason: "Captions are up to \(PhotoRules.maximumCaptionLength) characters.")
        }

        let uploadedToday = try await SightPhoto.query(on: req.db)
            .filter(\.$authorID == userID)
            .filter(\.$createdAt >= Calendar(identifier: .gregorian).startOfDay(for: Date()))
            .count()
        guard uploadedToday < PhotoRules.uploadsPerDay else {
            throw Abort(.tooManyRequests, reason: "You can upload \(PhotoRules.uploadsPerDay) photos a day. Please try again tomorrow.")
        }

        guard (req.body.data?.readableBytes ?? 0) <= PhotoRules.maximumBytes else { throw Abort(.payloadTooLarge) }
        guard let body = req.body.data, let jpeg = JPEGSanitizer.sanitize([UInt8](body.readableBytesView)) else {
            throw Abort(.unsupportedMediaType, reason: "Photos must be JPEG files.")
        }
        guard max(jpeg.width, jpeg.height) <= PhotoRules.maximumPixelsPerSide else {
            throw Abort(.badRequest, reason: "Photos can be up to \(PhotoRules.maximumPixelsPerSide) pixels per side.")
        }
        let hash = SHA256.hash(data: jpeg.bytes).map { String(format: "%02x", $0) }.joined()
        guard try await SightPhoto.query(on: req.db)
            .filter(\.$sha256 == hash)
            .filter(\.$normalizedName == normalizedName)
            .first() == nil else {
            throw Abort(.conflict, reason: "This photo has already been uploaded for this place.")
        }

        let photo = SightPhoto()
        photo.id = UUID()
        photo.normalizedName = normalizedName
        photo.placeName = query.placeName
        photo.latitude = query.lat
        photo.longitude = query.lon
        photo.authorID = userID
        photo.authorName = user.displayName
        photo.status = PhotoStatus.inReview.rawValue
        photo.sha256 = hash
        photo.byteCount = jpeg.bytes.count
        photo.width = jpeg.width
        photo.height = jpeg.height
        photo.caption = caption?.isEmpty == false ? caption : nil
        photo.licenseVersion = query.licenseVersion
        if let lat = query.capturedLat, let lon = query.capturedLon, isCoordinate(lat, lon) {
            photo.capturedLatitude = lat
            photo.capturedLongitude = lon
        }
        photo.heading = query.heading.flatMap { (0...360).contains($0) ? $0 : nil }
        photo.takenAt = query.takenAt.map { Date(timeIntervalSince1970: $0) }
        photo.setting = query.setting?.rawValue
        photo.device = query.device.map { String($0.prefix(60)) }

        let key = try photo.storageKey()
        try await store.save(jpeg.bytes, key: key, client: req.client)
        do {
            try await photo.create(on: req.db)
        } catch {
            try? await store.delete(key: key, client: req.client)
            throw error
        }
        return try PhotoDTO(photo, viewerID: userID)
    }

    // MARK: - Read

    @Sendable
    func forPlace(req: Request) async throws -> [PhotoDTO] {
        let viewerID = try req.requireUser().requireID()
        guard let name = req.query[String.self, at: "name"],
              let lat = req.query[Double.self, at: "lat"],
              let lon = req.query[Double.self, at: "lon"] else {
            throw Abort(.badRequest, reason: "name, lat and lon are required.")
        }
        return try await SightPhoto.query(on: req.db)
            .filter(\.$normalizedName == PlaceName.normalize(name))
            .filter(\.$status == PhotoStatus.approved.rawValue)
            .sort(\.$createdAt, .descending)
            .limit(200)
            .all()
            .filter {
                PlaceName.distanceMeters(lat1: lat, lon1: lon, lat2: $0.latitude, lon2: $0.longitude) <= PlaceName.matchRadiusMeters
            }
            .prefix(50)
            .map { try PhotoDTO($0, viewerID: viewerID) }
    }

    @Sendable
    func mine(req: Request) async throws -> [PhotoDTO] {
        let userID = try req.requireUser().requireID()
        return try await SightPhoto.query(on: req.db)
            .filter(\.$authorID == userID)
            .sort(\.$createdAt, .descending)
            .limit(100)
            .all()
            .map { try PhotoDTO($0, viewerID: userID) }
    }

    @Sendable
    func moderationQueue(req: Request) async throws -> [PhotoReviewDTO] {
        let moderatorID = try req.requireRole(.moderator).requireID()
        let photos = try await SightPhoto.query(on: req.db)
            .filter(\.$status == PhotoStatus.inReview.rawValue)
            .filter(\.$authorID != moderatorID)
            .sort(\.$createdAt, .ascending)
            .limit(50)
            .all()
        let ids = try photos.map { try $0.requireID() }
        let reports = ids.isEmpty ? [] : try await PhotoReport.query(on: req.db).filter(\.$photoID ~~ ids).all()
        let reportsByPhoto = Dictionary(grouping: reports, by: \.photoID)
        return try photos.map { photo in
            let photoReports = reportsByPhoto[try photo.requireID()] ?? []
            return PhotoReviewDTO(
                photo: try PhotoDTO(photo, viewerID: moderatorID),
                latitude: photo.latitude,
                longitude: photo.longitude,
                reportCount: photoReports.count,
                reportReasons: photoReports.compactMap(\.reason).filter { !$0.isEmpty }
            )
        }
    }

    @Sendable
    func image(req: Request) async throws -> Response {
        let user = try req.requireUser()
        let photo = try await findPhoto(req)
        let canSee: Bool
        switch PhotoStatus(rawValue: photo.status) {
        case .approved: canSee = true
        case .inReview: canSee = try photo.authorID == user.requireID() || user.userRole >= .moderator
        default: canSee = false
        }
        // 404 rather than 403, so ids of hidden photos aren't confirmed.
        guard canSee else { throw Abort(.notFound) }
        let bytes = try await requireStore(req).load(key: photo.storageKey(), client: req.client)
        return Response(status: .ok, headers: HTTPHeaders([
            ("Content-Type", "image/jpeg"),
            ("Cache-Control", "private, max-age=3600"),
            ("X-Content-Type-Options", "nosniff"),
        ]), body: .init(data: Data(bytes)))
    }

    // MARK: - Moderate, report, remove

    /// Moderators reject photos with recognizable faces or license plates, wrong places and unsafe content.
    @Sendable
    func moderate(req: Request) async throws -> PhotoDTO {
        let moderator = try req.requireRole(.moderator)
        let moderatorID = try moderator.requireID()
        let photo = try await findPhoto(req)
        let photoID = try photo.requireID()
        guard photo.authorID != moderatorID else {
            throw Abort(.forbidden, reason: "Moderators can't approve their own photos.")
        }
        guard photo.status == PhotoStatus.inReview.rawValue else {
            throw Abort(.conflict, reason: "This photo is not waiting for review.")
        }
        let body = try req.content.decode(ModerateRequest.self)

        if !body.approved {
            try await requireStore(req).delete(key: photo.storageKey(), client: req.client)
        }
        photo.status = (body.approved ? PhotoStatus.approved : .rejected).rawValue
        photo.moderatorID = moderatorID
        photo.moderatorNote = body.note.map { String($0.prefix(500)) }
        try await photo.save(on: req.db)
        try await ModeratorProgram.recordCheck(of: photo, approved: body.approved, note: photo.moderatorNote, by: moderator, on: req.db)
        // Start the report count again, so an earlier batch can't hide a photo that was just checked.
        try await PhotoReport.query(on: req.db).filter(\.$photoID == photoID).delete()

        // A photo can come back for review after reports; XP is paid once per photo and per moderator.
        if body.approved {
            try await awardOnce(.photoApproved, to: photo.authorID, photoID: photoID, on: req.db)
        }
        try await awardOnce(.moderatorVerification, to: moderatorID, photoID: photoID, on: req.db)
        return try PhotoDTO(photo, viewerID: moderatorID)
    }

    /// Three reports hide an approved photo until a moderator checks it again.
    @Sendable
    func report(req: Request) async throws -> HTTPStatus {
        let userID = try req.requireUser().requireID()
        let photo = try await findPhoto(req)
        let photoID = try photo.requireID()
        guard photo.status == PhotoStatus.approved.rawValue else { throw Abort(.notFound) }
        let reports = try await PhotoReport.query(on: req.db).filter(\.$photoID == photoID).all()
        guard !reports.contains(where: { $0.userID == userID }) else { return .noContent }

        let report = PhotoReport()
        report.photoID = photoID
        report.userID = userID
        report.reason = (try? req.content.decode(ReportRequest.self))?.reason.map { String($0.prefix(500)) }
        try await report.create(on: req.db)
        if reports.count + 1 >= PhotoRules.reportsToHide {
            photo.status = PhotoStatus.inReview.rawValue
            try await photo.save(on: req.db)
        }
        return .noContent
    }

    /// Authors can take back their own photo at any time; admins can remove any.
    @Sendable
    func remove(req: Request) async throws -> HTTPStatus {
        let user = try req.requireUser()
        let photo = try await findPhoto(req)
        guard try photo.authorID == user.requireID() || user.userRole == .admin else { throw Abort(.notFound) }
        try await requireStore(req).delete(key: photo.storageKey(), client: req.client)
        try await photo.delete(on: req.db)
        return .noContent
    }

    // MARK: - Helpers

    private func requireStore(_ req: Request) throws -> any PhotoStore {
        guard let store = req.application.photoStore else {
            throw Abort(.serviceUnavailable, reason: "Photo storage isn't set up on this server yet.")
        }
        return store
    }

    private func findPhoto(_ req: Request) async throws -> SightPhoto {
        guard let id = req.parameters.get("photoID", as: UUID.self),
              let photo = try await SightPhoto.find(id, on: req.db) else { throw Abort(.notFound) }
        return photo
    }

    private func isCoordinate(_ lat: Double, _ lon: Double) -> Bool {
        (-90...90).contains(lat) && (-180...180).contains(lon)
    }

    private func awardOnce(_ action: XPAction, to userID: UUID, photoID: UUID, on db: Database) async throws {
        let paid = try await XPEvent.query(on: db)
            .filter(\.$userID == userID)
            .filter(\.$action == action.rawValue)
            .filter(\.$referenceID == photoID)
            .first() != nil
        if !paid { try await XPLedger.award(action, to: userID, app: roadTripApp, referenceID: photoID, on: db) }
    }
}
