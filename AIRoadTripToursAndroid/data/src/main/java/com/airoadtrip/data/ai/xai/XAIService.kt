package com.airoadtrip.data.ai.xai

import com.airoadtrip.core.models.AIGenerationResult
import com.airoadtrip.core.models.APIService
import com.airoadtrip.core.models.POI
import com.airoadtrip.core.models.UsageOperation
import com.airoadtrip.core.utils.Result
import com.airoadtrip.data.ai.AICompletionCache
import com.airoadtrip.data.ai.AIException
import com.airoadtrip.domain.repository.AIContext
import com.airoadtrip.domain.repository.AIService
import com.airoadtrip.domain.repository.AIStyle
import javax.inject.Inject
import javax.inject.Singleton

/**
 * xAI (Grok) implementation of AIService.
 *
 * Every call goes through [AICompletionCache]: short, POI-scoped prompts are answered
 * from the prompt cache when an identical prompt was answered before, and every real
 * call is recorded in the usage ledger with its token cost.
 *
 * Temperature: 0.8 (higher creativity for engaging narratives)
 */
@Singleton
class XAIService @Inject constructor(
    private val api: XAIApi,
    private val completionCache: AICompletionCache
) : AIService {

    override suspend fun generatePOIDescription(poi: POI): Result<String> {
        return try {
            val prompt = buildPOIDescriptionPrompt(poi)
            val description = generateCompletion(prompt, operation = UsageOperation.AI_POI_DESCRIPTION, poiId = poi.id)
            Result.success(description)
        } catch (e: Exception) {
            Result.error(AIException("Failed to generate POI description: ${e.message}", e))
        }
    }

    override suspend fun generatePOINarration(
        poi: POI,
        context: AIContext,
        style: AIStyle
    ): Result<String> {
        return try {
            val prompt = buildPOINarrationPrompt(poi, context, style)
            val narration = generateCompletion(
                prompt,
                maxTokens = 1500,
                operation = UsageOperation.AI_POI_NARRATION,
                poiId = poi.id
            )
            Result.success(narration)
        } catch (e: Exception) {
            Result.error(AIException("Failed to generate POI narration: ${e.message}", e))
        }
    }

    override suspend fun generateTourIntroduction(
        tourName: String?,
        pois: List<POI>,
        userInterests: List<String>?
    ): Result<String> {
        return try {
            val prompt = buildTourIntroductionPrompt(tourName, pois, userInterests)
            val introduction = generateCompletion(prompt, operation = UsageOperation.AI_TOUR_INTRO)
            Result.success(introduction)
        } catch (e: Exception) {
            Result.error(AIException("Failed to generate tour introduction: ${e.message}", e))
        }
    }

    override suspend fun generatePOITeaser(
        poi: POI,
        maxLength: Int
    ): Result<String> {
        return try {
            val prompt = buildPOITeaserPrompt(poi, maxLength)
            val teaser = generateCompletion(prompt, operation = UsageOperation.AI_POI_TEASER, poiId = poi.id)
            Result.success(teaser)
        } catch (e: Exception) {
            Result.error(AIException("Failed to generate POI teaser: ${e.message}", e))
        }
    }

    override suspend fun generatePOISummary(
        poi: POI,
        distanceFromPrevious: Double?,
        distanceFromStart: Double?,
        sequenceNumber: Int
    ): Result<String> {
        return try {
            val prompt = buildPOISummaryPrompt(poi, distanceFromPrevious, distanceFromStart, sequenceNumber)
            val summary = generateCompletion(
                prompt,
                maxTokens = 100,
                operation = UsageOperation.AI_POI_SUMMARY,
                poiId = poi.id
            )
            Result.success(summary)
        } catch (e: Exception) {
            Result.error(AIException("Failed to generate POI summary: ${e.message}", e))
        }
    }

    override suspend fun generatePOIFacts(
        poi: POI,
        count: Int
    ): Result<List<String>> {
        return try {
            val prompt = buildPOIFactsPrompt(poi, count)
            val factsText = generateCompletion(prompt, operation = UsageOperation.AI_POI_FACTS, poiId = poi.id)
            val facts = factsText.split("\n")
                .filter { it.isNotBlank() }
                .map { it.trim().removePrefix("-").removePrefix("•").trim() }
                .take(count)
            Result.success(facts)
        } catch (e: Exception) {
            Result.error(AIException("Failed to generate POI facts: ${e.message}", e))
        }
    }

    // MARK: - Cost-Tracking Methods with Token Usage

    override suspend fun generatePOISummaryWithUsage(
        poi: POI,
        distanceFromPrevious: Double?,
        distanceFromStart: Double?,
        sequenceNumber: Int
    ): Result<AIGenerationResult> {
        val prompt = buildPOISummaryPrompt(poi, distanceFromPrevious, distanceFromStart, sequenceNumber)
        return completeWithUsage(prompt, 100, UsageOperation.AI_POI_SUMMARY, poi.id)
    }

    override suspend fun generatePOINarrationWithUsage(
        poi: POI,
        context: AIContext,
        style: AIStyle
    ): Result<AIGenerationResult> {
        val prompt = buildPOINarrationPrompt(poi, context, style)
        return completeWithUsage(prompt, 1500, UsageOperation.AI_POI_NARRATION, poi.id)
    }

    override suspend fun generateCompletionWithUsage(
        prompt: String,
        maxTokens: Int
    ): Result<AIGenerationResult> {
        return completeWithUsage(prompt, maxTokens, UsageOperation.AI_COMPLETION, null)
    }

    override suspend fun generateCompletionWithUsage(
        prompt: String,
        maxTokens: Int,
        operation: String,
        poiId: String?
    ): Result<AIGenerationResult> {
        return completeWithUsage(prompt, maxTokens, operation, poiId)
    }

    /**
     * Uncached completion that returns token usage; recorded in the usage ledger.
     * Callers that need usage data cache the result themselves (e.g. POINarration).
     */
    private suspend fun completeWithUsage(
        prompt: String,
        maxTokens: Int,
        operation: String,
        poiId: String?
    ): Result<AIGenerationResult> {
        return try {
            Result.success(
                completionCache.record(operation, APIService.XAI_API, poiId) {
                    requestCompletion(prompt, maxTokens)
                }
            )
        } catch (e: AIException) {
            Result.error(e)
        } catch (e: Exception) {
            Result.error(AIException("xAI API call with usage failed: ${e.message ?: "Unknown error"}", e))
        }
    }

    /**
     * Builds a prompt for POI description generation.
     */
    private fun buildPOIDescriptionPrompt(poi: POI): String {
        return buildString {
            appendLine("Generate a concise 2-3 sentence description for this location that would be useful for tourists:")
            appendLine()
            appendLine("Location: ${poi.name}")
            appendLine("Category: ${poi.category.displayName}")
            appendLine()
            appendLine("Requirements:")
            appendLine("- Focus on what makes this place notable or worth visiting")
            appendLine("- Include historical significance, unique features, or key attractions")
            appendLine("- Keep it informative but engaging")
            appendLine("- 2-3 sentences maximum")
            appendLine()
            appendLine("Generate the description:")
        }
    }

    /**
     * Builds a prompt for POI summary generation (tour overview).
     */
    private fun buildPOISummaryPrompt(
        poi: POI,
        distanceFromPrevious: Double?,
        distanceFromStart: Double?,
        sequenceNumber: Int
    ): String {
        return buildString {
            appendLine("You are a tour guide providing a brief preview of a stop on a road trip tour.")
            appendLine()
            appendLine("Stop #$sequenceNumber: ${poi.name}")
            appendLine("Category: ${poi.category.displayName}")

            poi.description?.let {
                if (it.isNotBlank()) {
                    appendLine("Basic info: $it")
                }
            }

            appendLine()

            // Add distance context
            when {
                distanceFromPrevious != null -> {
                    appendLine("Distance from previous stop: %.1f miles".format(distanceFromPrevious))
                }
                distanceFromStart != null -> {
                    appendLine("Distance from starting point: %.1f miles".format(distanceFromStart))
                }
            }

            appendLine()
            appendLine("CRITICAL REQUIREMENTS:")
            appendLine("- This is a BRIEF summary for a tour overview (10-15 seconds when spoken)")
            appendLine("- Include: Stop name, distance, and 1-2 KEY HIGHLIGHTS only")
            appendLine("- Maximum 50-60 words")
            appendLine("- DO NOT reveal everything - save interesting details for the full narration")
            appendLine("- Focus on what makes this stop unique or must-see")
            appendLine("- Be enthusiastic but concise")
            appendLine()
            appendLine("Example: 'Stop 3 is the Golden Gate Bridge, about 15 miles ahead. This iconic suspension bridge opened in 1937 and was the longest in the world for nearly 30 years - we'll learn more about its fascinating construction as we approach.'")
            appendLine()
            appendLine("Generate the brief summary:")
        }
    }

    /**
     * Builds a prompt for POI narration generation.
     */
    private fun buildPOINarrationPrompt(
        poi: POI,
        context: AIContext,
        style: AIStyle
    ): String {
        val styleDescription = when (style) {
            AIStyle.EDUCATIONAL -> "educational and informative, focusing on historical facts and cultural significance"
            AIStyle.ENTERTAINING -> "entertaining and engaging, with interesting stories and anecdotes"
            AIStyle.BRIEF -> "brief and concise, highlighting only the most important details"
            AIStyle.CONVERSATIONAL -> "conversational and friendly, as if talking to a friend"
        }

        return buildString {
            appendLine("You are an engaging tour guide narrating a road trip. Generate a $styleDescription narration for this location.")
            appendLine()
            appendLine("Location: ${poi.name}")
            appendLine("Category: ${poi.category.displayName}")
            poi.description?.let { appendLine("Description: $it") }
            appendLine()

            if (context.previousPOIs.isNotEmpty()) {
                appendLine("Previous stops on this tour:")
                context.previousPOIs.takeLast(2).forEach {
                    appendLine("- ${it.name}")
                }
                appendLine()
            }

            context.userInterests?.let { interests ->
                if (interests.isNotEmpty()) {
                    appendLine("Focus on aspects related to: ${interests.joinToString(", ")}")
                    appendLine()
                }
            }

            context.distanceFromPrevious?.let { distance ->
                appendLine("We've traveled %.1f miles to reach this location.".format(distance))
                appendLine()
            }

            appendLine("Requirements:")
            appendLine("- This is a DETAILED 2-5 minute narration (400-750 words)")
            appendLine("- Include the history of this place and when it was established")
            appendLine("- Explain why it's interesting and what makes it significant")
            appendLine("- Share 3-5 fascinating facts or stories about this location")
            appendLine("- Speak in present tense as if you're at the location")
            appendLine("- Make it sound natural for audio playback")
            appendLine("- DO NOT repeat information from the tour summary - this is the full deep dive")
            appendLine("- End with a smooth transition hint")
            appendLine()
            appendLine("Generate the detailed narration:")
        }
    }

    /**
     * Builds a prompt for tour introduction generation.
     */
    private fun buildTourIntroductionPrompt(
        tourName: String?,
        pois: List<POI>,
        userInterests: List<String>?
    ): String {
        return buildString {
            appendLine("You are an enthusiastic tour guide starting a road trip adventure. Generate a welcoming introduction for this tour.")
            appendLine()
            tourName?.let { appendLine("Tour Name: $it") }
            appendLine("Number of stops: ${pois.size}")
            appendLine()
            appendLine("Tour stops:")
            pois.forEachIndexed { index, poi ->
                appendLine("${index + 1}. ${poi.name} (${poi.category.displayName})")
            }
            appendLine()

            userInterests?.let { interests ->
                if (interests.isNotEmpty()) {
                    appendLine("User interests: ${interests.joinToString(", ")}")
                    appendLine()
                }
            }

            appendLine("Requirements:")
            appendLine("- Keep it brief (50-100 words)")
            appendLine("- Sound enthusiastic and welcoming")
            appendLine("- Mention the highlights of the tour")
            appendLine("- Create excitement for what's ahead")
            appendLine()
            appendLine("Generate the introduction:")
        }
    }

    /**
     * Builds a prompt for POI teaser generation.
     * Generates varied, entertaining introductions specific to each POI.
     */
    private fun buildPOITeaserPrompt(
        poi: POI,
        maxLength: Int
    ): String {
        // Generate category-specific intro hooks
        val introHooks = when (poi.category.name.lowercase()) {
            "museum", "art" -> listOf(
                "Step into a world of",
                "Discover the incredible story of",
                "This treasure trove of history holds",
                "Prepare to be amazed by"
            )
            "park", "nature" -> listOf(
                "Nature lovers, get ready for",
                "This stunning natural wonder features",
                "Escape into the beauty of",
                "You won't believe what nature created here"
            )
            "restaurant", "food" -> listOf(
                "Foodies, this is your paradise",
                "Taste the flavors that made",
                "Your taste buds are about to experience",
                "This culinary gem is famous for"
            )
            "historic_site", "monument" -> listOf(
                "History comes alive at",
                "Walk in the footsteps of",
                "This legendary place witnessed",
                "The fascinating history of"
            )
            "shopping" -> listOf(
                "Shopaholics, prepare yourselves for",
                "This retail destination is known for",
                "Discover unique treasures at",
                "You'll find something special at"
            )
            "entertainment", "theater" -> listOf(
                "Entertainment awaits at",
                "Get ready for an unforgettable experience at",
                "This venue has hosted",
                "Prepare to be entertained by"
            )
            else -> listOf(
                "Here's something special:",
                "You're going to love",
                "Get ready to explore",
                "This remarkable place offers"
            )
        }

        // Deterministic per POI so identical requests hit the prompt cache
        val selectedHook = introHooks[Math.floorMod(poi.id.hashCode(), introHooks.size)]

        return buildString {
            appendLine("You are an enthusiastic tour guide creating a 10-15 second audio preview for this specific location.")
            appendLine()
            appendLine("Location: ${poi.name}")
            appendLine("Category: ${poi.category.displayName}")
            poi.description?.let { appendLine("Description: $it") }
            appendLine()
            appendLine("CRITICAL REQUIREMENTS:")
            appendLine("- Start with: \"$selectedHook\"")
            appendLine("- Then add 1-2 SPECIFIC, UNIQUE facts about ${poi.name}")
            appendLine("- Maximum $maxLength characters total")
            appendLine("- Be enthusiastic and conversational")
            appendLine("- DO NOT use generic phrases like:")
            appendLine("  * 'worth exploring'")
            appendLine("  * 'let's see what's interesting'")
            appendLine("  * 'a great place to visit'")
            appendLine("  * 'you won't want to miss this'")
            appendLine("- Instead, mention SPECIFIC things like:")
            appendLine("  * Historical events that happened here")
            appendLine("  * Famous people or things associated with it")
            appendLine("  * Unique architectural or natural features")
            appendLine("  * What makes THIS location different from others")
            appendLine("- End naturally, don't add filler")
            appendLine()
            appendLine("Example good response: \"Discover the incredible story of Lincoln Park - this 1,200 acre urban oasis was actually built on top of a cemetery in the 1860s, and today it's home to the free Lincoln Park Zoo, one of the oldest in North America!\"")
            appendLine()
            appendLine("Example bad response: \"Lincoln Park is a park worth exploring with lots of green space.\"")
            appendLine()
            appendLine("Now generate a SPECIFIC, UNIQUE preview for ${poi.name}:")
        }
    }

    /**
     * Builds a prompt for POI facts generation.
     */
    private fun buildPOIFactsPrompt(
        poi: POI,
        count: Int
    ): String {
        return buildString {
            appendLine("Generate $count interesting facts about this location:")
            appendLine()
            appendLine("Location: ${poi.name}")
            appendLine("Category: ${poi.category.displayName}")
            poi.description?.let { appendLine("Description: $it") }
            appendLine()
            appendLine("Requirements:")
            appendLine("- Each fact should be 1-2 sentences")
            appendLine("- Focus on unique or lesser-known information")
            appendLine("- Make them engaging and memorable")
            appendLine("- Format as a simple list (one fact per line)")
            appendLine()
            appendLine("Generate the facts:")
        }
    }

    /**
     * Generates a completion through the prompt cache (identical prompts are free).
     */
    private suspend fun generateCompletion(
        prompt: String,
        maxTokens: Int = 500,
        operation: String,
        poiId: String? = null
    ): String {
        return completionCache.getOrGenerate(
            operation = operation,
            service = APIService.XAI_API,
            model = MODEL,
            systemPrompt = SYSTEM_PROMPT,
            prompt = prompt,
            maxTokens = maxTokens,
            poiId = poiId
        ) {
            requestCompletion(prompt, maxTokens)
        }
    }

    /**
     * Calls the xAI chat completions API and returns the text with token usage.
     *
     * @throws AIException with a user-facing message on failure
     */
    private suspend fun requestCompletion(prompt: String, maxTokens: Int): AIGenerationResult {
        val startTime = System.currentTimeMillis()
        try {
            val request = XAIChatRequest(
                model = MODEL,
                messages = listOf(
                    XAIMessage(role = "system", content = SYSTEM_PROMPT),
                    XAIMessage(role = "user", content = prompt)
                ),
                temperature = 0.8,
                maxTokens = maxTokens
            )

            val response = api.createChatCompletion(request)
            val text = response.choices.firstOrNull()?.message?.content
                ?: throw AIException("No completion generated")

            val usage = response.usage
            return AIGenerationResult(
                text = text,
                inputTokens = usage?.promptTokens ?: 0,
                outputTokens = usage?.completionTokens ?: 0,
                modelUsed = response.model,
                durationSeconds = (System.currentTimeMillis() - startTime) / 1000.0
            )
        } catch (e: AIException) {
            throw e
        } catch (e: java.net.UnknownHostException) {
            throw AIException("Network error: Unable to reach xAI API. Check internet connection.", e)
        } catch (e: java.net.SocketTimeoutException) {
            throw AIException("Network error: Request to xAI API timed out.", e)
        } catch (e: retrofit2.HttpException) {
            val errorBody = try {
                e.response()?.errorBody()?.string() ?: "Unknown error"
            } catch (ex: Exception) {
                "Unable to parse error"
            }

            // Detect specific error types
            val errorMessage = when {
                errorBody.contains("does not have permissions", ignoreCase = true) ||
                errorBody.contains("no credits", ignoreCase = true) ||
                errorBody.contains("no licenses", ignoreCase = true) -> {
                    "xAI account needs credits or licenses. Visit https://console.x.ai to add billing."
                }
                e.code() == 401 -> "xAI API authentication failed. Check your API key."
                e.code() == 403 -> "xAI API access forbidden. Check permissions and billing."
                e.code() == 429 -> "xAI API rate limit exceeded. Try again later."
                else -> "xAI API error (${e.code()}): $errorBody"
            }

            throw AIException(errorMessage, e)
        } catch (e: Exception) {
            throw AIException("xAI API call failed: ${e.message ?: "Unknown error"}", e)
        }
    }

    companion object {
        /**
         * Model used for all xAI calls. Switching to a cheaper model (e.g. "grok-3-mini")
         * cuts per-token cost by roughly 10x; check narration quality before changing.
         */
        const val MODEL = "grok-4"

        private const val SYSTEM_PROMPT =
            "You are an expert tour guide with deep knowledge of history, culture, and interesting facts about places around the world."
    }
}
