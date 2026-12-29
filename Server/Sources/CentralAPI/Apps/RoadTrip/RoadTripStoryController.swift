import CentralCore
import Fluent
import Vapor

struct StoryDTO: Content {
    let id: UUID
    let name: String
    let latitude: Double
    let longitude: Double
    let category: String
    let text: String
    let source: String
    let model: String?
    let version: Int
    let playCount: Int
    let updatedAt: Date?

    init(_ story: Story) throws {
        id = try story.requireID()
        name = story.name
        latitude = story.latitude
        longitude = story.longitude
        category = story.category
        text = story.text
        source = story.source
        model = story.model
        version = story.version
        playCount = story.playCount
        updatedAt = story.updatedAt ?? story.createdAt
    }
}

/// Shared story cache: each place's story is written once and reused by every user and every trip.
struct RoadTripStoryController: RouteCollection {

    struct PlaceRequest: Content {
        let name: String
        let latitude: Double
        let longitude: Double
        let category: String?
        let description: String?
        let wikipediaTitle: String?
    }

    struct UpsertRequest: Content {
        let name: String
        let latitude: Double
        let longitude: Double
        let category: String
        let text: String
        let source: String
        let model: String?
    }

    func boot(routes: RoutesBuilder) throws {
        let stories = routes.grouped("roadtrip", "v1", "stories")
            .grouped(UserTokenAuthenticator(), User.guardMiddleware())
        stories.get("match", use: match)
        stories.post("resolve", use: resolve)
        stories.put(use: upsert)
        stories.post(":storyID", "plays", use: recordPlay)
        stories.get("recent", use: recent)
    }

    /// GET /roadtrip/v1/stories/match?name=…&lat=…&lon=… → the saved story, or 404. Never generates.
    @Sendable
    func match(req: Request) async throws -> StoryDTO {
        guard let name = req.query[String.self, at: "name"],
              let lat = req.query[Double.self, at: "lat"],
              let lon = req.query[Double.self, at: "lon"] else {
            throw Abort(.badRequest, reason: "name, lat and lon are required.")
        }
        guard let story = try await Self.find(name: name, latitude: lat, longitude: lon, on: req.db) else {
            throw Abort(.notFound)
        }
        return try StoryDTO(story)
    }

    /// POST /roadtrip/v1/stories/resolve → the saved story, or one written now (Wikipedia, plus xAI when configured
    /// and under the daily cap) and saved for everyone.
    @Sendable
    func resolve(req: Request) async throws -> StoryDTO {
        let body = try req.content.decode(PlaceRequest.self)
        if let existing = try await Self.find(name: body.name, latitude: body.latitude, longitude: body.longitude, on: req.db),
           existing.source != "basic" {
            return try StoryDTO(existing)
        }

        let generated = try await StoryWriter(request: req).write(
            name: body.name,
            category: body.category ?? "Attraction",
            latitude: body.latitude,
            longitude: body.longitude,
            description: body.description,
            wikipediaTitle: body.wikipediaTitle
        )
        let story = try await Self.save(
            name: body.name, latitude: body.latitude, longitude: body.longitude,
            category: body.category ?? "Attraction", text: generated.text, source: generated.source,
            model: generated.model, wikipediaTitle: generated.wikipediaTitle, on: req.db
        )
        return try StoryDTO(story)
    }

    /// PUT /roadtrip/v1/stories: save a story written on a device. A better source replaces a worse one;
    /// it never overwrites an AI story with a basic one.
    @Sendable
    func upsert(req: Request) async throws -> StoryDTO {
        let body = try req.content.decode(UpsertRequest.self)
        let text = body.text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard (20...4_000).contains(text.count) else { throw Abort(.badRequest, reason: "Story text must be 20–4000 characters.") }

        if let existing = try await Self.find(name: body.name, latitude: body.latitude, longitude: body.longitude, on: req.db),
           Self.rank(existing.source) >= Self.rank(body.source) {
            return try StoryDTO(existing)
        }
        let story = try await Self.save(
            name: body.name, latitude: body.latitude, longitude: body.longitude, category: body.category,
            text: text, source: body.source, model: body.model, wikipediaTitle: nil, on: req.db
        )
        return try StoryDTO(story)
    }

    @Sendable
    func recordPlay(req: Request) async throws -> HTTPStatus {
        guard let id = req.parameters.get("storyID", as: UUID.self),
              let story = try await Story.find(id, on: req.db) else { throw Abort(.notFound) }
        story.playCount += 1
        try await story.save(on: req.db)
        return .noContent
    }

    @Sendable
    func recent(req: Request) async throws -> [StoryDTO] {
        try await Story.query(on: req.db).sort(\.$updatedAt, .descending).limit(50).all().map { try StoryDTO($0) }
    }

