package com.dumbbudget.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.dumbbudget.core.database.entity.CreditCardEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CreditCardDao {
    @Query("SELECT * FROM credit_cards WHERE isActive = 1 ORDER BY paymentDueDay ASC")
    fun observeActiveCards(): Flow<List<CreditCardEntity>>

    @Query("SELECT * FROM credit_cards WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CreditCardEntity?

    @Upsert
    suspend fun upsert(card: CreditCardEntity)

    @Query("UPDATE credit_cards SET currentBalanceCents = MAX(0, currentBalanceCents + :deltaCents) WHERE id = :id")
    suspend fun adjustCurrentBalance(id: String, deltaCents: Long)

    @Query(
        """
        UPDATE credit_cards
        SET currentBalanceCents = MAX(0, currentBalanceCents + :currentDeltaCents),
            statementBalanceCents = MAX(0, statementBalanceCents + :statementDeltaCents),
            minimumPaymentCents = MAX(0, MIN(MAX(0, statementBalanceCents + :statementDeltaCents), minimumPaymentCents + :minimumDeltaCents))
        WHERE id = :id
        """,
    )
    suspend fun adjustBalances(
        id: String,
        currentDeltaCents: Long,
        statementDeltaCents: Long,
        minimumDeltaCents: Long,
    )

    @Query("UPDATE credit_cards SET isActive = 0 WHERE id = :id")
    suspend fun archive(id: String)
}
