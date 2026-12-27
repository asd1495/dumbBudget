package com.dumbbudget.core.ai

/**
 * Contract for 100% on-device transaction text classification.
 * Implementations MUST run inference off the main thread and release native memory via [close].
 */
interface TransactionClassifier : AutoCloseable {
    suspend fun classify(note: String): CategorySuggestion?
    fun releaseSession()
}
