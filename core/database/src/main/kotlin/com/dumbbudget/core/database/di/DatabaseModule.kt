package com.dumbbudget.core.database.di

import android.content.Context
import com.dumbbudget.core.database.DumbBudgetDatabase
import com.dumbbudget.core.database.dao.AccountDao
import com.dumbbudget.core.database.dao.CategoryDao
import com.dumbbudget.core.database.dao.CreditCardDao
import com.dumbbudget.core.database.dao.TransactionDao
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
abstract class DatabaseSecurityModule {

    @Binds
    @Singleton
    abstract fun bindPassphraseProvider(
        impl: AndroidKeystorePassphraseProvider,
    ): DatabasePassphraseProvider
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
}
