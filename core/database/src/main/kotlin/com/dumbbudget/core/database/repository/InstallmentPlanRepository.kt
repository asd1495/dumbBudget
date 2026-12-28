package com.dumbbudget.core.database.repository

import com.dumbbudget.core.database.dao.CreditCardDao
import com.dumbbudget.core.database.dao.InstallmentPlanDao
import com.dumbbudget.core.database.dao.TransactionDao
import com.dumbbudget.core.database.mapper.toDomain
import com.dumbbudget.core.database.mapper.toEntity
import com.dumbbudget.core.model.InstallmentPlan
import com.dumbbudget.core.model.Transaction
import com.dumbbudget.core.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

interface InstallmentPlanRepository {
    fun observeActive(): Flow<List<InstallmentPlan>>
    fun observeActiveForCard(creditCardId: String): Flow<List<InstallmentPlan>>
    suspend fun recordInstallmentPurchase(transaction: Transaction, plan: InstallmentPlan)
    suspend fun recordInstallmentPaid(planId: String)
    suspend fun archive(planId: String)
}

@Singleton
class OfflineInstallmentPlanRepository @Inject constructor(
    private val installmentPlanDao: InstallmentPlanDao,
    private val transactionDao: TransactionDao,
    private val creditCardDao: CreditCardDao,
    private val transactionRunner: DatabaseTransactionRunner,
) : InstallmentPlanRepository {

    override fun observeActive(): Flow<List<InstallmentPlan>> =
        installmentPlanDao.observeActive().map { entities ->
            entities.map { it.toDomain() }
        }

    override fun observeActiveForCard(creditCardId: String): Flow<List<InstallmentPlan>> =
        installmentPlanDao.observeActiveForCard(creditCardId).map { entities ->
            entities.map { it.toDomain() }
        }

    override suspend fun recordInstallmentPurchase(transaction: Transaction, plan: InstallmentPlan) {
        require(transaction.type == TransactionType.EXPENSE) {
            "Installment purchases must be EXPENSE transactions"
        }
        require(transaction.creditCardId == plan.creditCardId) {
            "Transaction creditCardId must match InstallmentPlan creditCardId"
        }

        transactionRunner.runInTransaction {
            val card = creditCardDao.getById(plan.creditCardId)
            if (card != null) {
                val availableCredit = (card.creditLimitCents - card.currentBalanceCents).coerceAtLeast(0L)
                require(plan.totalPayableCents <= availableCredit) {
                    "Crédito insuficiente en ${card.name} para diferir esta compra"
                }
            }
            transactionDao.upsert(transaction.toEntity())
            // Total financed amount blocks the card's available credit immediately.
            creditCardDao.adjustCurrentBalance(plan.creditCardId, plan.totalPayableCents)
            installmentPlanDao.upsert(plan.toEntity())
        }
    }

    override suspend fun recordInstallmentPaid(planId: String) {
        transactionRunner.runInTransaction {
            val existing = installmentPlanDao.getById(planId) ?: return@runInTransaction
            val nextPaid = (existing.paidMonths + 1).coerceAtMost(existing.totalMonths)
            val stillActive = nextPaid < existing.totalMonths
            installmentPlanDao.upsert(
                existing.copy(
                    paidMonths = nextPaid,
                    isActive = stillActive,
                ),
            )
        }
    }

    override suspend fun archive(planId: String) {
        installmentPlanDao.archive(planId)
    }
}
