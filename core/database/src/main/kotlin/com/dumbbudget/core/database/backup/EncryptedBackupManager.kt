package com.dumbbudget.core.database.backup

import com.dumbbudget.core.common.di.IoDispatcher
import com.dumbbudget.core.database.dao.AccountDao
import com.dumbbudget.core.database.dao.CategoryDao
import com.dumbbudget.core.database.dao.CreditCardDao
import com.dumbbudget.core.database.dao.TransactionDao
import com.dumbbudget.core.database.dao.UserPreferencesDao
import com.dumbbudget.core.database.entity.UserPreferencesEntity
import com.dumbbudget.core.database.mapper.toDomain
import com.dumbbudget.core.database.mapper.toEntity
import com.dumbbudget.core.database.repository.DatabaseTransactionRunner
import com.dumbbudget.core.model.UserPreferences
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

interface EncryptedBackupManager {
    suspend fun exportEncryptedBackup(
        passphrase: CharArray,
        outputStream: OutputStream,
    ): Result<BackupSummary>

    suspend fun importEncryptedBackup(
        passphrase: CharArray,
        inputStream: InputStream,
    ): Result<BackupSummary>
}

@Singleton
class OfflineEncryptedBackupManager @Inject constructor(
    private val accountDao: AccountDao,
    private val categoryDao: CategoryDao,
    private val transactionDao: TransactionDao,
    private val creditCardDao: CreditCardDao,
    private val userPreferencesDao: UserPreferencesDao,
    private val transactionRunner: DatabaseTransactionRunner,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : EncryptedBackupManager {

    override suspend fun exportEncryptedBackup(
        passphrase: CharArray,
        outputStream: OutputStream,
    ): Result<BackupSummary> = withContext(ioDispatcher) {
        runCatching {
            val accounts = accountDao.observeActiveAccounts().first().map { it.toDomain() }
            val categories = categoryDao.observeAll().first().map { it.toDomain() }
            val transactions = transactionDao.observeAll().first().map { it.toDomain() }
            val cards = creditCardDao.observeActiveCards().first().map { it.toDomain() }
            val prefs = userPreferencesDao.get(UserPreferencesEntity.SINGLETON_ID)?.toDomain()
                ?: UserPreferences()

            val snapshot = BackupSnapshot(
                exportedAtEpochMillis = Instant.now().toEpochMilli(),
                accounts = accounts,
                categories = categories,
                transactions = transactions,
                creditCards = cards,
                preferences = prefs,
            )
            val plaintext = BackupPayloadSerializer.encode(snapshot).toByteArray(Charsets.UTF_8)
            val encrypted = EncryptedBackupCrypto.encrypt(plaintext, passphrase)
            outputStream.use { out ->
                out.write(encrypted)
                out.flush()
            }

            BackupSummary(
                accountsCount = accounts.size,
                categoriesCount = categories.size,
                transactionsCount = transactions.size,
                creditCardsCount = cards.size,
            )
        }
    }

    override suspend fun importEncryptedBackup(
        passphrase: CharArray,
        inputStream: InputStream,
    ): Result<BackupSummary> = withContext(ioDispatcher) {
        runCatching {
            val encryptedBytes = inputStream.use { it.readBytes() }
            val plaintextBytes = EncryptedBackupCrypto.decrypt(encryptedBytes, passphrase)
            val snapshot = BackupPayloadSerializer.decode(plaintextBytes.toString(Charsets.UTF_8))

            transactionRunner.runInTransaction {
                snapshot.categories.forEach { categoryDao.upsert(it.toEntity()) }
                snapshot.accounts.forEach { accountDao.upsert(it.toEntity()) }
                snapshot.creditCards.forEach { creditCardDao.upsert(it.toEntity()) }
                snapshot.transactions.forEach { transactionDao.upsert(it.toEntity()) }
                userPreferencesDao.upsert(snapshot.preferences.toEntity())
            }

            BackupSummary(
                accountsCount = snapshot.accounts.size,
                categoriesCount = snapshot.categories.size,
                transactionsCount = snapshot.transactions.size,
                creditCardsCount = snapshot.creditCards.size,
            )
        }
    }
}
