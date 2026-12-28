package com.dumbbudget.feature.settings

import com.dumbbudget.core.ai.LocalSlmCatalog
import com.dumbbudget.core.ai.SlmCatalogModel
import com.dumbbudget.core.ai.SlmDownloadState

data class SettingsUiState(
    val amoledPureBlackEnabled: Boolean = false,
    val defaultCurrencyCode: String = "MXN",
    val isDatabaseEncrypted: Boolean = true,
    val isOfflineOnlyMode: Boolean = true,
    val isLocalSlmInstalled: Boolean = false,
    val installedSlmFileName: String? = null,
    val installedSlmSizeBytes: Long? = null,
    val availableSlmModels: List<SlmCatalogModel> = LocalSlmCatalog.models,
    val slmDownloadState: SlmDownloadState = SlmDownloadState.Idle,
    val aiStatusMessage: String? = null,
    val isBackupBusy: Boolean = false,
    val backupStatusMessage: String? = null,
)
