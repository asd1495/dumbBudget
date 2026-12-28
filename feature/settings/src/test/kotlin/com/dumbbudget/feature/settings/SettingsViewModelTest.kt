package com.dumbbudget.feature.settings

import com.dumbbudget.core.ai.CategorySuggestion
import com.dumbbudget.core.ai.LocalSlmCatalog
import com.dumbbudget.core.ai.LocalSlmDownloader
import com.dumbbudget.core.ai.LocalSlmManager
import com.dumbbudget.core.ai.LocalSlmModelInfo
import com.dumbbudget.core.ai.SlmCatalogModel
import com.dumbbudget.core.ai.SlmDownloadState
import com.dumbbudget.core.ai.TransactionClassifier
import com.dumbbudget.core.database.backup.BackupSummary
import com.dumbbudget.core.database.backup.EncryptedBackupManager
import com.dumbbudget.core.database.repository.UserPreferencesRepository
import com.dumbbudget.core.model.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream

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
    fun `toggling AMOLED, currency, AI download, and encrypted backup updates state cleanly`() = runTest(testDispatcher) {
        val fakeRepo = FakeUserPreferencesRepository()
        val fakeSlmManager = FakeLocalSlmManager()
        val fakeDownloader = FakeLocalSlmDownloader()
        val fakeClassifier = FakeSettingsClassifier()
        val fakeBackupManager = FakeEncryptedBackupManager()
        val viewModel = SettingsViewModel(
            userPreferencesRepository = fakeRepo,
            localSlmManager = fakeSlmManager,
            localSlmDownloader = fakeDownloader,
            transactionClassifier = fakeClassifier,
            encryptedBackupManager = fakeBackupManager,
        )

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        viewModel.setAmoledPureBlack(true)
        viewModel.setDefaultCurrencyCode("EUR")
        viewModel.releaseClassifierMemory()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.amoledPureBlackEnabled)
        assertEquals("EUR", viewModel.uiState.value.defaultCurrencyCode)
        assertEquals(1, fakeClassifier.releaseCalls)

        // Direct in-app SLM download from catalog
        val model = LocalSlmCatalog.models.first()
        viewModel.downloadCatalogSlmModel(model)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isLocalSlmInstalled)
        assertEquals(model.fileName, viewModel.uiState.value.installedSlmFileName)

        viewModel.deleteLocalSlmModel()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isLocalSlmInstalled)

        // Offline local import still works
        viewModel.importLocalSlmModel("phi3-mini.gguf", ByteArrayInputStream(byteArrayOf(1, 2, 3, 4)))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isLocalSlmInstalled)
        assertEquals("phi3-mini.gguf", viewModel.uiState.value.installedSlmFileName)

        val exportPassphrase = "MiPassword123".toCharArray()
        viewModel.exportEncryptedBackup(exportPassphrase, ByteArrayOutputStream())
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.backupStatusMessage)
        assertTrue(exportPassphrase.all { it == '\u0000' })

        val importPassphrase = "MiPassword123".toCharArray()
        viewModel.importEncryptedBackup(importPassphrase, ByteArrayInputStream(byteArrayOf(1, 2, 3)))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.backupStatusMessage!!.contains("restaurado"))
        assertTrue(importPassphrase.all { it == '\u0000' })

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

private class FakeLocalSlmManager : LocalSlmManager {
    private var info: LocalSlmModelInfo? = null

    override fun getInstalledModelInfo(): LocalSlmModelInfo? = info

    override suspend fun importLocalModel(
        fileName: String,
        inputStream: InputStream,
    ): Result<LocalSlmModelInfo> {
        val size = inputStream.readBytes().size.toLong()
        val created = LocalSlmModelInfo(fileName, size)
        info = created
        return Result.success(created)
    }

    override suspend fun deleteInstalledModel(): Boolean {
        info = null
        return true
    }
}

private class FakeLocalSlmDownloader : LocalSlmDownloader {
    override fun downloadModel(model: SlmCatalogModel): Flow<SlmDownloadState> = flow {
        emit(SlmDownloadState.Downloading(model.id, 1024L, 2048L))
        emit(
            SlmDownloadState.Completed(
                LocalSlmModelInfo(
                    fileName = model.fileName,
                    sizeBytes = 2048L,
                ),
            ),
        )
    }
}

private class FakeSettingsClassifier : TransactionClassifier {
    var releaseCalls: Int = 0
        private set

    override suspend fun classify(note: String): CategorySuggestion? = null
    override fun releaseSession() {
        releaseCalls++
    }

    override fun close() = Unit
}

private class FakeEncryptedBackupManager : EncryptedBackupManager {
    override suspend fun exportEncryptedBackup(
        passphrase: CharArray,
        outputStream: OutputStream,
    ): Result<BackupSummary> = Result.success(
        BackupSummary(accountsCount = 2, categoriesCount = 17, transactionsCount = 10, creditCardsCount = 1),
    )

    override suspend fun importEncryptedBackup(
        passphrase: CharArray,
        inputStream: InputStream,
    ): Result<BackupSummary> = Result.success(
        BackupSummary(accountsCount = 2, categoriesCount = 17, transactionsCount = 10, creditCardsCount = 1),
    )
}
