import CentralCore
import Fluent
import NIOConcurrencyHelpers
import XCTVapor
@testable import CentralAPI

/// Smallest structure the sanitizer accepts: a frame header, one scan and an end marker.
private func jpeg(extra: [UInt8] = [], scan: [UInt8] = [1, 2, 3], side: UInt8 = 8, trailer: [UInt8] = []) -> [UInt8] {
    var bytes: [UInt8] = [0xFF, 0xD8]
    bytes += extra
    bytes += [0xFF, 0xC0, 0, 11, 8, 0, side, 0, side, 1, 1, 0x11, 0] as [UInt8]
    bytes += [0xFF, 0xDA, 0, 8, 1, 1, 0, 0, 63, 0] as [UInt8]
    bytes += scan
    bytes += [0xFF, 0xD9] as [UInt8]
    bytes += trailer
    return bytes
}

private func segment(_ marker: UInt8, _ text: String) -> [UInt8] {
    let payload = Array(text.utf8)
    let length = payload.count + 2
    var bytes: [UInt8] = [0xFF, marker, UInt8(length >> 8), UInt8(length & 0xFF)]
    bytes += payload
    return bytes
}

private func contains(_ bytes: [UInt8], _ text: String) -> Bool {
    Data(bytes).range(of: Data(text.utf8)) != nil
}

final class JPEGSanitizerTests: XCTestCase {
    func testRemovesMetadataAndKeepsColorSegments() throws {
        var extra = segment(0xE0, "JFIF\0x")
        extra += segment(0xE1, "Exif\0\0GPS-SECRET")
        extra += segment(0xE2, "MPF\0SECRET")
        extra += segment(0xE2, "ICC_PROFILE\0color")
        extra += segment(0xED, "IPTC-SECRET")
        extra += segment(0xEE, "Adobe")
        extra += segment(0xFE, "SECRET")
        let dirty = jpeg(extra: extra, scan: [1, 0xFF, 0x00, 2, 0xFF, 0xD0, 3], trailer: Array("SECRET second image".utf8))
        let clean = try XCTUnwrap(JPEGSanitizer.sanitize(dirty))
        XCTAssertFalse(contains(clean.bytes, "SECRET"))
        for kept in ["JFIF", "ICC_PROFILE", "Adobe"] { XCTAssertTrue(contains(clean.bytes, kept), kept) }
        XCTAssertEqual([clean.width, clean.height], [8, 8])
        XCTAssertEqual(JPEGSanitizer.sanitize(clean.bytes), clean)
    }

    func testRemovesMetadataBetweenScans() throws {
        var progressive: [UInt8] = jpeg().dropLast(2)
        progressive += segment(0xE1, "SECRET")
        progressive += [0xFF, 0xDA, 0, 8, 1, 1, 0, 0, 63, 0, 9, 0xFF, 0xD9] as [UInt8]
        XCTAssertFalse(contains(try XCTUnwrap(JPEGSanitizer.sanitize(progressive)).bytes, "SECRET"))
    }

    func testRejectsOtherAndTruncatedFiles() {
        XCTAssertNil(JPEGSanitizer.sanitize([]))
        XCTAssertNil(JPEGSanitizer.sanitize(Array("<html>not a photo</html>".utf8)))
        XCTAssertNil(JPEGSanitizer.sanitize([0xFF, 0xD8, 0xFF, 0xD9]))
        let whole = jpeg(extra: segment(0xE1, "Exif"))
        for length in 0..<whole.count { XCTAssertNil(JPEGSanitizer.sanitize(Array(whole.prefix(length)))) }
    }
}

final class PhotoAPITests: XCTestCase {
    private let place = "placeName=Palace%20of%20Fine%20Arts&lat=37.8029&lon=-122.4484"
    private let forPlace = "roadtrip/v1/photos/for-place?name=The%20Palace%20of%20Fine%20Arts&lat=37.803&lon=-122.448"

