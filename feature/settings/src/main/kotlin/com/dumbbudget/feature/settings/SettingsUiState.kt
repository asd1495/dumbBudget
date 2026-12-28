package com.dumbbudget.feature.settings

import com.dumbbudget.core.ai.LocalAiGuardrails
import com.dumbbudget.core.ai.LocalSlmCatalog
import com.dumbbudget.core.ai.SlmCatalogModel
import com.dumbbudget.core.ai.SlmDownloadState
import com.dumbbudget.core.ai.SpendingInsightResult
import com.dumbbudget.core.common.ui.AppThemeMode

data class SettingsUiState(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val amoledPureBlackEnabled: Boolean = false,
    val defaultCurrencyCode: String = "MXN",
    val isDatabaseEncrypted: Boolean = true,
    val isOfflineOnlyMode: Boolean = true,
    val isLocalSlmInstalled: Boolean = false,
    val installedSlmFileName: String? = null,
    val installedSlmSizeBytes: Long? = null,
    val availableSlmModels: List<SlmCatalogModel> = LocalSlmCatalog.models,
    val slmDownloadState: SlmDownloadState = SlmDownloadState.Idle,
    val guardrailRules: List<String> = LocalAiGuardrails.policyRulesSummary,
    val slmTestOutput: SpendingInsightResult? = null,
    val isRunningSlmTest: Boolean = false,
    val aiStatusMessage: String? = null,
    val isBackupBusy: Boolean = false,
    val backupStatusMessage: String? = null,
)
