package com.dumbbudget.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dumbbudget.core.database.repository.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val userPreferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = userPreferencesRepository.observePreferences()
        .map { prefs ->
            SettingsUiState(
                amoledPureBlackEnabled = prefs.amoledPureBlackEnabled,
                defaultCurrencyCode = prefs.defaultCurrencyCode,
                isDatabaseEncrypted = true,
                isOfflineOnlyMode = true,
                isLocalSlmInstalled = prefs.isLocalSlmInstalled,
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
}
