package com.dumbbudget.core.ai.di

import com.dumbbudget.core.ai.AndroidLocalSlmDownloader
import com.dumbbudget.core.ai.AndroidLocalSlmManager
import com.dumbbudget.core.ai.DebtStrategyNarrator
import com.dumbbudget.core.ai.LlamaCppSlmEngine
import com.dumbbudget.core.ai.LocalDebtStrategyNarrator
import com.dumbbudget.core.ai.LocalSlmDownloader
import com.dumbbudget.core.ai.LocalSlmEngine
import com.dumbbudget.core.ai.LocalSlmManager
import com.dumbbudget.core.ai.LocalSpendingInsightGenerator
import com.dumbbudget.core.ai.OnnxTransactionClassifier
import com.dumbbudget.core.ai.SpendingInsightGenerator
import com.dumbbudget.core.ai.TransactionClassifier
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AiModule {

    @Binds
    @Singleton
    abstract fun bindTransactionClassifier(
        impl: OnnxTransactionClassifier,
    ): TransactionClassifier

    @Binds
    @Singleton
    abstract fun bindLocalSlmManager(
        impl: AndroidLocalSlmManager,
    ): LocalSlmManager

    @Binds
    @Singleton
    abstract fun bindLocalSlmDownloader(
        impl: AndroidLocalSlmDownloader,
    ): LocalSlmDownloader

    @Binds
    @Singleton
    abstract fun bindLocalSlmEngine(
        impl: LlamaCppSlmEngine,
    ): LocalSlmEngine

    @Binds
    @Singleton
    abstract fun bindDebtStrategyNarrator(
        impl: LocalDebtStrategyNarrator,
    ): DebtStrategyNarrator

    @Binds
    @Singleton
    abstract fun bindSpendingInsightGenerator(
        impl: LocalSpendingInsightGenerator,
    ): SpendingInsightGenerator
}
