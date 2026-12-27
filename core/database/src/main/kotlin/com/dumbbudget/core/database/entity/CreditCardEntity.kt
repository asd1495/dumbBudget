package com.dumbbudget.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "credit_cards")
data class CreditCardEntity(
    @PrimaryKey val id: String,
    val name: String,
    val creditLimitCents: Long,
    val currentBalanceCents: Long,
    val statementBalanceCents: Long,
    val minimumPaymentCents: Long,
    val cutoffDay: Int,
    val paymentDueDay: Int,
    val annualInterestRateBps: Int,
    val isActive: Boolean = true,
)
