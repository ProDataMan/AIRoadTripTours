import Foundation
import AIRoadTripToursCore

/// xAI (Grok) service for generating AI narrations and descriptions.
///
/// Uses Grok-4 model for high-quality, contextual content generation.
/// Model: grok-4
/// Temperature: 0.8 (higher creativity for engaging narratives)
@available(iOS 17.0, macOS 14.0, *)
public actor XAIService {

    private let apiKey: String
    private let baseURL = "https://api.x.ai/v1"
    private let session: URLSession

    public init(apiKey: String = ServiceConfiguration.xaiAPIKey) {
        self.apiKey = apiKey
        self.session = URLSession.shared
    }

    // MARK: - Public Methods

    /// Generates a POI description using Grok-4.
    public func generatePOIDescription(for poi: POI) async throws -> String {
        let prompt = buildPOIDescriptionPrompt(poi: poi)
        return try await generateCompletion(prompt: prompt)
    }

    /// Generates a brief POI summary for tour overviews (10-15 seconds when spoken).
    /// This summary highlights key points without revealing everything - saves details for the full narration.
    public func generatePOISummary(
        for poi: POI,
        distanceFromPrevious: Double? = nil,
        distanceFromStart: Double? = nil,
        sequenceNumber: Int
    ) async throws -> String {
        let prompt = buildPOISummaryPrompt(
            poi: poi,
            distanceFromPrevious: distanceFromPrevious,
            distanceFromStart: distanceFromStart,
            sequenceNumber: sequenceNumber
        )
        return try await generateCompletion(prompt: prompt, maxTokens: 100)
    }

    /// Generates a detailed POI narration using Grok-4 (2-5 minutes when spoken).
    /// Includes history, establishment date, interesting facts, and stories.
    public func generatePOINarration(
        for poi: POI,
        previousPOIs: [POI] = [],
        userInterests: Set<UserInterest> = [],
        distanceFromPrevious: Double? = nil
    ) async throws -> String {
        let prompt = buildPOINarrationPrompt(
            poi: poi,
            previousPOIs: previousPOIs,
            userInterests: userInterests,
            distanceFromPrevious: distanceFromPrevious
        )
        return try await generateCompletion(prompt: prompt, maxTokens: 1500)
    }

    /// Generates a tour introduction using Grok-4.
    public func generateTourIntroduction(
        tourName: String?,
        pois: [POI],
        userInterests: Set<UserInterest> = []
    ) async throws -> String {
        let prompt = buildTourIntroductionPrompt(
            tourName: tourName,
            pois: pois,
            userInterests: userInterests
        )
        return try await generateCompletion(prompt: prompt)
    }

    /// Generates a POI teaser (10-15 second preview) using Grok-4.
    public func generatePOITeaser(for poi: POI, maxLength: Int = 200) async throws -> String {
        let prompt = buildPOITeaserPrompt(poi: poi, maxLength: maxLength)
        return try await generateCompletion(prompt: prompt)
    }

    /// Generates interesting facts about a POI using Grok-4.
    public func generatePOIFacts(for poi: POI, count: Int = 3) async throws -> [String] {
        let prompt = buildPOIFactsPrompt(poi: poi, count: count)
        let factsText = try await generateCompletion(prompt: prompt)

        // Parse facts from response
        let facts = factsText
            .components(separatedBy: "\n")
            .filter { !$0.trimmingCharacters(in: .whitespaces).isEmpty }
            .map { line in
                line.trimmingCharacters(in: .whitespaces)
                    .replacingOccurrences(of: "^[-•*]\\s*", with: "", options: .regularExpression)
                    .trimmingCharacters(in: .whitespaces)
            }
            .prefix(count)

        return Array(facts)
    }

    // MARK: - Private Helpers

    func generateCompletion(prompt: String, maxTokens: Int = 500) async throws -> String {
        guard ServiceConfiguration.isXAIConfigured else {
            throw XAIError.apiKeyNotConfigured
        }

        let request = XAIChatRequest(
            model: "grok-4",
            messages: [
                XAIMessage(
                    role: "system",
                    content: "You are an expert tour guide with deep knowledge of history, culture, and interesting facts about places around the world."
                ),
                XAIMessage(
                    role: "user",
                    content: prompt
                )
            ],
            temperature: 0.8,
            maxTokens: maxTokens
        )

        let url = URL(string: "\(baseURL)/chat/completions")!
        var urlRequest = URLRequest(url: url)
        urlRequest.httpMethod = "POST"
        urlRequest.setValue("application/json", forHTTPHeaderField: "Content-Type")
        urlRequest.setValue("Bearer \(apiKey)", forHTTPHeaderField: "Authorization")

        let encoder = JSONEncoder()
        urlRequest.httpBody = try encoder.encode(request)

        let (data, response) = try await session.data(for: urlRequest)

        guard let httpResponse = response as? HTTPURLResponse else {
            throw XAIError.networkError("Invalid response")
        }

        guard httpResponse.statusCode == 200 else {
            let errorMessage = String(data: data, encoding: .utf8) ?? "Unknown error"

            // Detect specific error types
            if errorMessage.contains("does not have permissions") ||
               errorMessage.contains("no credits") ||
               errorMessage.contains("no licenses") {
                throw XAIError.billingRequired
            } else if httpResponse.statusCode == 401 {
                throw XAIError.authenticationFailed
            } else if httpResponse.statusCode == 403 {
                throw XAIError.accessForbidden
            } else if httpResponse.statusCode == 429 {
                throw XAIError.rateLimitExceeded
            }

            throw XAIError.apiError(httpResponse.statusCode, errorMessage)
        }

        let decoder = JSONDecoder()
        let chatResponse = try decoder.decode(XAIChatResponse.self, from: data)

        guard let content = chatResponse.choices.first?.message.content else {
            throw XAIError.noContentGenerated
        }

        return content
    }

    // MARK: - Prompt Builders

    private func buildPOIDescriptionPrompt(poi: POI) -> String {
        """
        Generate a concise 2-3 sentence description for this location that would be useful for tourists:

        Location: \(poi.name)
        Category: \(poi.category.rawValue)

        Requirements:
        - Focus on what makes this place notable or worth visiting
        - Include historical significance, unique features, or key attractions
        - Keep it informative but engaging
        - 2-3 sentences maximum

        Generate the description:
        """
    }

    private func buildPOISummaryPrompt(
        poi: POI,
        distanceFromPrevious: Double?,
        distanceFromStart: Double?,
        sequenceNumber: Int
    ) -> String {
        var promptParts: [String] = []

        promptParts.append("You are a tour guide providing a brief preview of a stop on a road trip tour.")
        promptParts.append("")
        promptParts.append("Stop #\(sequenceNumber): \(poi.name)")
        promptParts.append("Category: \(poi.category.rawValue)")

        if let description = poi.description, !description.isEmpty {
            promptParts.append("Basic info: \(description)")
        }

        promptParts.append("")

        // Add distance context
        if let distPrev = distanceFromPrevious {
            promptParts.append(String(format: "Distance from previous stop: %.1f miles", distPrev))
        } else if let distStart = distanceFromStart {
            promptParts.append(String(format: "Distance from starting point: %.1f miles", distStart))
        }

        promptParts.append("")
        promptParts.append("CRITICAL REQUIREMENTS:")
        promptParts.append("- This is a BRIEF summary for a tour overview (10-15 seconds when spoken)")
        promptParts.append("- Include: Stop name, distance, and 1-2 KEY HIGHLIGHTS only")
        promptParts.append("- Maximum 50-60 words")
        promptParts.append("- DO NOT reveal everything - save interesting details for the full narration")
        promptParts.append("- Focus on what makes this stop unique or must-see")
        promptParts.append("- Be enthusiastic but concise")
        promptParts.append("")
        promptParts.append("Example: 'Stop 3 is the Golden Gate Bridge, about 15 miles ahead. This iconic suspension bridge opened in 1937 and was the longest in the world for nearly 30 years - we'll learn more about its fascinating construction as we approach.'")
        promptParts.append("")
        promptParts.append("Generate the brief summary:")

        return promptParts.joined(separator: "\n")
    }

    private func buildPOINarrationPrompt(
        poi: POI,
        previousPOIs: [POI],
        userInterests: Set<UserInterest>,
        distanceFromPrevious: Double?
    ) -> String {
        var promptParts: [String] = []

        promptParts.append("You are an engaging tour guide narrating a road trip. Generate an entertaining and engaging narration for this location.")
        promptParts.append("")
        promptParts.append("Location: \(poi.name)")
        promptParts.append("Category: \(poi.category.rawValue)")

        if let description = poi.description {
            promptParts.append("Description: \(description)")
        }

        promptParts.append("")

        if !previousPOIs.isEmpty {
            promptParts.append("Previous stops on this tour:")
            previousPOIs.suffix(2).forEach { prevPOI in
                promptParts.append("- \(prevPOI.name)")
            }
            promptParts.append("")
        }

        if !userInterests.isEmpty {
            let interests = userInterests.map { $0.name }.joined(separator: ", ")
            promptParts.append("Focus on aspects related to: \(interests)")
            promptParts.append("")
        }

        if let distance = distanceFromPrevious {
            promptParts.append(String(format: "We've traveled %.1f miles to reach this location.", distance))
            promptParts.append("")
        }

        promptParts.append("Requirements:")
        promptParts.append("- This is a DETAILED 2-5 minute narration (400-750 words)")
        promptParts.append("- Include the history of this place and when it was established")
        promptParts.append("- Explain why it's interesting and what makes it significant")
        promptParts.append("- Share 3-5 fascinating facts or stories about this location")
        promptParts.append("- Speak in present tense as if you're at the location")
        promptParts.append("- Make it sound natural and engaging for audio playback")
        promptParts.append("- Include historical context, cultural significance, and unique features")
        promptParts.append("- DO NOT repeat information from the tour summary - this is the full deep dive")
        promptParts.append("- End with a smooth transition hint to the next part of the journey")
        promptParts.append("")
        promptParts.append("Generate the detailed narration:")

        return promptParts.joined(separator: "\n")
    }

    private func buildTourIntroductionPrompt(
        tourName: String?,
        pois: [POI],
        userInterests: Set<UserInterest>
    ) -> String {
        var promptParts: [String] = []

        promptParts.append("You are an enthusiastic tour guide starting a road trip adventure. Generate a welcoming introduction for this tour.")
        promptParts.append("")

        if let name = tourName {
            promptParts.append("Tour Name: \(name)")
        }

        promptParts.append("Number of stops: \(pois.count)")
        promptParts.append("")
        promptParts.append("Tour stops:")

        pois.enumerated().forEach { index, poi in
            promptParts.append("\(index + 1). \(poi.name) (\(poi.category.rawValue))")
        }

        promptParts.append("")

        if !userInterests.isEmpty {
            let interests = userInterests.map { $0.name }.joined(separator: ", ")
            promptParts.append("User interests: \(interests)")
            promptParts.append("")
        }

        promptParts.append("Requirements:")
        promptParts.append("- Keep it brief (50-100 words)")
        promptParts.append("- Sound enthusiastic and welcoming")
        promptParts.append("- Mention the highlights of the tour")
        promptParts.append("- Create excitement for what's ahead")
        promptParts.append("")
        promptParts.append("Generate the introduction:")

        return promptParts.joined(separator: "\n")
    }

    private func buildPOITeaserPrompt(poi: POI, maxLength: Int) -> String {
        // Category-specific intro hooks
        let introHooks: [String]
        switch poi.category {
        case .museum, .attraction:
            introHooks = [
                "Step into a world of",
                "Discover the incredible story of",
                "This treasure trove of history holds",
                "Prepare to be amazed by"
            ]
        case .park, .hiking, .scenic:
            introHooks = [
                "Nature lovers, get ready for",
                "This stunning natural wonder features",
                "Escape into the beauty of",
                "You won't believe what nature created here"
            ]
        case .restaurant, .cafe:
            introHooks = [
                "Foodies, this is your paradise",
                "Taste the flavors that made",
                "Your taste buds are about to experience",
                "This culinary gem is famous for"
            ]
        case .historicSite:
            introHooks = [
                "History comes alive at",
                "Walk in the footsteps of",
                "This legendary place witnessed",
                "The fascinating history of"
            ]
        case .shopping:
            introHooks = [
                "Shopaholics, prepare yourselves for",
                "This retail destination is known for",
                "Discover unique treasures at",
                "You'll find something special at"
            ]
        case .entertainment:
            introHooks = [
                "Entertainment awaits at",
                "Get ready for an unforgettable experience at",
                "This venue has hosted",
                "Prepare to be entertained by"
            ]
        default:
            introHooks = [
                "Here's something special:",
                "You're going to love",
                "Get ready to explore",
                "This remarkable place offers"
            ]
        }

        let selectedHook = introHooks.randomElement() ?? introHooks[0]

        var promptParts: [String] = []

        promptParts.append("You are an enthusiastic tour guide creating a 10-15 second audio preview for this specific location.")
        promptParts.append("")
        promptParts.append("Location: \(poi.name)")
        promptParts.append("Category: \(poi.category.rawValue)")

        if let description = poi.description {
            promptParts.append("Description: \(description)")
        }

        promptParts.append("")
        promptParts.append("CRITICAL REQUIREMENTS:")
        promptParts.append("- Start with: \"\(selectedHook)\"")
        promptParts.append("- Then add 1-2 SPECIFIC, UNIQUE facts about \(poi.name)")
        promptParts.append("- Maximum \(maxLength) characters total")
        promptParts.append("- Be enthusiastic and conversational")
        promptParts.append("- DO NOT use generic phrases like:")
        promptParts.append("  * 'worth exploring'")
        promptParts.append("  * 'let's see what's interesting'")
        promptParts.append("  * 'a great place to visit'")
        promptParts.append("  * 'you won't want to miss this'")
        promptParts.append("- Instead, mention SPECIFIC things like:")
        promptParts.append("  * Historical events that happened here")
        promptParts.append("  * Famous people or things associated with it")
        promptParts.append("  * Unique architectural or natural features")
        promptParts.append("  * What makes THIS location different from others")
        promptParts.append("- End naturally, don't add filler")
        promptParts.append("")
        promptParts.append("Example good response: \"Discover the incredible story of Lincoln Park - this 1,200 acre urban oasis was actually built on top of a cemetery in the 1860s, and today it's home to the free Lincoln Park Zoo, one of the oldest in North America!\"")
        promptParts.append("")
        promptParts.append("Example bad response: \"Lincoln Park is a park worth exploring with lots of green space.\"")
        promptParts.append("")
        promptParts.append("Now generate a SPECIFIC, UNIQUE preview for \(poi.name):")

        return promptParts.joined(separator: "\n")
    }

    private func buildPOIFactsPrompt(poi: POI, count: Int) -> String {
        var promptParts: [String] = []

        promptParts.append("Generate \(count) interesting facts about this location:")
        promptParts.append("")
        promptParts.append("Location: \(poi.name)")
        promptParts.append("Category: \(poi.category.rawValue)")

        if let description = poi.description {
            promptParts.append("Description: \(description)")
        }

        promptParts.append("")
        promptParts.append("Requirements:")
        promptParts.append("- Each fact should be 1-2 sentences")
        promptParts.append("- Focus on unique or lesser-known information")
        promptParts.append("- Make them engaging and memorable")
        promptParts.append("- Format as a simple list (one fact per line)")
        promptParts.append("")
        promptParts.append("Generate the facts:")

        return promptParts.joined(separator: "\n")
    }
}