    // MARK: - Helpers

    static func rank(_ source: String) -> Int {
        switch source {
        case "ai": return 3
        case "wikipedia": return 2
        case "client": return 2
        default: return 1
        }
    }

    static func find(name: String, latitude: Double, longitude: Double, on db: Database) async throws -> Story? {
        let candidates = try await Story.query(on: db)
            .filter(\.$normalizedName == PlaceName.normalize(name))
            .all()
        return PlaceMatch.nearest(candidates, latitude: latitude, longitude: longitude) { ($0.latitude, $0.longitude) }
    }

    static func save(
        name: String, latitude: Double, longitude: Double, category: String, text: String,
        source: String, model: String?, wikipediaTitle: String?, on db: Database
    ) async throws -> Story {
        let story = try await find(name: name, latitude: latitude, longitude: longitude, on: db) ?? Story()
        let isNew = story.id == nil
        story.normalizedName = PlaceName.normalize(name)
        story.name = name
        story.latitude = latitude
        story.longitude = longitude
        story.category = category
        story.text = text
        story.source = source
        story.model = model
        story.wikipediaTitle = wikipediaTitle ?? story.wikipediaTitle
        story.version = isNew ? 1 : story.version + 1
        if isNew { story.playCount = 0 }
        try await story.save(on: db)
        return story
    }
}

// MARK: - Story writer

/// Writes a direction-neutral story: xAI grounded on Wikipedia when configured and under the daily cap,
/// otherwise the Wikipedia introduction, otherwise a one-line basic story.
struct StoryWriter {
    let request: Request

    struct Written {
        let text: String
        let source: String
        let model: String?
        let wikipediaTitle: String?
    }

    static let targetWords = 110...170

    func write(
        name: String, category: String, latitude: Double, longitude: Double,
        description: String?, wikipediaTitle: String?
    ) async throws -> Written {
        let title: String?
        if let wikipediaTitle {
            title = wikipediaTitle
        } else {
            title = await searchWikipediaTitle(name: name, latitude: latitude, longitude: longitude)
        }
        var reference: String?
        if let title {
            reference = await wikipediaIntro(title: title)
        }

        if let apiKey = Environment.get("XAI_API_KEY"), !apiKey.isEmpty, try await underDailyAILimit() {
            let prompt = Self.prompt(name: name, category: category, latitude: latitude, longitude: longitude,
                                     description: description, reference: reference)
            if let text = try await callXAI(apiKey: apiKey, prompt: prompt) {
                return Written(text: text, source: "ai", model: Self.model, wikipediaTitle: title)
            }
        }

        if let reference, !reference.isEmpty {
            return Written(text: Self.trim(reference, maxWords: Self.targetWords.upperBound), source: "wikipedia", model: nil, wikipediaTitle: title)
        }

        let basic: String
        if let description, !description.isEmpty {
            basic = "This is \(name), \(description.prefix(1).lowercased())\(description.dropFirst())."
        } else {
            basic = "This is \(name), a \(category.lowercased()) worth a look as you pass."
        }
        return Written(text: basic, source: "basic", model: nil, wikipediaTitle: title)
    }

    static var model: String { Environment.get("XAI_MODEL") ?? "grok-4" }

    private func underDailyAILimit() async throws -> Bool {
        let limit = Environment.get("AI_DAILY_LIMIT").flatMap(Int.init) ?? 100
        let startOfDay = Calendar(identifier: .gregorian).startOfDay(for: Date())
        let today = try await AICall.query(on: request.db).filter(\.$createdAt >= startOfDay).count()
        return today < limit
    }

    // MARK: xAI

    private struct ChatRequest: Content {
        struct Message: Content { let role: String; let content: String }
        let model: String
        let messages: [Message]
        let max_tokens: Int
        let temperature: Double
    }

    private struct ChatResponse: Content {
        struct Choice: Content {
            struct Message: Content { let content: String? }
            let message: Message
        }
        struct Usage: Content { let prompt_tokens: Int?; let completion_tokens: Int? }
        let choices: [Choice]
        let usage: Usage?
    }

