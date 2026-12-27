package com.dumbbudget.core.ai.di

import com.dumbbudget.core.ai.OnnxTransactionClassifier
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
}
