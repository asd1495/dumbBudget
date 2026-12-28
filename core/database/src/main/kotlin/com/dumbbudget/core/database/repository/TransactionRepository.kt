package com.dumbbudget.core.database.repository

import com.dumbbudget.core.database.dao.AccountDao
import com.dumbbudget.core.database.dao.CreditCardDao
import com.dumbbudget.core.database.dao.TransactionDao
import com.dumbbudget.core.database.mapper.toDomain
import com.dumbbudget.core.database.mapper.toEntity
import com.dumbbudget.core.model.Transaction
import com.dumbbudget.core.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

interface TransactionRepository {
    fun observeAll(): Flow<List<Transaction>>
    suspend fun getById(id: String): Transaction?
    suspend fun recordTransaction(transaction: Transaction)
    suspend fun deleteTransaction(id: String)
}

@Singleton
class OfflineTransactionRepository @Inject constructor(
    private val transactionDao: TransactionDao,
    private val accountDao: AccountDao,
    private val creditCardDao: CreditCardDao,
    private val transactionRunner: DatabaseTransactionRunner,
) : TransactionRepository {

    override fun observeAll(): Flow<List<Transaction>> =
        transactionDao.observeAll().map { entities ->
            entities.map { it.toDomain() }
        }

    override suspend fun getById(id: String): Transaction? =
        transactionDao.getById(id)?.toDomain()

    override suspend fun recordTransaction(transaction: Transaction) {
        require(transaction.amountCents > 0L) { "Transaction amountCents must be positive" }

        transactionRunner.runInTransaction {
            val existing = transactionDao.getById(transaction.id)?.toDomain()
            if (existing != null) {
                applyBalanceImpact(existing, multiplier = -1L)
            }
            validateSufficientFunds(transaction)
            transactionDao.upsert(transaction.toEntity())
            applyBalanceImpact(transaction, multiplier = 1L)
        }
    }

    private suspend fun validateSufficientFunds(transaction: Transaction) {
        val cardId = transaction.creditCardId
        when (transaction.type) {
            TransactionType.INCOME -> Unit

            TransactionType.EXPENSE -> {
                if (cardId != null) {
                    val card = creditCardDao.getById(cardId) ?: return
                    val availableCredit = (card.creditLimitCents - card.currentBalanceCents).coerceAtLeast(0L)
                    require(transaction.amountCents <= availableCredit) {
                        "Crédito insuficiente en ${card.name}"
                    }
                } else {
                    val account = accountDao.getById(transaction.accountId) ?: return
                    require(transaction.amountCents <= account.balanceCents) {
                        "Saldo insuficiente en ${account.name}"
                    }
                }
            }

            TransactionType.TRANSFER -> {
                val account = accountDao.getById(transaction.accountId) ?: return
                require(transaction.amountCents <= account.balanceCents) {
                    "Saldo insuficiente en ${account.name}"
                }
            }
        }
    }

    override suspend fun deleteTransaction(id: String) {
        transactionRunner.runInTransaction {
            val existing = transactionDao.getById(id)?.toDomain() ?: return@runInTransaction
            transactionDao.deleteById(id)
            applyBalanceImpact(existing, multiplier = -1L)
        }
    }

    private suspend fun applyBalanceImpact(transaction: Transaction, multiplier: Long) {
        val amount = transaction.amountCents * multiplier
        val cardId = transaction.creditCardId

        when (transaction.type) {
            TransactionType.INCOME -> {
                accountDao.adjustBalance(transaction.accountId, amount)
            }

            TransactionType.EXPENSE -> {
                if (cardId != null) {
                    creditCardDao.adjustCurrentBalance(cardId, amount)
                } else {
                    accountDao.adjustBalance(transaction.accountId, -amount)
                }
            }

            TransactionType.TRANSFER -> {
                accountDao.adjustBalance(transaction.accountId, -amount)
                if (cardId != null) {
                    creditCardDao.adjustBalances(
                        id = cardId,
                        currentDeltaCents = -amount,
                        statementDeltaCents = -amount,
                        minimumDeltaCents = -amount,
                    )
                }
            }
        }
    }
}
