package com.airoadtrip.core.models

/**
 * Context for narration generation.
 * Allows customization based on user preferences and tour theme.
 */
data class NarrationContext(
    val tourTheme: String? = null,
    val userInterests: List<String> = emptyList(),
    val includeHistory: Boolean = true,
    val includeLocalTips: Boolean = true,
    val suggestActivities: Boolean = true,
    val narratorStyle: NarratorStyle = NarratorStyle.FRIENDLY
)

/**
 * Narration style preferences.
 */
enum class NarratorStyle {
    FRIENDLY,       // Conversational and warm
    EDUCATIONAL,    // Informative and factual
    ENTERTAINING,   // Humorous and engaging
    CONCISE         // Brief and to the point
}
