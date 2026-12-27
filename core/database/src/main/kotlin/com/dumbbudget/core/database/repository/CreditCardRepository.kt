package com.dumbbudget.core.database.repository

import com.dumbbudget.core.database.dao.CreditCardDao
import com.dumbbudget.core.database.mapper.toDomain
import com.dumbbudget.core.database.mapper.toEntity
import com.dumbbudget.core.model.CreditCard
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

interface CreditCardRepository {
    fun observeActiveCards(): Flow<List<CreditCard>>
    suspend fun getById(id: String): CreditCard?
    suspend fun upsert(card: CreditCard)
    suspend fun archive(id: String)
}

@Singleton
class OfflineCreditCardRepository @Inject constructor(
    private val creditCardDao: CreditCardDao,
) : CreditCardRepository {

    override fun observeActiveCards(): Flow<List<CreditCard>> =
        creditCardDao.observeActiveCards().map { entities ->
            entities.map { it.toDomain() }
        }

    override suspend fun getById(id: String): CreditCard? =
        creditCardDao.getById(id)?.toDomain()

    override suspend fun upsert(card: CreditCard) {
        creditCardDao.upsert(card.toEntity())
    }

    override suspend fun archive(id: String) {
        creditCardDao.archive(id)
    }
}
