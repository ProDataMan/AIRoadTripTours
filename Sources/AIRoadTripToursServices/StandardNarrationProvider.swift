import Foundation
import AIRoadTripToursCore

/// Gets the reusable standard narration for a place: from the saved store when it exists,
/// otherwise writes it once (xAI Grok grounded on Wikipedia, or Wikipedia alone when no
/// xAI key is configured) and saves it so no later trip has to generate it again.
@available(iOS 17.0, macOS 14.0, *)
public actor StandardNarrationProvider {

    private let store: any StandardNarrationStore
    private let xai: XAIService
    private let urlSession: URLSession
    private var inFlight: [POIKey: Task<StandardPOINarration, Never>] = [:]

    /// Target length of a standard narration, in words (roughly 45–70 seconds spoken).
    public static let targetWords = 110...170

    public init(
        store: any StandardNarrationStore = FileStandardNarrationStore(),
        xai: XAIService = XAIService(),
        urlSession: URLSession = .shared
    ) {
        self.store = store
        self.xai = xai
        self.urlSession = urlSession
    }

    /// The saved narration, if one exists. Never generates.
    public func saved(for poi: POI) async -> StandardPOINarration? {
        await store.narration(for: poi)
    }

    /// The saved narration, or a newly written and saved one.
    ///
    /// A saved `.basic` narration is upgraded when a better source has become available.
    public func narration(for poi: POI) async -> StandardPOINarration {
        if let existing = await store.narration(for: poi), existing.source != .basic {
            return existing
        }

        let key = POIKey(poi: poi)
        if let running = inFlight[key] { return await running.value }

        let task = Task { await self.generateAndSave(poi) }
        inFlight[key] = task
        let result = await task.value
        inFlight[key] = nil
        return result
    }

    /// Call when a narration has actually been played to a listener.
    public func recordPlayback(of narration: StandardPOINarration) async {
        await store.recordUse(of: narration.id)
        if CentralAPIClient.Settings.isConfigured, CentralAPIClient.Settings.hasToken {
            await CentralAPIClient.shared.recordStoryPlay(id: narration.id)
        }
    }

    // MARK: - Generation

    private func generateAndSave(_ poi: POI) async -> StandardPOINarration {
        // Shared server first: a story written once for any user is reused by everyone.
        if CentralAPIClient.Settings.isConfigured, CentralAPIClient.Settings.hasToken,
           let story = try? await CentralAPIClient.shared.resolveStory(for: poi) {
            let source: StandardPOINarration.Source
            switch story.source {
            case "ai": source = .ai
            case "wikipedia", "client": source = .wikipedia
            default: source = .basic
            }
            // Keep the server's id so plays can be counted on the server.
            let shared = StandardPOINarration(id: story.id, poi: poi, text: story.text, source: source, model: story.model)
            try? await store.save(shared)
            return shared
        }

        let reference = await wikipediaIntro(for: poi)

        var narration: StandardPOINarration
        if ServiceConfiguration.isXAIConfigured,
           let text = try? await xai.generateCompletion(prompt: Self.prompt(for: poi, reference: reference), maxTokens: 450),
           !text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            narration = StandardPOINarration(poi: poi, text: Self.clean(text), source: .ai, model: "grok-4")
        } else if let reference, !reference.isEmpty {
            narration = StandardPOINarration(poi: poi, text: Self.trim(reference, maxWords: Self.targetWords.upperBound), source: .wikipedia)
        } else {
            narration = StandardPOINarration(poi: poi, text: Self.basicText(for: poi), source: .basic)
        }

        // Keep the existing record's identity and usage history when upgrading a basic narration.
        if let existing = await store.narration(for: poi) {
            narration = StandardPOINarration(
                id: existing.id,
                poi: poi,
                text: narration.text,
                source: narration.source,
                model: narration.model,
                createdAt: Date(),
                usageCount: existing.usageCount,
                lastUsedAt: existing.lastUsedAt
            )
        }

        try? await store.save(narration)
        return narration
    }

    /// Direction-neutral prompt: the text must work for every traveler, so it may not
    /// refer to the trip, the direction of travel or other stops.
    static func prompt(for poi: POI, reference: String?) -> String {
        var lines = [
            "Write the spoken narration for a drive-by audio tour about one place.",
            "The same text is replayed to every traveler, so it must stand alone:",
            "- Do not greet the listener or use their name.",
            "- Do not mention left or right, direction of travel, distances, time of day, or other stops on a trip.",
            "- Start directly with the most interesting thing about the place.",
            "- \(targetWords.lowerBound)–\(targetWords.upperBound) words, warm and vivid, suitable for text-to-speech: plain sentences, no lists, headings, emoji or stage directions.",
            "- Be factually careful. If you are unsure about a fact, leave it out.",
            "",
            "Place: \(poi.name)",
            "Category: \(poi.category.rawValue)",
            String(format: "Approximate location: %.4f, %.4f", poi.location.latitude, poi.location.longitude),
        ]
        if let description = poi.description, !description.isEmpty {
            lines.append("Short description: \(description)")
        }
        if let reference, !reference.isEmpty {
            lines.append("")
            lines.append("Reference (Wikipedia), use it to stay accurate:")
            lines.append(String(reference.prefix(2_500)))
        }
        return lines.joined(separator: "\n")
    }

    static func basicText(for poi: POI) -> String {
        if let description = poi.description, !description.isEmpty {
            return "This is \(poi.name), \(description.prefix(1).lowercased())\(description.dropFirst())."
        }
        return "This is \(poi.name), a \(poi.category.rawValue.lowercased()) worth a look as you pass."
    }

    static func clean(_ text: String) -> String {
        text
            .replacingOccurrences(of: "*", with: "")
            .replacingOccurrences(of: "#", with: "")
            .trimmingCharacters(in: .whitespacesAndNewlines)
    }

    /// Cuts text to at most `maxWords`, ending on a full sentence where possible.
    static func trim(_ text: String, maxWords: Int) -> String {
        let words = text.split(whereSeparator: { $0.isWhitespace })
        guard words.count > maxWords else { return text.trimmingCharacters(in: .whitespacesAndNewlines) }
        let cut = words.prefix(maxWords).joined(separator: " ")
        if let lastStop = cut.lastIndex(of: "."), cut.distance(from: cut.startIndex, to: lastStop) > cut.count / 2 {
            return String(cut[...lastStop])
        }
        return cut + "…"
    }

    // MARK: - Wikipedia

    /// Introduction of the place's Wikipedia article, if one can be matched with confidence.
    private func wikipediaIntro(for poi: POI) async -> String? {
        let title: String
        if let known = poi.wikipediaTitle {
            title = known
        } else if let found = await searchTitle(for: poi) {
            title = found
        } else {
            return nil
        }
        return await fetchIntro(title: title)
    }

    /// Finds an article for a POI that did not come from Wikipedia. Only accepts a title that
    /// clearly names the same place, so a generic name ("City Park") does not pull in the wrong article.
    private func searchTitle(for poi: POI) async -> String? {
        var components = URLComponents(string: "https://en.wikipedia.org/w/api.php")!
        components.queryItems = [
            URLQueryItem(name: "action", value: "query"),
            URLQueryItem(name: "format", value: "json"),
            URLQueryItem(name: "list", value: "geosearch"),
            URLQueryItem(name: "gscoord", value: "\(poi.location.latitude)|\(poi.location.longitude)"),
            URLQueryItem(name: "gsradius", value: "1000"),
            URLQueryItem(name: "gslimit", value: "20"),
        ]
        guard let url = components.url,
              let json = await getJSON(url),
              let query = json["query"] as? [String: Any],
              let results = query["geosearch"] as? [[String: Any]] else { return nil }

        let wanted = POIKey(poi: poi).normalizedName
        for result in results {
            guard let title = result["title"] as? String else { continue }
            let candidate = POIKey(name: title).normalizedName
            if candidate == wanted || candidate.hasPrefix(wanted + " ") || wanted.hasPrefix(candidate + " ") {
                return title
            }
        }
        return nil
    }

    private func fetchIntro(title: String) async -> String? {
        var components = URLComponents(string: "https://en.wikipedia.org/w/api.php")!
        components.queryItems = [
            URLQueryItem(name: "action", value: "query"),
            URLQueryItem(name: "format", value: "json"),
            URLQueryItem(name: "prop", value: "extracts"),
            URLQueryItem(name: "exintro", value: "1"),
            URLQueryItem(name: "explaintext", value: "1"),
            URLQueryItem(name: "redirects", value: "1"),
            URLQueryItem(name: "titles", value: title),
        ]
        guard let url = components.url,
              let json = await getJSON(url),
              let query = json["query"] as? [String: Any],
              let pages = query["pages"] as? [String: Any],
              let page = pages.values.first as? [String: Any],
              let extract = page["extract"] as? String else { return nil }
        let text = extract.trimmingCharacters(in: .whitespacesAndNewlines)
        return text.isEmpty ? nil : text
    }

    private func getJSON(_ url: URL) async -> [String: Any]? {
        var request = URLRequest(url: url)
        request.addValue("AIRoadTripTours/1.0 (drive-by tours)", forHTTPHeaderField: "User-Agent")
        guard let result = try? await urlSession.data(for: request),
              let http = result.1 as? HTTPURLResponse, (200...299).contains(http.statusCode) else { return nil }
        return (try? JSONSerialization.jsonObject(with: result.0)) as? [String: Any]
    }
}