    private func withApp(storage: Bool = true, _ test: (Application, URL) async throws -> Void) async throws {
        let app = try await Application.make(.testing)
        let directory = FileManager.default.temporaryDirectory.appendingPathComponent("photos-\(UUID().uuidString)")
        defer { try? FileManager.default.removeItem(at: directory) }
        do {
            try await configure(app)
            if storage { app.photoStore = DiskPhotoStore(directory: directory) }
            try await test(app, directory)
        } catch {
            try await app.asyncShutdown()
            throw error
        }
        try await app.asyncShutdown()
    }

    private func user(_ name: String, role: UserRole = .member, on app: Application) async throws -> (id: UUID, headers: HTTPHeaders) {
        let token = TokenHasher.newToken()
        let user = User(displayName: name, role: role, tokenHash: TokenHasher.hash(token))
        try await user.create(on: app.db)
        var headers = HTTPHeaders()
        headers.bearerAuthorization = BearerAuthorization(token: token)
        return (try user.requireID(), headers)
    }

    private func upload(_ bytes: [UInt8], query: String? = nil, as headers: HTTPHeaders, on app: Application) async throws -> XCTHTTPResponse {
        try await app.sendRequest(.POST, "roadtrip/v1/photos?\(query ?? place + "&licenseVersion=1")", headers: headers, body: ByteBuffer(bytes: bytes))
    }

    private func status(_ method: HTTPMethod, _ path: String, as headers: HTTPHeaders, on app: Application) async throws -> HTTPStatus {
        try await app.sendRequest(method, path, headers: headers).status
    }

    private func moderate(_ id: UUID, approved: Bool, as headers: HTTPHeaders, on app: Application) async throws -> HTTPStatus {
        try await app.sendRequest(.POST, "roadtrip/v1/photos/\(id)/moderate", headers: headers, beforeRequest: { req async throws in
            try req.content.encode(RoadTripPhotoController.ModerateRequest(approved: approved, note: nil))
        }).status
    }

    private func xp(_ id: UUID, on app: Application) async throws -> Int? { try await User.find(id, on: app.db)?.xp }

    func testPhotoStaysPrivateUntilApprovedThenReportsHideIt() async throws {
        try await withApp { app, _ in
            let author = try await user("Maria", on: app)
            let other = try await user("Sam", on: app)
            let mod = try await user("Mod", role: .moderator, on: app)

            let query = place + "&licenseVersion=1&caption=Swans&heading=90&capturedLat=37.8&capturedLon=-122.4&takenAt=1760000000&setting=outside"
            let res = try await upload(jpeg(extra: segment(0xE1, "Exif SECRET")), query: query, as: author.headers, on: app)
            XCTAssertEqual(res.status, .ok)
            XCTAssertFalse(res.body.string.lowercased().contains("captured"), "Capture location must stay private")
            let id = try res.content.decode(PhotoDTO.self).id
            let image = "roadtrip/v1/photos/\(id)/image"

            var seen = try await status(.GET, image, as: other.headers, on: app)
            XCTAssertEqual(seen, .notFound)
            seen = try await status(.GET, image, as: HTTPHeaders(), on: app)
            XCTAssertEqual(seen, .unauthorized)
            let own = try await app.sendRequest(.GET, image, headers: author.headers)
            XCTAssertEqual(own.status, .ok)
            XCTAssertFalse(own.body.string.contains("SECRET"))
            var gallery = try await app.sendRequest(.GET, forPlace, headers: other.headers).content.decode([PhotoDTO].self)
            XCTAssertTrue(gallery.isEmpty)

            var result = try await moderate(id, approved: true, as: other.headers, on: app)
            XCTAssertEqual(result, .forbidden)
            result = try await moderate(id, approved: true, as: mod.headers, on: app)
            XCTAssertEqual(result, .ok)
            gallery = try await app.sendRequest(.GET, forPlace, headers: other.headers).content.decode([PhotoDTO].self)
            XCTAssertEqual(gallery.map(\.id), [id])
            seen = try await status(.GET, image, as: other.headers, on: app)
            XCTAssertEqual(seen, .ok)

            // The same person reporting repeatedly counts once.
            for _ in 1...3 { _ = try await status(.POST, "roadtrip/v1/photos/\(id)/report", as: other.headers, on: app) }
            seen = try await status(.GET, image, as: other.headers, on: app)
            XCTAssertEqual(seen, .ok)
            for name in ["A", "B"] {
                let reporter = try await user(name, on: app)
                _ = try await status(.POST, "roadtrip/v1/photos/\(id)/report", as: reporter.headers, on: app)
            }
            seen = try await status(.GET, image, as: other.headers, on: app)
            XCTAssertEqual(seen, .notFound)

            // Approving it again doesn't pay twice.
            result = try await moderate(id, approved: true, as: mod.headers, on: app)
            XCTAssertEqual(result, .ok)
            let authorXP = try await xp(author.id, on: app)
            let modXP = try await xp(mod.id, on: app)
            XCTAssertEqual(authorXP, 5)
            XCTAssertEqual(modXP, 5)
        }
    }

