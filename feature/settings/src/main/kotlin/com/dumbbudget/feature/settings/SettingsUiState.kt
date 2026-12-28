package com.dumbbudget.feature.settings

data class SettingsUiState(
    val amoledPureBlackEnabled: Boolean = false,
    val defaultCurrencyCode: String = "MXN",
    val isDatabaseEncrypted: Boolean = true,
    val isOfflineOnlyMode: Boolean = true,
    val isLocalSlmInstalled: Boolean = false,
    val installedSlmFileName: String? = null,
    val installedSlmSizeBytes: Long? = null,
    val aiStatusMessage: String? = null,
    val isBackupBusy: Boolean = false,
    val backupStatusMessage: String? = null,
)
