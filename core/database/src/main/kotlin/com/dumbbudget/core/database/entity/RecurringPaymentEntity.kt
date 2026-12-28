package com.dumbbudget.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "recurring_payments",
    indices = [
        Index(value = ["accountId"]),
        Index(value = ["creditCardId"]),
        Index(value = ["categoryId"]),
    ],
)
data class RecurringPaymentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val amountCents: Long,
    val categoryId: String,
    val accountId: String,
    val creditCardId: String? = null,
    val billingDay: Int,
    val lastProcessedYearMonth: String? = null,
    val isActive: Boolean = true,
)