    func testModerationQueueShowsReportsAndNotesReachOnlyTheAuthor() async throws {
        try await withApp { app, _ in
            let author = try await user("Maria", on: app)
            let mod = try await user("Mod", role: .moderator, on: app)
            let queue = "roadtrip/v1/photos/moderation-queue"
            let id = try await upload(jpeg(), as: author.headers, on: app).content.decode(PhotoDTO.self).id

            let refused = try await status(.GET, queue, as: author.headers, on: app)
            XCTAssertEqual(refused, .forbidden)
            var waiting = try await app.sendRequest(.GET, queue, headers: mod.headers).content.decode([PhotoReviewDTO].self)
            XCTAssertEqual(waiting.map(\.photo.id), [id])
            XCTAssertEqual(waiting.first?.reportCount, 0)
            XCTAssertEqual(waiting.first?.latitude, 37.8029)

            _ = try await moderate(id, approved: true, as: mod.headers, on: app)
            waiting = try await app.sendRequest(.GET, queue, headers: mod.headers).content.decode([PhotoReviewDTO].self)
            XCTAssertTrue(waiting.isEmpty)

            for (name, reason) in [("A", "Shows a face"), ("B", "Wrong place"), ("C", "")] {
                let reporter = try await user(name, on: app)
                _ = try await app.sendRequest(.POST, "roadtrip/v1/photos/\(id)/report", headers: reporter.headers, beforeRequest: { req async throws in
                    try req.content.encode(["reason": reason])
                })
            }
            waiting = try await app.sendRequest(.GET, queue, headers: mod.headers).content.decode([PhotoReviewDTO].self)
            XCTAssertEqual(waiting.first?.reportCount, 3)
            XCTAssertEqual(Set(waiting.first?.reportReasons ?? []), ["Shows a face", "Wrong place"])

            _ = try await app.sendRequest(.POST, "roadtrip/v1/photos/\(id)/moderate", headers: mod.headers, beforeRequest: { req async throws in
                try req.content.encode(RoadTripPhotoController.ModerateRequest(approved: true, note: "Nice light"))
            })
            let mine = try await app.sendRequest(.GET, "roadtrip/v1/photos/mine", headers: author.headers).content.decode([PhotoDTO].self)
            XCTAssertEqual(mine.map(\.isMine), [true])
            XCTAssertEqual(mine.first?.moderatorNote, "Nice light")
            let theirs = try await app.sendRequest(.GET, forPlace, headers: mod.headers).content.decode([PhotoDTO].self)
            XCTAssertEqual(theirs.map(\.isMine), [false])
            XCTAssertNil(theirs.first?.moderatorNote)
        }
    }

