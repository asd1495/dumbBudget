package com.dumbbudget.feature.settings

import com.dumbbudget.core.database.repository.UserPreferencesRepository
import com.dumbbudget.core.model.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `toggling AMOLED and currency updates persisted state flow`() = runTest(testDispatcher) {
        val fakeRepo = FakeUserPreferencesRepository()
        val viewModel = SettingsViewModel(fakeRepo)

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        viewModel.setAmoledPureBlack(true)
        viewModel.setDefaultCurrencyCode("EUR")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.amoledPureBlackEnabled)
        assertEquals("EUR", viewModel.uiState.value.defaultCurrencyCode)

        collectJob.cancel()
    }
}

private class FakeUserPreferencesRepository : UserPreferencesRepository {
    private val state = MutableStateFlow(UserPreferences())

    override fun observePreferences(): Flow<UserPreferences> = state

    override suspend fun setAmoledPureBlack(enabled: Boolean) {
        state.value = state.value.copy(amoledPureBlackEnabled = enabled)
    }

    override suspend fun setDefaultCurrencyCode(currencyCode: String) {
        state.value = state.value.copy(defaultCurrencyCode = currencyCode)
    }

    override suspend fun setLocalSlmInstalled(installed: Boolean) {
        state.value = state.value.copy(isLocalSlmInstalled = installed)
    }
}
