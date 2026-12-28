package com.dumbbudget.core.database.repository

import com.dumbbudget.core.common.date.BillingCycleDates
import com.dumbbudget.core.database.dao.AccountDao
import com.dumbbudget.core.database.dao.CreditCardDao
import com.dumbbudget.core.database.dao.RecurringPaymentDao
import com.dumbbudget.core.database.dao.TransactionDao
import com.dumbbudget.core.database.entity.RecurringPaymentEntity
import com.dumbbudget.core.database.entity.TransactionEntity
import com.dumbbudget.core.database.mapper.toDomain
import com.dumbbudget.core.database.mapper.toEntity
import com.dumbbudget.core.model.RecurringPayment
import com.dumbbudget.core.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

interface RecurringPaymentRepository {
    fun observeActive(): Flow<List<RecurringPayment>>
    suspend fun upsert(payment: RecurringPayment)
    suspend fun archive(id: String)
    suspend fun processDuePaymentsForMonth(referenceDate: LocalDate = LocalDate.now()): Int
    suspend fun applyPaymentNowForMonth(
        paymentId: String,
        referenceDate: LocalDate = LocalDate.now(),
    ): Boolean
}

@Singleton
class OfflineRecurringPaymentRepository @Inject constructor(
    private val recurringPaymentDao: RecurringPaymentDao,
    private val transactionDao: TransactionDao,
    private val accountDao: AccountDao,
    private val creditCardDao: CreditCardDao,
    private val transactionRunner: DatabaseTransactionRunner,
) : RecurringPaymentRepository {

    override fun observeActive(): Flow<List<RecurringPayment>> =
        recurringPaymentDao.observeActive().map { entities ->
            entities.map { it.toDomain() }
        }

    override suspend fun upsert(payment: RecurringPayment) {
        recurringPaymentDao.upsert(payment.toEntity())
    }

    override suspend fun archive(id: String) {
        recurringPaymentDao.archive(id)
    }

    override suspend fun processDuePaymentsForMonth(referenceDate: LocalDate): Int {
        val currentYm = YearMonth.from(referenceDate)
        val currentYmKey = currentYm.toString()

        return transactionRunner.runInTransaction {
            val activePayments = recurringPaymentDao.getAllActive()
            var postedCount = 0
            for (payment in activePayments) {
                if (payment.lastProcessedYearMonth == currentYmKey) continue
                val dueDate = BillingCycleDates.resolveDayInMonth(currentYm, payment.billingDay)
                if (dueDate.isAfter(referenceDate)) continue

                postRecurringTransaction(
                    payment = payment,
                    yearMonthKey = currentYmKey,
                    occurredAt = dueDate.atStartOfDay(ZoneId.systemDefault()).toInstant(),
                )
                postedCount++
            }
            postedCount
        }
    }

    override suspend fun applyPaymentNowForMonth(
        paymentId: String,
        referenceDate: LocalDate,
    ): Boolean {
        val currentYmKey = YearMonth.from(referenceDate).toString()
        return transactionRunner.runInTransaction {
            val payment = recurringPaymentDao.getById(paymentId) ?: return@runInTransaction false
            if (!payment.isActive || payment.lastProcessedYearMonth == currentYmKey) {
                return@runInTransaction false
            }

            postRecurringTransaction(
                payment = payment,
                yearMonthKey = currentYmKey,
                occurredAt = Instant.now(),
            )
            true
        }
    }

    private suspend fun postRecurringTransaction(
        payment: RecurringPaymentEntity,
        yearMonthKey: String,
        occurredAt: Instant,
    ) {
        transactionDao.upsert(
            TransactionEntity(
                id = UUID.randomUUID().toString(),
                accountId = payment.accountId,
                categoryId = payment.categoryId,
                amountCents = payment.amountCents,
                type = TransactionType.EXPENSE.name,
                note = "${payment.name} (Recurrente)",
                occurredAt = occurredAt,
                creditCardId = payment.creditCardId,
            ),
        )
        val cardId = payment.creditCardId
        if (cardId != null) {
            creditCardDao.adjustCurrentBalance(cardId, payment.amountCents)
        } else {
            accountDao.adjustBalance(payment.accountId, -payment.amountCents)
        }
        recurringPaymentDao.markProcessed(payment.id, yearMonthKey)
    }
}
