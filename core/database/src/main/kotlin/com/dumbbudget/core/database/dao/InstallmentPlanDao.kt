package com.dumbbudget.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.dumbbudget.core.database.entity.InstallmentPlanEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface InstallmentPlanDao {
    @Query("SELECT * FROM installment_plans WHERE isActive = 1 ORDER BY startYearMonth DESC, description ASC")
    fun observeActive(): Flow<List<InstallmentPlanEntity>>

    @Query(
        "SELECT * FROM installment_plans WHERE isActive = 1 AND creditCardId = :creditCardId " +
            "ORDER BY startYearMonth DESC, description ASC",
    )
    fun observeActiveForCard(creditCardId: String): Flow<List<InstallmentPlanEntity>>

    @Query("SELECT * FROM installment_plans WHERE id = :id")
    suspend fun getById(id: String): InstallmentPlanEntity?

    @Upsert
    suspend fun upsert(plan: InstallmentPlanEntity)

    @Query("UPDATE installment_plans SET isActive = 0 WHERE id = :id")
    suspend fun archive(id: String)
}
