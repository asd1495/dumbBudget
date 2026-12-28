package com.dumbbudget.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dumbbudget.core.ai.LocalSlmManager
import com.dumbbudget.core.ai.LocalSlmModelInfo
import com.dumbbudget.core.ai.TransactionClassifier
import com.dumbbudget.core.database.repository.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.InputStream
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val localSlmManager: LocalSlmManager,
    private val transactionClassifier: TransactionClassifier,
) : ViewModel() {

    private val installedModelInfo = MutableStateFlow<LocalSlmModelInfo?>(
        localSlmManager.getInstalledModelInfo(),
    )
    private val aiStatusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        userPreferencesRepository.observePreferences(),
        installedModelInfo,
        aiStatusMessage,
    ) { prefs, modelInfo, status ->
        SettingsUiState(
            amoledPureBlackEnabled = prefs.amoledPureBlackEnabled,
            defaultCurrencyCode = prefs.defaultCurrencyCode,
            isDatabaseEncrypted = true,
            isOfflineOnlyMode = true,
            isLocalSlmInstalled = prefs.isLocalSlmInstalled || modelInfo != null,
            installedSlmFileName = modelInfo?.fileName,
            installedSlmSizeBytes = modelInfo?.sizeBytes,
            aiStatusMessage = status,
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
}
