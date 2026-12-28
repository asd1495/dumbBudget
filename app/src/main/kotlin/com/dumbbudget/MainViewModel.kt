package com.dumbbudget

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dumbbudget.core.common.ui.AppThemeMode
import com.dumbbudget.core.common.ui.ThemeModeStore
import com.dumbbudget.core.database.repository.UserPreferencesRepository
import com.dumbbudget.core.model.UserPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class MainUiState(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val amoledPureBlackEnabled: Boolean = false,
    val defaultCurrencyCode: String = "MXN",
)

@HiltViewModel
class MainViewModel @Inject constructor(
    userPreferencesRepository: UserPreferencesRepository,
    themeModeStore: ThemeModeStore,
) : ViewModel() {

    val uiState: StateFlow<MainUiState> = combine(
        userPreferencesRepository.observePreferences(),
        themeModeStore.themeMode,
    ) { prefs: UserPreferences, storedThemeMode: AppThemeMode ->
        val resolvedThemeMode = when {
            storedThemeMode == AppThemeMode.SYSTEM && prefs.amoledPureBlackEnabled -> AppThemeMode.AMOLED
            else -> storedThemeMode
        }
        MainUiState(
            themeMode = resolvedThemeMode,
            amoledPureBlackEnabled = resolvedThemeMode == AppThemeMode.AMOLED || prefs.amoledPureBlackEnabled,
            defaultCurrencyCode = prefs.defaultCurrencyCode,
        )
    }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = MainUiState(),
        )
}
