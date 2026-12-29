package com.airoadtrip.data.ai

import com.aallam.openai.api.chat.ChatCompletion
import com.aallam.openai.api.chat.ChatCompletionRequest
import com.aallam.openai.api.chat.ChatMessage
import com.aallam.openai.api.chat.ChatRole
import com.aallam.openai.api.model.ModelId
import com.aallam.openai.client.OpenAI
import com.airoadtrip.core.models.AIGenerationResult
import com.airoadtrip.core.models.APIService
import com.airoadtrip.core.models.POI
import com.airoadtrip.core.models.UsageOperation
import com.airoadtrip.core.utils.Result
import com.airoadtrip.domain.repository.AIContext
import com.airoadtrip.domain.repository.AIService
import com.airoadtrip.domain.repository.AIStyle
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.system.measureTimeMillis

/**
 * OpenAI implementation of AIService.
 *
 * Uses GPT-4 for generating high-quality, contextual narrations
 * for road trip tours and points of interest.
 */
@Singleton
class OpenAIService @Inject constructor(
    private val openAI: OpenAI,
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
            val narration = generateCompletion(prompt, maxTokens = 1500, operation = UsageOperation.AI_POI_NARRATION, poiId = poi.id)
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
            val summary = generateCompletion(prompt, maxTokens = 100, operation = UsageOperation.AI_POI_SUMMARY, poiId = poi.id)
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

    override suspend fun generatePOISummaryWithUsage(
        poi: POI,
        distanceFromPrevious: Double?,
        distanceFromStart: Double?,
        sequenceNumber: Int
    ): Result<AIGenerationResult> {
        return try {
            val prompt = buildPOISummaryPrompt(poi, distanceFromPrevious, distanceFromStart, sequenceNumber)
            val result = generateCompletionWithUsageInternal(prompt, 100, UsageOperation.AI_POI_SUMMARY, poi.id)
            Result.success(result)
        } catch (e: Exception) {
            Result.error(AIException("Failed to generate POI summary with usage: ${e.message}", e))
        }
    }

    override suspend fun generatePOINarrationWithUsage(
        poi: POI,
        context: AIContext,
        style: AIStyle
    ): Result<AIGenerationResult> {
        return try {
            val prompt = buildPOINarrationPrompt(poi, context, style)
            val result = generateCompletionWithUsageInternal(prompt, 1500, UsageOperation.AI_POI_NARRATION, poi.id)
            Result.success(result)
        } catch (e: Exception) {
            Result.error(AIException("Failed to generate POI narration with usage: ${e.message}", e))
        }
    }

    override suspend fun generateCompletionWithUsage(
        prompt: String,
        maxTokens: Int
    ): Result<AIGenerationResult> {
        return try {
            val result = generateCompletionWithUsageInternal(prompt, maxTokens, UsageOperation.AI_COMPLETION, null)
            Result.success(result)
        } catch (e: Exception) {
            Result.error(AIException("Failed to generate completion with usage: ${e.message}", e))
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
            appendLine("- Speak in present tense as if you're at the location")
            appendLine("- Keep the narration between 150-250 words")
            appendLine("- Make it sound natural for audio playback")
            appendLine("- Include 1-2 interesting facts or stories")
            appendLine("- End with a smooth transition hint")
            appendLine()
            appendLine("Generate the narration:")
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
     */
    private fun buildPOITeaserPrompt(
        poi: POI,
        maxLength: Int
    ): String {
        return buildString {
            appendLine("Generate a brief, engaging teaser for this location to preview during tour introduction:")
            appendLine()
            appendLine("Location: ${poi.name}")
            appendLine("Category: ${poi.category.displayName}")
            poi.description?.let { appendLine("Description: $it") }
            appendLine()
            appendLine("Requirements:")
            appendLine("- Maximum $maxLength characters")
            appendLine("- One sentence highlighting what makes it special")
            appendLine("- Create curiosity and interest")
            appendLine()
            appendLine("Generate the teaser:")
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
     * Generates a completion using OpenAI API.
     */
    private suspend fun generateCompletion(
        prompt: String,
        maxTokens: Int = 500,
        operation: String,
        poiId: String? = null
    ): String {
        return completionCache.getOrGenerate(
            operation = operation,
            service = APIService.OPENAI_API,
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
     * Generates a completion with usage tracking for cost calculation.
     */
    private suspend fun generateCompletionWithUsageInternal(
        prompt: String,
        maxTokens: Int,
        operation: String,
        poiId: String?
    ): AIGenerationResult {
        return completionCache.record(operation, APIService.OPENAI_API, poiId) {
            requestCompletion(prompt, maxTokens)
        }
    }

    /**
     * Calls the OpenAI chat completions API and returns the text with token usage.
     */
    private suspend fun requestCompletion(
        prompt: String,
        maxTokens: Int
    ): AIGenerationResult {
        val startTime = System.currentTimeMillis()

        val request = ChatCompletionRequest(
            model = ModelId(MODEL),
            messages = listOf(
                ChatMessage(
                    role = ChatRole.System,
                    content = SYSTEM_PROMPT
                ),
                ChatMessage(
                    role = ChatRole.User,
                    content = prompt
                )
            ),
            temperature = 0.7,
            maxTokens = maxTokens
        )

        val completion: ChatCompletion = openAI.chatCompletion(request)
        val durationSeconds = (System.currentTimeMillis() - startTime) / 1000.0

        val text = completion.choices.firstOrNull()?.message?.content
            ?: throw AIException("No completion generated")

        val usage = completion.usage ?: throw AIException("No usage information available")

        return AIGenerationResult(
            text = text,
            inputTokens = usage.promptTokens ?: 0,
            outputTokens = usage.completionTokens ?: 0,
            modelUsed = completion.model?.id ?: MODEL,
            durationSeconds = durationSeconds
        )
    }

    override suspend fun generateCompletionWithUsage(
        prompt: String,
        maxTokens: Int,
        operation: String,
        poiId: String?
    ): Result<AIGenerationResult> {
        return try {
            Result.success(generateCompletionWithUsageInternal(prompt, maxTokens, operation, poiId))
        } catch (e: Exception) {
            Result.error(AIException("Failed to generate completion with usage: ${e.message}", e))
        }
    }

    companion object {
        /** Model used for all OpenAI calls; gpt-4o-mini costs 100-200x less per token than gpt-4. */
        const val MODEL = "gpt-4"

        private const val SYSTEM_PROMPT =
            "You are an expert tour guide with deep knowledge of history, culture, and interesting facts about places around the world."
    }
}

class AIException(message: String, cause: Throwable? = null) : Exception(message, cause)
