package com.dumbbudget.core.model

data class UserPreferences(
    val amoledPureBlackEnabled: Boolean = false,
    val defaultCurrencyCode: String = "MXN",
    val isLocalSlmInstalled: Boolean = false,
)
