package com.airoadtrip.data.ai.xai

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * xAI (Grok) API request/response models.
 *
 * These models follow the OpenAI-compatible format used by xAI.
 */

@JsonClass(generateAdapter = true)
data class XAIChatRequest(
    @Json(name = "model") val model: String,
    @Json(name = "messages") val messages: List<XAIMessage>,
    @Json(name = "temperature") val temperature: Double? = null,
    @Json(name = "max_tokens") val maxTokens: Int? = null,
    @Json(name = "stream") val stream: Boolean = false
)

@JsonClass(generateAdapter = true)
data class XAIMessage(
    @Json(name = "role") val role: String,
    @Json(name = "content") val content: String
)

@JsonClass(generateAdapter = true)
data class XAIChatResponse(
    @Json(name = "id") val id: String,
    @Json(name = "object") val objectType: String,
    @Json(name = "created") val created: Long,
    @Json(name = "model") val model: String,
    @Json(name = "choices") val choices: List<XAIChoice>,
    @Json(name = "usage") val usage: XAIUsage?
)

@JsonClass(generateAdapter = true)
data class XAIChoice(
    @Json(name = "index") val index: Int,
    @Json(name = "message") val message: XAIMessage,
    @Json(name = "finish_reason") val finishReason: String?
)

@JsonClass(generateAdapter = true)
data class XAIUsage(
    @Json(name = "prompt_tokens") val promptTokens: Int,
    @Json(name = "completion_tokens") val completionTokens: Int,
    @Json(name = "total_tokens") val totalTokens: Int
)

/**
 * xAI API error response.
 */
@JsonClass(generateAdapter = true)
data class XAIError(
    @Json(name = "error") val error: XAIErrorDetail
)

@JsonClass(generateAdapter = true)
data class XAIErrorDetail(
    @Json(name = "message") val message: String,
    @Json(name = "type") val type: String?,
    @Json(name = "code") val code: String?
)
