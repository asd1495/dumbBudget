package com.dumbbudget.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "installment_plans",
    indices = [
        Index(value = ["creditCardId"]),
        Index(value = ["transactionId"]),
    ],
)
data class InstallmentPlanEntity(
    @PrimaryKey val id: String,
    val creditCardId: String,
    val transactionId: String,
    val description: String,
    val principalCents: Long,
    val totalPayableCents: Long,
    val firstInstallmentCents: Long,
    val monthlyInstallmentCents: Long,
    val totalMonths: Int,
    val paidMonths: Int = 0,
    val annualInterestRateBps: Int = 0,
    val startYearMonth: String,
    val isActive: Boolean = true,
)
