package com.dumbbudget.core.model

enum class AccountType {
    CASH,
    CHECKING,
    SAVINGS,
    INVESTMENT,
}

data class Account(
    val id: String,
    val name: String,
    val type: AccountType,
    val balanceCents: Long,
    val currencyCode: String = "MXN",
    val isActive: Boolean = true,
)
