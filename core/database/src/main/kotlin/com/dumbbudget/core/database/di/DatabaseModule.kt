package com.dumbbudget.core.database.di

import android.content.Context
import com.dumbbudget.core.database.DumbBudgetDatabase
import com.dumbbudget.core.database.backup.EncryptedBackupManager
import com.dumbbudget.core.database.backup.OfflineEncryptedBackupManager
import com.dumbbudget.core.database.dao.AccountDao
import com.dumbbudget.core.database.dao.CategoryDao
import com.dumbbudget.core.database.dao.CreditCardDao
import com.dumbbudget.core.database.dao.InstallmentPlanDao
import com.dumbbudget.core.database.dao.RecurringPaymentDao
import com.dumbbudget.core.database.dao.TransactionDao
import com.dumbbudget.core.database.dao.UserPreferencesDao
import com.dumbbudget.core.database.repository.AccountRepository
import com.dumbbudget.core.database.repository.CategoryRepository
import com.dumbbudget.core.database.repository.CreditCardRepository
import com.dumbbudget.core.database.repository.DatabaseTransactionRunner
import com.dumbbudget.core.database.repository.InstallmentPlanRepository
import com.dumbbudget.core.database.repository.OfflineAccountRepository
import com.dumbbudget.core.database.repository.OfflineCategoryRepository
import com.dumbbudget.core.database.repository.OfflineCreditCardRepository
import com.dumbbudget.core.database.repository.OfflineInstallmentPlanRepository
import com.dumbbudget.core.database.repository.OfflineRecurringPaymentRepository
import com.dumbbudget.core.database.repository.OfflineTransactionRepository
import com.dumbbudget.core.database.repository.OfflineUserPreferencesRepository
import com.dumbbudget.core.database.repository.RecurringPaymentRepository
import com.dumbbudget.core.database.repository.RoomTransactionRunner
import com.dumbbudget.core.database.repository.TransactionRepository
import com.dumbbudget.core.database.repository.UserPreferencesRepository
import com.dumbbudget.core.database.security.AndroidKeystorePassphraseProvider
import com.dumbbudget.core.database.security.DatabasePassphraseProvider
import com.dumbbudget.core.database.security.EncryptedDatabaseFactory
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DatabaseBindingsModule {

    @Binds
    @Singleton
    abstract fun bindPassphraseProvider(
        impl: AndroidKeystorePassphraseProvider,
    ): DatabasePassphraseProvider

    @Binds
    @Singleton
    abstract fun bindTransactionRunner(
        impl: RoomTransactionRunner,
    ): DatabaseTransactionRunner

    @Binds
    @Singleton
    abstract fun bindAccountRepository(
        impl: OfflineAccountRepository,
    ): AccountRepository

    @Binds
    @Singleton
    abstract fun bindCategoryRepository(
        impl: OfflineCategoryRepository,
    ): CategoryRepository

    @Binds
    @Singleton
    abstract fun bindTransactionRepository(
        impl: OfflineTransactionRepository,
    ): TransactionRepository

    @Binds
    @Singleton
    abstract fun bindCreditCardRepository(
        impl: OfflineCreditCardRepository,
    ): CreditCardRepository

    @Binds
    @Singleton
    abstract fun bindUserPreferencesRepository(
        impl: OfflineUserPreferencesRepository,
    ): UserPreferencesRepository

    @Binds
    @Singleton
    abstract fun bindEncryptedBackupManager(
        impl: OfflineEncryptedBackupManager,
    ): EncryptedBackupManager

    @Binds
    @Singleton
    abstract fun bindRecurringPaymentRepository(
        impl: OfflineRecurringPaymentRepository,
    ): RecurringPaymentRepository

    @Binds
    @Singleton
    abstract fun bindInstallmentPlanRepository(
        impl: OfflineInstallmentPlanRepository,
    ): InstallmentPlanRepository
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDumbBudgetDatabase(
        @ApplicationContext context: Context,
        passphraseProvider: DatabasePassphraseProvider,
    ): DumbBudgetDatabase = EncryptedDatabaseFactory.build(
        context = context,
        passphraseProvider = passphraseProvider,
    )

    @Provides
    fun provideAccountDao(database: DumbBudgetDatabase): AccountDao = database.accountDao()

    @Provides
    fun provideCategoryDao(database: DumbBudgetDatabase): CategoryDao = database.categoryDao()

    @Provides
    fun provideTransactionDao(database: DumbBudgetDatabase): TransactionDao = database.transactionDao()

    @Provides
    fun provideCreditCardDao(database: DumbBudgetDatabase): CreditCardDao = database.creditCardDao()

    @Provides
    fun provideUserPreferencesDao(database: DumbBudgetDatabase): UserPreferencesDao =
        database.userPreferencesDao()

    @Provides
    fun provideRecurringPaymentDao(database: DumbBudgetDatabase): RecurringPaymentDao =
        database.recurringPaymentDao()

    @Provides
    fun provideInstallmentPlanDao(database: DumbBudgetDatabase): InstallmentPlanDao =
        database.installmentPlanDao()
}
