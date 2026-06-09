import Foundation

/// Pricing configuration for AI models used in narration generation.
///
/// Prices are in USD per million tokens (input/output).
/// Based on xAI pricing as of 2025.
public struct AIModelPricing: Codable, Hashable, Sendable {
    public let modelName: String
    public let inputPricePerMillionTokens: Double
    public let outputPricePerMillionTokens: Double

    public init(
        modelName: String,
        inputPricePerMillionTokens: Double,
        outputPricePerMillionTokens: Double
    ) {
        self.modelName = modelName
        self.inputPricePerMillionTokens = inputPricePerMillionTokens
        self.outputPricePerMillionTokens = outputPricePerMillionTokens
    }

    /// Calculates cost in USD for given token usage.
    public func calculateCost(inputTokens: Int, outputTokens: Int) -> Double {
        let inputCost = Double(inputTokens) / 1_000_000.0 * inputPricePerMillionTokens
        let outputCost = Double(outputTokens) / 1_000_000.0 * outputPricePerMillionTokens
        return inputCost + outputCost
    }

    /// Standard pricing configurations for xAI models.
    public static let models: [String: AIModelPricing] = [
        "grok-beta": AIModelPricing(
            modelName: "grok-beta",
            inputPricePerMillionTokens: 5.00,  // $5 per 1M input tokens
            outputPricePerMillionTokens: 15.00 // $15 per 1M output tokens
        ),
        "grok-2-latest": AIModelPricing(
            modelName: "grok-2-latest",
            inputPricePerMillionTokens: 5.00,
            outputPricePerMillionTokens: 15.00
        ),
        "grok-2-1212": AIModelPricing(
            modelName: "grok-2-1212",
            inputPricePerMillionTokens: 2.00,  // Cheaper model
            outputPricePerMillionTokens: 10.00
        )
    ]

    /// Gets pricing for a specific model, returns grok-beta pricing as default.
    public static func getPricing(for modelName: String) -> AIModelPricing {
        models[modelName] ?? models["grok-beta"]!
    }
}

/// Result from AI generation including token usage for cost calculation.
public struct AIGenerationResult: Sendable {
    public let text: String
    public let inputTokens: Int
    public let outputTokens: Int
    public let modelUsed: String
    public let durationSeconds: TimeInterval

    public init(
        text: String,
        inputTokens: Int,
        outputTokens: Int,
        modelUsed: String,
        durationSeconds: TimeInterval
    ) {
        self.text = text
        self.inputTokens = inputTokens
        self.outputTokens = outputTokens
        self.modelUsed = modelUsed
        self.durationSeconds = durationSeconds
    }

    /// Calculates cost for this generation.
    public var cost: Double {
        AIModelPricing.getPricing(for: modelUsed).calculateCost(
            inputTokens: inputTokens,
            outputTokens: outputTokens
        )
    }
}
