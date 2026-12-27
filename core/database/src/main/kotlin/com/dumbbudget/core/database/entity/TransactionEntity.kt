package com.dumbbudget.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["accountId"]),
        Index(value = ["categoryId"]),
        Index(value = ["creditCardId"]),
        Index(value = ["occurredAt"]),
    ],
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val categoryId: String,
    val amountCents: Long,
    val type: String,
    val note: String,
    val occurredAt: Instant,
    val creditCardId: String? = null,
)