// MARK: - Data Models

private struct XAIChatRequest: Codable {
    let model: String
    let messages: [XAIMessage]
    let temperature: Double
    let maxTokens: Int

    enum CodingKeys: String, CodingKey {
        case model
        case messages
        case temperature
        case maxTokens = "max_tokens"
    }
}

private struct XAIMessage: Codable {
    let role: String
    let content: String
}

private struct XAIChatResponse: Codable {
    let choices: [XAIChoice]
}

private struct XAIChoice: Codable {
    let message: XAIMessage
}

// MARK: - Errors

public enum XAIError: Error, LocalizedError {
    case apiKeyNotConfigured
    case networkError(String)
    case billingRequired
    case authenticationFailed
    case accessForbidden
    case rateLimitExceeded
    case apiError(Int, String)
    case noContentGenerated

    public var errorDescription: String? {
        switch self {
        case .apiKeyNotConfigured:
            return "xAI API key is not configured. Add XAI_API_KEY to .env file."
        case .networkError(let message):
            return "Network error: \(message)"
        case .billingRequired:
            return "xAI account needs credits or licenses. Visit https://console.x.ai to add billing."
        case .authenticationFailed:
            return "xAI API authentication failed. Check your API key."
        case .accessForbidden:
            return "xAI API access forbidden. Check permissions and billing."
        case .rateLimitExceeded:
            return "xAI API rate limit exceeded. Try again later."
        case .apiError(let code, let message):
            return "xAI API error (\(code)): \(message)"
        case .noContentGenerated:
            return "No content generated from xAI API."
        }
    }
}