    func testUploadChecks() async throws {
        try await withApp { app, _ in
            let author = try await user("Maria", on: app)
            var res = try await upload(jpeg(), query: place + "&licenseVersion=0", as: author.headers, on: app)
            XCTAssertEqual(res.status, .badRequest)
            res = try await upload(Array("GIF89a not a photo".utf8), as: author.headers, on: app)
            XCTAssertEqual(res.status, .unsupportedMediaType)
            res = try await upload([UInt8](repeating: 0, count: PhotoRules.maximumBytes + 1), as: author.headers, on: app)
            XCTAssertEqual(res.status, .payloadTooLarge)
            res = try await upload(jpeg(), as: author.headers, on: app)
            XCTAssertEqual(res.status, .ok)
            res = try await upload(jpeg(), as: author.headers, on: app)
            XCTAssertEqual(res.status, .conflict)
            for n in 2...PhotoRules.uploadsPerDay {
                res = try await upload(jpeg(scan: [UInt8(n)]), as: author.headers, on: app)
                XCTAssertEqual(res.status, .ok)
            }
            res = try await upload(jpeg(scan: [99]), as: author.headers, on: app)
            XCTAssertEqual(res.status, .tooManyRequests)
        }
    }

    func testRejectingAndRemovingDeleteTheFile() async throws {
        try await withApp { app, directory in
            let author = try await user("Maria", role: .moderator, on: app)
            let other = try await user("Sam", on: app)
            let mod = try await user("Mod", role: .moderator, on: app)
            func files() -> Int { (try? FileManager.default.contentsOfDirectory(atPath: directory.path).count) ?? 0 }

            let first = try await upload(jpeg(), as: author.headers, on: app).content.decode(PhotoDTO.self).id
            let second = try await upload(jpeg(scan: [7]), as: author.headers, on: app).content.decode(PhotoDTO.self).id
            XCTAssertEqual(files(), 2)
            var result = try await moderate(first, approved: true, as: author.headers, on: app)
            XCTAssertEqual(result, .forbidden, "Moderators can't approve their own photo")
            result = try await moderate(first, approved: false, as: mod.headers, on: app)
            XCTAssertEqual(result, .ok)
            XCTAssertEqual(files(), 1)
            result = try await status(.DELETE, "roadtrip/v1/photos/\(second)", as: other.headers, on: app)
            XCTAssertEqual(result, .notFound)
            result = try await status(.DELETE, "roadtrip/v1/photos/\(second)", as: author.headers, on: app)
            XCTAssertEqual(result, .noContent)
            XCTAssertEqual(files(), 0)
        }
    }

    func testUploadsAreOffWithoutStorage() async throws {
        try await withApp(storage: false) { app, _ in
            let author = try await user("Maria", on: app)
            let res = try await upload(jpeg(), as: author.headers, on: app)
            XCTAssertEqual(res.status, .serviceUnavailable)
        }
    }

    func testAzureStoreRequests() async throws {
        XCTAssertNil(AzureBlobPhotoStore(containerSASURL: "https://x.blob.core.windows.net/photos"))
        let store = try XCTUnwrap(AzureBlobPhotoStore(containerSASURL: "https://x.blob.core.windows.net/photos?sv=1&sig=a%2Bb%3D"))
        try await withApp { app, _ in
            let client = StubClient(eventLoop: app.eventLoopGroup.next(), status: .created)
            try await store.save([1, 2], key: "k.jpg", client: client)
            let sent = try XCTUnwrap(client.requests.withLockedValue { $0.last })
            XCTAssertEqual(sent.method, .PUT)
            XCTAssertEqual(sent.url.string, "https://x.blob.core.windows.net/photos/k.jpg?sv=1&sig=a%2Bb%3D")
            XCTAssertEqual(sent.headers.first(name: "x-ms-blob-type"), "BlockBlob")
            XCTAssertEqual(sent.body?.readableBytes, 2)

            do {
                try await store.save([1], key: "k.jpg", client: StubClient(eventLoop: app.eventLoopGroup.next(), status: .forbidden))
                XCTFail("Expected an error")
            } catch {
                XCTAssertFalse("\(error)".contains("sig="), "The SAS must not leak into errors")
            }
        }
    }
}

private struct StubClient: Client {
    let eventLoop: any EventLoop
    let status: HTTPStatus
    let requests = NIOLockedValueBox<[ClientRequest]>([])

    func delegating(to eventLoop: any EventLoop) -> any Client { self }
    func send(_ request: ClientRequest) -> EventLoopFuture<ClientResponse> {
        requests.withLockedValue { $0.append(request) }
        return eventLoop.makeSucceededFuture(ClientResponse(status: status))
    }
}
