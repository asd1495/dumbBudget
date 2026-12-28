package com.dumbbudget.core.ai

/**
 * Local ML category classification result.
 * Per DESIGN.md, UI suggestion chips should only be surfaced when [isHighConfidence] is true (> 70%).
 */
data class CategorySuggestion(
    val categoryIndex: Int,
    val confidence: Float,
    val categoryId: String? = CategoryIndexMapping.categoryIdForIndex(categoryIndex),
) {
    val isHighConfidence: Boolean
        get() = confidence > HIGH_CONFIDENCE_THRESHOLD

    companion object {
        const val HIGH_CONFIDENCE_THRESHOLD = 0.70f
    }
}
