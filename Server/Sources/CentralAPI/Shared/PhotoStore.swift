import Vapor

/// Where image files live. The database only holds their keys.
protocol PhotoStore: Sendable {
    func save(_ bytes: [UInt8], key: String, client: Client) async throws
    func load(key: String, client: Client) async throws -> [UInt8]
    /// Deleting a file that is already gone succeeds.
    func delete(key: String, client: Client) async throws
}

/// Files in a local directory, for development.
struct DiskPhotoStore: PhotoStore {
    let directory: URL

    func save(_ bytes: [UInt8], key: String, client: Client) async throws {
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        try Data(bytes).write(to: directory.appendingPathComponent(key), options: .atomic)
    }

    func load(key: String, client: Client) async throws -> [UInt8] {
        guard let data = try? Data(contentsOf: directory.appendingPathComponent(key)) else { throw Abort(.notFound) }
        return [UInt8](data)
    }

    func delete(key: String, client: Client) async throws {
        let url = directory.appendingPathComponent(key)
        if FileManager.default.fileExists(atPath: url.path) { try FileManager.default.removeItem(at: url) }
    }
}

/// A private Azure Blob container, reached with a container-scoped SAS URL (read, create, write, delete).
struct AzureBlobPhotoStore: PhotoStore {
    /// `https://<account>.blob.core.windows.net/<container>`
    let containerURL: String
    /// The SAS query string. A secret: never log it or put it in an error.
    private let sas: String

    init?(containerSASURL: String) {
        let parts = containerSASURL.split(separator: "?", maxSplits: 1).map(String.init)
        guard parts.count == 2, parts[0].hasPrefix("https://"), parts[1].contains("sig=") else { return nil }
        containerURL = parts[0].hasSuffix("/") ? String(parts[0].dropLast()) : parts[0]
        sas = parts[1]
    }

    private func uri(_ key: String) -> URI { URI(string: "\(containerURL)/\(key)?\(sas)") }
    private static let version = ("x-ms-version", "2021-12-02")

    func save(_ bytes: [UInt8], key: String, client: Client) async throws {
        let response = try await client.put(uri(key), headers: HTTPHeaders([
            Self.version, ("x-ms-blob-type", "BlockBlob"), ("Content-Type", "image/jpeg"),
        ])) { $0.body = ByteBuffer(bytes: bytes) }
        guard response.status == .created else { throw failure(response.status) }
    }

    func load(key: String, client: Client) async throws -> [UInt8] {
        let response = try await client.get(uri(key), headers: HTTPHeaders([Self.version]))
        if response.status == .notFound { throw Abort(.notFound) }
        guard response.status == .ok, let body = response.body else { throw failure(response.status) }
        return [UInt8](body.readableBytesView)
    }

    func delete(key: String, client: Client) async throws {
        let response = try await client.delete(uri(key), headers: HTTPHeaders([Self.version]))
        guard response.status == .accepted || response.status == .notFound else { throw failure(response.status) }
    }

    private func failure(_ status: HTTPResponseStatus) -> Abort {
        Abort(.badGateway, reason: "Photo storage returned \(status.code).")
    }
}

extension Application {
    private struct PhotoStoreKey: StorageKey { typealias Value = any PhotoStore }

    /// Nil when photo storage isn't set up; uploads then answer 503.
    var photoStore: (any PhotoStore)? {
        get { storage[PhotoStoreKey.self] }
        set { storage[PhotoStoreKey.self] = newValue }
    }

    func configurePhotoStore() throws {
        if let url = Environment.get("PHOTO_CONTAINER_SAS_URL"), !url.isEmpty {
            guard let store = AzureBlobPhotoStore(containerSASURL: url) else {
                throw Abort(.internalServerError, reason: "PHOTO_CONTAINER_SAS_URL is not a container SAS URL.")
            }
            photoStore = store
        } else if let path = Environment.get("PHOTO_DIR"), !path.isEmpty {
            photoStore = DiskPhotoStore(directory: URL(fileURLWithPath: path, isDirectory: true))
        } else if environment != .production, environment != .testing {
            photoStore = DiskPhotoStore(directory: URL(fileURLWithPath: "photos", isDirectory: true))
        }
        // In production a container's disk is wiped on restart, so there is no silent fallback.
    }
}