    private func callXAI(apiKey: String, prompt: String) async throws -> String? {
        let body = ChatRequest(
            model: Self.model,
            messages: [
                .init(role: "system", content: "You are an expert tour guide with deep, careful knowledge of history, culture and geography."),
                .init(role: "user", content: prompt),
            ],
            max_tokens: 450,
            temperature: 0.7
        )

        var text: String?
        var inputTokens = 0
        var outputTokens = 0
        do {
            let response = try await request.client.post("https://api.x.ai/v1/chat/completions") { outgoing in
                outgoing.headers.bearerAuthorization = BearerAuthorization(token: apiKey)
                try outgoing.content.encode(body, as: .json)
            }
            if response.status == .ok {
                let decoded = try response.content.decode(ChatResponse.self)
                inputTokens = decoded.usage?.prompt_tokens ?? 0
                outputTokens = decoded.usage?.completion_tokens ?? 0
                let cleaned = decoded.choices.first?.message.content?
                    .replacingOccurrences(of: "*", with: "")
                    .replacingOccurrences(of: "#", with: "")
                    .trimmingCharacters(in: .whitespacesAndNewlines)
                if let cleaned, !cleaned.isEmpty { text = cleaned }
            } else {
                request.logger.warning("xAI returned \(response.status.code)")
            }
        } catch {
            request.logger.warning("xAI call failed: \(error)")
        }

        // Every attempt counts toward the daily cap, successful or not.
        try await AICall(app: roadTripApp, purpose: "story", model: Self.model,
                         inputTokens: inputTokens, outputTokens: outputTokens, succeeded: text != nil)
            .create(on: request.db)
        return text
    }

    /// Same rules as the iOS app's `StandardNarrationProvider.prompt`.
    static func prompt(name: String, category: String, latitude: Double, longitude: Double,
                       description: String?, reference: String?) -> String {
        var lines = [
            "Write the spoken narration for a drive-by audio tour about one place.",
            "The same text is replayed to every traveler, so it must stand alone:",
            "- Do not greet the listener or use their name.",
            "- Do not mention left or right, direction of travel, distances, time of day, or other stops on a trip.",
            "- Start directly with the most interesting thing about the place.",
            "- \(targetWords.lowerBound)–\(targetWords.upperBound) words, warm and vivid, suitable for text-to-speech: plain sentences, no lists, headings, emoji or stage directions.",
            "- Be factually careful. If you are unsure about a fact, leave it out.",
            "",
            "Place: \(name)",
            "Category: \(category)",
            String(format: "Approximate location: %.4f, %.4f", latitude, longitude),
        ]
        if let description, !description.isEmpty { lines.append("Short description: \(description)") }
        if let reference, !reference.isEmpty {
            lines.append("")
            lines.append("Reference (Wikipedia), use it to stay accurate:")
            lines.append(String(reference.prefix(2_500)))
        }
        return lines.joined(separator: "\n")
    }

    static func trim(_ text: String, maxWords: Int) -> String {
        let words = text.split(whereSeparator: { $0.isWhitespace })
        guard words.count > maxWords else { return text.trimmingCharacters(in: .whitespacesAndNewlines) }
        let cut = words.prefix(maxWords).joined(separator: " ")
        if let lastStop = cut.lastIndex(of: "."), cut.distance(from: cut.startIndex, to: lastStop) > cut.count / 2 {
            return String(cut[...lastStop])
        }
        return cut + "…"
    }

    // MARK: Wikipedia

    private func wikipediaJSON(_ query: [String: String]) async -> [String: Any]? {
        var components = URLComponents(string: "https://en.wikipedia.org/w/api.php")!
        components.queryItems = (["action": "query", "format": "json"].merging(query) { $1 })
            .map { URLQueryItem(name: $0.key, value: $0.value) }
        guard let url = components.url?.absoluteString,
              let response = try? await request.client.get(URI(string: url), headers: ["User-Agent": "CentralAPI/1.0 (AI Road Trip Tours)"]),
              response.status == .ok,
              let buffer = response.body else { return nil }
        let data = Data(String(buffer: buffer).utf8)
        return (try? JSONSerialization.jsonObject(with: data)) as? [String: Any]
    }

    private func searchWikipediaTitle(name: String, latitude: Double, longitude: Double) async -> String? {
        guard let json = await wikipediaJSON([
            "list": "geosearch", "gscoord": "\(latitude)|\(longitude)", "gsradius": "1000", "gslimit": "20",
        ]),
              let query = json["query"] as? [String: Any],
              let results = query["geosearch"] as? [[String: Any]] else { return nil }
        let wanted = PlaceName.normalize(name)
        for result in results {
            guard let title = result["title"] as? String else { continue }
            let candidate = PlaceName.normalize(title)
            if candidate == wanted || candidate.hasPrefix(wanted + " ") || wanted.hasPrefix(candidate + " ") {
                return title
            }
        }
        return nil
    }

    private func wikipediaIntro(title: String) async -> String? {
        guard let json = await wikipediaJSON([
            "prop": "extracts", "exintro": "1", "explaintext": "1", "redirects": "1", "titles": title,
        ]),
              let query = json["query"] as? [String: Any],
              let pages = query["pages"] as? [String: Any],
              let page = pages.values.first as? [String: Any],
              let extract = (page["extract"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines),
              !extract.isEmpty else { return nil }
        return extract
    }
}
