package com.dumbbudget.feature.settings

data class SettingsUiState(
    val amoledPureBlackEnabled: Boolean = false,
    val isDatabaseEncrypted: Boolean = true,
    val isOfflineOnlyMode: Boolean = true,
    val isLocalSlmInstalled: Boolean = false,
)
