package com.dumbbudget.core.database.repository

import androidx.room.withTransaction
import com.dumbbudget.core.database.DumbBudgetDatabase
import javax.inject.Inject
import javax.inject.Singleton

interface DatabaseTransactionRunner {
    suspend fun <R> runInTransaction(block: suspend () -> R): R
}

@Singleton
class RoomTransactionRunner @Inject constructor(
    private val database: DumbBudgetDatabase,
) : DatabaseTransactionRunner {
    override suspend fun <R> runInTransaction(block: suspend () -> R): R =
        database.withTransaction(block)
}
