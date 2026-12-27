package com.dumbbudget.core.model

import java.time.Instant

enum class TransactionType {
    INCOME,
    EXPENSE,
    TRANSFER,
}

data class Transaction(
    val id: String,
    val accountId: String,
    val categoryId: String,
    val amountCents: Long,
    val type: TransactionType,
    val note: String,
    val occurredAt: Instant,
    val creditCardId: String? = null,
)
