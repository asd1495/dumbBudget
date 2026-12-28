package com.dumbbudget.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dumbbudget.core.ai.LocalSlmManager
import com.dumbbudget.core.ai.LocalSlmModelInfo
import com.dumbbudget.core.ai.TransactionClassifier
import com.dumbbudget.core.database.backup.EncryptedBackupManager
import com.dumbbudget.core.database.repository.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val localSlmManager: LocalSlmManager,
    private val transactionClassifier: TransactionClassifier,
    private val encryptedBackupManager: EncryptedBackupManager,
) : ViewModel() {

    private val installedModelInfo = MutableStateFlow<LocalSlmModelInfo?>(
        localSlmManager.getInstalledModelInfo(),
    )
    private val aiStatusMessage = MutableStateFlow<String?>(null)
    private val isBackupBusy = MutableStateFlow(false)
    private val backupStatusMessage = MutableStateFlow<String?>(null)

    private val backupState = combine(isBackupBusy, backupStatusMessage) { busy, message ->
        busy to message
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        userPreferencesRepository.observePreferences(),
        installedModelInfo,
        aiStatusMessage,
        backupState,
    ) { prefs, modelInfo, aiStatus, (backupBusy, backupStatus) ->
        SettingsUiState(
            amoledPureBlackEnabled = prefs.amoledPureBlackEnabled,
            defaultCurrencyCode = prefs.defaultCurrencyCode,
            isDatabaseEncrypted = true,
            isOfflineOnlyMode = true,
            isLocalSlmInstalled = prefs.isLocalSlmInstalled || modelInfo != null,
            installedSlmFileName = modelInfo?.fileName,
            installedSlmSizeBytes = modelInfo?.sizeBytes,
            aiStatusMessage = aiStatus,
            isBackupBusy = backupBusy,
            backupStatusMessage = backupStatus,
        )
    }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = SettingsUiState(),
        )

    fun setAmoledPureBlack(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setAmoledPureBlack(enabled)
        }
    }

    fun setDefaultCurrencyCode(currencyCode: String) {
        viewModelScope.launch {
            userPreferencesRepository.setDefaultCurrencyCode(currencyCode)
        }
    }

    fun releaseClassifierMemory() {
        transactionClassifier.releaseSession()
        aiStatusMessage.value = "Sesión ONNX liberada de memoria RAM."
    }

    fun importLocalSlmModel(fileName: String, inputStream: InputStream) {
        viewModelScope.launch {
            val result = localSlmManager.importLocalModel(fileName, inputStream)
            result.onSuccess { info ->
                installedModelInfo.value = info
                userPreferencesRepository.setLocalSlmInstalled(true)
                aiStatusMessage.value = "Modelo local importado: ${info.fileName}"
            }.onFailure { error ->
                aiStatusMessage.value = error.message ?: "No se pudo importar el modelo local"
            }
        }
    }

    fun deleteLocalSlmModel() {
        viewModelScope.launch {
            localSlmManager.deleteInstalledModel()
            installedModelInfo.value = null
            userPreferencesRepository.setLocalSlmInstalled(false)
            aiStatusMessage.value = "Modelo SLM local eliminado del dispositivo."
        }
    }

    fun exportEncryptedBackup(passphrase: CharArray, outputStream: OutputStream) {
        viewModelScope.launch {
            isBackupBusy.value = true
            try {
                val result = encryptedBackupManager.exportEncryptedBackup(passphrase, outputStream)
                result.onSuccess { summary ->
                    backupStatusMessage.value =
                        "Respaldo cifrado exportado (${summary.accountsCount} cuentas, " +
                        "${summary.creditCardsCount} tarjetas, ${summary.transactionsCount} movimientos)."
                }.onFailure { error ->
                    backupStatusMessage.value = error.message ?: "No se pudo exportar el respaldo cifrado."
                }
            } finally {
                passphrase.fill('\u0000')
                isBackupBusy.value = false
            }
        }
    }

    fun importEncryptedBackup(passphrase: CharArray, inputStream: InputStream) {
        viewModelScope.launch {
            isBackupBusy.value = true
            try {
                val result = encryptedBackupManager.importEncryptedBackup(passphrase, inputStream)
                result.onSuccess { summary ->
                    backupStatusMessage.value =
                        "Respaldo restaurado (${summary.accountsCount} cuentas, " +
                        "${summary.creditCardsCount} tarjetas, ${summary.transactionsCount} movimientos)."
                }.onFailure {
                    backupStatusMessage.value = "Contraseña incorrecta o archivo de respaldo inválido."
                }
            } finally {
                passphrase.fill('\u0000')
                isBackupBusy.value = false
            }
        }
    }
}
