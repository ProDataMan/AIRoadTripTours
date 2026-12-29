import Foundation
import Security
import AIRoadTripToursCore

/// Client for the owner's Central API (Server/ in this repo): shared stories, community details and XP.
///
/// Settings come from the in-app Server settings (UserDefaults + Keychain) or, when launched from Xcode,
/// from the environment: `CENTRAL_API_URL`, `CENTRAL_API_TOKEN`, `CENTRAL_API_REGISTRATION_KEY`.
/// Without a URL every call is skipped and the app works entirely on-device, as before.
@available(iOS 17.0, macOS 14.0, *)
public actor CentralAPIClient {

    public static let shared = CentralAPIClient()

    // MARK: - Settings

    public enum Settings {
        private static let urlKey = "centralAPI.baseURL"
        private static let keychainService = "com.airoadtriptours.centralapi"
        private static let keychainAccount = "token"

        public static var baseURL: URL? {
            let stored = UserDefaults.standard.string(forKey: urlKey)
            let value = (stored?.isEmpty == false ? stored : nil) ?? ProcessInfo.processInfo.environment["CENTRAL_API_URL"]
            guard let value, !value.isEmpty else { return nil }
            return URL(string: value.hasSuffix("/") ? String(value.dropLast()) : value)
        }

        public static func setBaseURL(_ value: String?) {
            UserDefaults.standard.set(value?.trimmingCharacters(in: .whitespacesAndNewlines), forKey: urlKey)
        }

        public static var isConfigured: Bool { baseURL != nil }

        public static var token: String? {
            if let saved = Keychain.read(service: keychainService, account: keychainAccount) { return saved }
            let env = ProcessInfo.processInfo.environment["CENTRAL_API_TOKEN"]
            return env?.isEmpty == false ? env : nil
        }

        public static func setToken(_ token: String?) {
            if let token {
                Keychain.save(token, service: keychainService, account: keychainAccount)
            } else {
                Keychain.delete(service: keychainService, account: keychainAccount)
            }
        }

        public static var hasToken: Bool { token != nil }
    }

    // MARK: - DTOs (mirror Server/Sources/CentralAPI)

    public struct Account: Codable, Sendable {
        public let id: UUID
        public let displayName: String
        public let role: String
        public let xp: Int
        public let level: String

        /// Moderators, senior moderators and admins can check photos and details.
        public var isModerator: Bool { ["moderator", "senior_moderator", "admin"].contains(role) }
    }

    public struct Story: Codable, Sendable {
        public let id: UUID
        public let name: String
        public let latitude: Double
        public let longitude: Double
        public let category: String
        public let text: String
        public let source: String
        public let model: String?
        public let version: Int
    }

    public struct NarrationDetail: Codable, Sendable, Identifiable {
        public let id: UUID
        public let text: String
        public let contributorName: String
    }

    public struct SubmittedDetail: Codable, Sendable {
        public let id: UUID
        public let status: String
    }

    public enum ClientError: LocalizedError {
        case notConfigured
        case notSignedIn
        case server(Int, String?)

        public var errorDescription: String? {
            switch self {
            case .notConfigured: return "The server address isn't set. Add it in Server settings."
            case .notSignedIn: return "Not signed in to the server. Create an account in Server settings."
            case .server(let code, let reason): return reason ?? "Server error \(code)."
            }
        }
    }

    private let session: URLSession
    private let decoder = JSONDecoder()
    private let encoder = JSONEncoder()

    public init(session: URLSession = .shared) {
        self.session = session
        decoder.dateDecodingStrategy = .iso8601
        encoder.dateEncodingStrategy = .iso8601
    }

    // MARK: - Account

    /// Creates an account and saves its token in the Keychain.
    public func register(displayName: String, registrationKey: String?) async throws -> Account {
        struct Body: Encodable { let displayName: String }
        struct Response: Decodable { let user: Account; let token: String }
        var headers: [String: String] = [:]
        let key = registrationKey ?? ProcessInfo.processInfo.environment["CENTRAL_API_REGISTRATION_KEY"]
        if let key, !key.isEmpty { headers["X-Registration-Key"] = key }
        let response: Response = try await send("POST", "v1/users", body: Body(displayName: displayName), headers: headers, authenticated: false)
        Settings.setToken(response.token)
        return response.user
    }

    public func me() async throws -> Account {
        try await send("GET", "v1/me")
    }

    // MARK: - Stories

    /// The shared story for a place: the saved one, or one the server writes now and saves for everyone.
    public func resolveStory(for poi: POI) async throws -> Story {
        struct Body: Encodable {
            let name: String
            let latitude: Double
            let longitude: Double
            let category: String
            let description: String?
            let wikipediaTitle: String?
        }
        return try await send("POST", "roadtrip/v1/stories/resolve", body: Body(
            name: poi.name, latitude: poi.location.latitude, longitude: poi.location.longitude,
            category: poi.category.rawValue, description: poi.description, wikipediaTitle: poi.wikipediaTitle
        ))
    }

    public func recordStoryPlay(id: UUID) async {
        try? await sendNoContent("POST", "roadtrip/v1/stories/\(id.uuidString)/plays")
    }

    // MARK: - Community details

    /// Approved community details to speak after the story (at most 2).
    public func narrationDetails(for poi: POI) async throws -> [NarrationDetail] {
        let query = [
            URLQueryItem(name: "name", value: poi.name),
            URLQueryItem(name: "lat", value: String(poi.location.latitude)),
            URLQueryItem(name: "lon", value: String(poi.location.longitude)),
        ]
        return try await send("GET", "roadtrip/v1/details/for-place", query: query)
    }

    public func recordDetailPlayed(id: UUID) async {
        try? await sendNoContent("POST", "roadtrip/v1/details/\(id.uuidString)/played")
    }

    /// Submits a community detail (or, with `isCorrection`, a correction to the story).
    public func submitDetail(for poi: POI, text: String, isCorrection: Bool, sourceURL: String?) async throws -> SubmittedDetail {
        struct Body: Encodable {
            let placeName: String
            let latitude: Double
            let longitude: Double
            let text: String
            let kind: String
            let sourceURL: String?
        }
        return try await send("POST", "roadtrip/v1/details", body: Body(
            placeName: poi.name, latitude: poi.location.latitude, longitude: poi.location.longitude,
            text: text, kind: isCorrection ? "correction" : "detail", sourceURL: sourceURL
        ))
    }

    public func reportDetail(id: UUID, reason: String?) async throws {
        struct Body: Encodable { let reason: String? }
        try await sendNoContent("POST", "roadtrip/v1/details/\(id.uuidString)/report", body: Body(reason: reason))
    }

    // MARK: - Photos

    /// The photo terms shown in the upload sheet. Keep in step with `PhotoRules.licenseVersion` on the server.
    public static let photoLicenseVersion = 1

    public struct SubmittedPhoto: Codable, Sendable {
        public let id: UUID
        public let status: String
    }

    /// Uploads a photo of a sight. A moderator checks it before anyone else can see it.
    public func uploadPhoto(for poi: POI, photo: PreparedSightPhoto, caption: String?) async throws -> SubmittedPhoto {
        var query = [
            URLQueryItem(name: "placeName", value: poi.name),
            URLQueryItem(name: "lat", value: String(poi.location.latitude)),
            URLQueryItem(name: "lon", value: String(poi.location.longitude)),
            URLQueryItem(name: "licenseVersion", value: String(Self.photoLicenseVersion)),
        ]
        func add(_ name: String, _ value: String?) {
            if let value, !value.isEmpty { query.append(URLQueryItem(name: name, value: value)) }
        }
        add("caption", caption)
        add("capturedLat", photo.latitude.map { String($0) })
        add("capturedLon", photo.longitude.map { String($0) })
        add("heading", photo.heading.map { String($0) })
        add("takenAt", photo.takenAt.map { String($0.timeIntervalSince1970) })
        add("device", photo.device)

        var request = try makeRequest("POST", "roadtrip/v1/photos", query: query, body: nil, headers: [:], authenticated: true)
        request.setValue("image/jpeg", forHTTPHeaderField: "Content-Type")
        request.httpBody = photo.jpeg
        request.timeoutInterval = 120
        return try decoder.decode(SubmittedPhoto.self, from: try await perform(request))
    }

    public struct SightPhoto: Codable, Sendable, Identifiable, Hashable {
        public let id: UUID
        public let placeName: String
        public let caption: String?
        public let contributorName: String
        /// in_review, approved or rejected
        public let status: String
        public let width: Int
        public let height: Int
        /// Only sent to the person who uploaded the photo.
        public let moderatorNote: String?
        public let isMine: Bool
    }

    public struct PhotoToReview: Codable, Sendable, Identifiable {
        public let photo: SightPhoto
        public let latitude: Double
        public let longitude: Double
        public let reportCount: Int
        public let reportReasons: [String]
        public var id: UUID { photo.id }
    }

    /// Approved photos of a sight, newest first.
    public func photos(for poi: POI) async throws -> [SightPhoto] {
        try await send("GET", "roadtrip/v1/photos/for-place", query: [
            URLQueryItem(name: "name", value: poi.name),
            URLQueryItem(name: "lat", value: String(poi.location.latitude)),
            URLQueryItem(name: "lon", value: String(poi.location.longitude)),
        ])
    }

    /// Everything the signed-in user uploaded, in any status.
    public func myPhotos() async throws -> [SightPhoto] {
        try await send("GET", "roadtrip/v1/photos/mine")
    }

    public func photosToReview() async throws -> [PhotoToReview] {
        try await send("GET", "roadtrip/v1/photos/moderation-queue")
    }

    public func photoData(id: UUID) async throws -> Data {
        try await perform(makeRequest(
            "GET", "roadtrip/v1/photos/\(id.uuidString)/image", query: [], body: nil, headers: ["Accept": "image/jpeg"], authenticated: true
        ))
    }

    /// Approves a photo, or rejects it and deletes the image. The uploader sees the note.
    public func moderatePhoto(id: UUID, approved: Bool, note: String?) async throws {
        struct Body: Encodable { let approved: Bool; let note: String? }
        try await sendNoContent("POST", "roadtrip/v1/photos/\(id.uuidString)/moderate", body: Body(approved: approved, note: note))
    }

    public func reportPhoto(id: UUID, reason: String) async throws {
        struct Body: Encodable { let reason: String }
        try await sendNoContent("POST", "roadtrip/v1/photos/\(id.uuidString)/report", body: Body(reason: reason))
    }

    public func deletePhoto(id: UUID) async throws {
        try await sendNoContent("DELETE", "roadtrip/v1/photos/\(id.uuidString)")
    }

    // MARK: - Moderator program

    public struct ModeratorProgram: Codable, Sendable {
        public struct Requirement: Codable, Sendable {
            public let key: String
            public let label: String
            public let progress: String
            public let met: Bool
        }

        public struct Question: Codable, Sendable {
            public let text: String
            public let options: [String]
        }

        public struct Quiz: Codable, Sendable {
            public let version: Int
            public let passMark: Int
            public let questions: [Question]
            public let passed: Bool
            public let lastScore: Int?
            /// Set after a failed attempt, until the next one is allowed.
            public let retryAt: Date?
        }

        public struct Application: Codable, Sendable {
            /// pending, declined, probation, confirmed, removed or stepped_down
            public let status: String
            public let note: String?
            public let probationEndsAt: Date?
        }

        public let isModerator: Bool
        public let canStepDown: Bool
        public let canApply: Bool
        public let reapplyAt: Date?
        public let requirements: [Requirement]
        public let guidelines: [String]
        public let quiz: Quiz
        public let application: Application?
    }

    public struct QuizResult: Codable, Sendable {
        public let score: Int
        public let passed: Bool
        public let retryAt: Date?
    }

    public func moderatorProgram() async throws -> ModeratorProgram {
        try await send("GET", "roadtrip/v1/moderators/program")
    }

    /// The server marks the quiz. `answers` holds the chosen option for each question, in order.
    public func submitModeratorQuiz(version: Int, answers: [Int]) async throws -> QuizResult {
        struct Body: Encodable { let version: Int; let answers: [Int] }
        return try await send("POST", "roadtrip/v1/moderators/quiz", body: Body(version: version, answers: answers))
    }

    public func applyToModerate(
        motivation: String, homeAreaName: String, homeLatitude: Double, homeLongitude: Double, connections: String
    ) async throws {
        struct Body: Encodable {
            let motivation: String
            let homeAreaName: String
            let homeLatitude: Double
            let homeLongitude: Double
            let connections: String
        }
        try await sendNoContent("POST", "roadtrip/v1/moderators/applications", body: Body(
            motivation: motivation, homeAreaName: homeAreaName,
            homeLatitude: homeLatitude, homeLongitude: homeLongitude, connections: connections
        ))
    }

    public func stepDownAsModerator() async throws {
        try await sendNoContent("POST", "roadtrip/v1/moderators/step-down")
    }

    // MARK: - Transport

    private struct ServerError: Decodable { let reason: String? }

    private func makeRequest(
        _ method: String, _ path: String, query: [URLQueryItem], body: (any Encodable)?,
        headers: [String: String], authenticated: Bool
    ) throws -> URLRequest {
        guard let base = Settings.baseURL else { throw ClientError.notConfigured }
        var components = URLComponents(url: base.appendingPathComponent(path), resolvingAgainstBaseURL: false)
        if !query.isEmpty {
            components?.queryItems = query
            // URLComponents leaves "+" as is, but servers read it as a space.
            let encodedQuery = components?.percentEncodedQuery?.replacingOccurrences(of: "+", with: "%2B")
            components?.percentEncodedQuery = encodedQuery
        }
        guard let url = components?.url else { throw ClientError.notConfigured }

        var request = URLRequest(url: url)
        request.httpMethod = method
        // The server scales to zero, so the first request after idle can take a few seconds.
        request.timeoutInterval = 45
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        for (name, value) in headers { request.setValue(value, forHTTPHeaderField: name) }
        if authenticated {
            guard let token = Settings.token else { throw ClientError.notSignedIn }
            request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        }
        if let body {
            request.setValue("application/json", forHTTPHeaderField: "Content-Type")
            request.httpBody = try encoder.encode(body)
        }
        return request
    }

    private func perform(_ request: URLRequest) async throws -> Data {
        let (data, response) = try await session.data(for: request)
        guard let http = response as? HTTPURLResponse else { throw ClientError.server(0, nil) }
        guard (200...299).contains(http.statusCode) else {
            throw ClientError.server(http.statusCode, (try? decoder.decode(ServerError.self, from: data))?.reason)
        }
        return data
    }

    private func send<Response: Decodable>(
        _ method: String, _ path: String, query: [URLQueryItem] = [], body: (any Encodable)? = nil,
        headers: [String: String] = [:], authenticated: Bool = true
    ) async throws -> Response {
        let request = try makeRequest(method, path, query: query, body: body, headers: headers, authenticated: authenticated)
        return try decoder.decode(Response.self, from: try await perform(request))
    }

    private func sendNoContent(_ method: String, _ path: String, body: (any Encodable)? = nil) async throws {
        let request = try makeRequest(method, path, query: [], body: body, headers: [:], authenticated: true)
        _ = try await perform(request)
    }
}

// MARK: - Keychain

enum Keychain {
    static func save(_ value: String, service: String, account: String) {
        delete(service: service, account: account)
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
            kSecAttrAccessible as String: kSecAttrAccessibleAfterFirstUnlock,
            kSecValueData as String: Data(value.utf8),
        ]
        SecItemAdd(query as CFDictionary, nil)
    }

    static func read(service: String, account: String) -> String? {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
            kSecReturnData as String: true,
            kSecMatchLimit as String: kSecMatchLimitOne,
        ]
        var result: AnyObject?
        guard SecItemCopyMatching(query as CFDictionary, &result) == errSecSuccess,
              let data = result as? Data else { return nil }
        return String(data: data, encoding: .utf8)
    }

    static func delete(service: String, account: String) {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
        ]
        SecItemDelete(query as CFDictionary)
    }
}
