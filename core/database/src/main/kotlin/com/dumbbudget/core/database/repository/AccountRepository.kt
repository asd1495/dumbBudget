package com.dumbbudget.core.database.repository

import com.dumbbudget.core.database.dao.AccountDao
import com.dumbbudget.core.database.mapper.toDomain
import com.dumbbudget.core.database.mapper.toEntity
import com.dumbbudget.core.model.Account
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

interface AccountRepository {
    fun observeActiveAccounts(): Flow<List<Account>>
    suspend fun getById(id: String): Account?
    suspend fun upsert(account: Account)
    suspend fun archive(id: String)
}

@Singleton
class OfflineAccountRepository @Inject constructor(
    private val accountDao: AccountDao,
) : AccountRepository {

    override fun observeActiveAccounts(): Flow<List<Account>> =
        accountDao.observeActiveAccounts().map { entities ->
            entities.map { it.toDomain() }
        }

    override suspend fun getById(id: String): Account? =
        accountDao.getById(id)?.toDomain()

    override suspend fun upsert(account: Account) {
        accountDao.upsert(account.toEntity())
    }

    override suspend fun archive(id: String) {
        accountDao.archive(id)
    }
}
