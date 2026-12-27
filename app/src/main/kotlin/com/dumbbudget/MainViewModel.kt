package com.dumbbudget

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dumbbudget.core.database.repository.UserPreferencesRepository
import com.dumbbudget.core.model.UserPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class MainUiState(
    val amoledPureBlackEnabled: Boolean = false,
    val defaultCurrencyCode: String = "MXN",
)

@HiltViewModel
class MainViewModel @Inject constructor(
    userPreferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    val uiState: StateFlow<MainUiState> = userPreferencesRepository.observePreferences()
        .map { prefs: UserPreferences ->
            MainUiState(
                amoledPureBlackEnabled = prefs.amoledPureBlackEnabled,
                defaultCurrencyCode = prefs.defaultCurrencyCode,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = MainUiState(),
        )
}
