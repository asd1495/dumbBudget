package com.dumbbudget.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.dumbbudget.core.database.entity.RecurringPaymentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecurringPaymentDao {
    @Query("SELECT * FROM recurring_payments WHERE isActive = 1 ORDER BY billingDay ASC, name ASC")
    fun observeActive(): Flow<List<RecurringPaymentEntity>>

    @Query("SELECT * FROM recurring_payments WHERE isActive = 1")
    suspend fun getAllActive(): List<RecurringPaymentEntity>

    @Query("SELECT * FROM recurring_payments WHERE id = :id")
    suspend fun getById(id: String): RecurringPaymentEntity?

    @Upsert
    suspend fun upsert(payment: RecurringPaymentEntity)

    @Query("UPDATE recurring_payments SET lastProcessedYearMonth = :yearMonth WHERE id = :id")
    suspend fun markProcessed(id: String, yearMonth: String)

    @Query("UPDATE recurring_payments SET isActive = 0 WHERE id = :id")
    suspend fun archive(id: String)
}
