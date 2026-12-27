package com.dumbbudget.core.database.repository

import com.dumbbudget.core.database.dao.UserPreferencesDao
import com.dumbbudget.core.database.entity.UserPreferencesEntity
import com.dumbbudget.core.database.mapper.toDomain
import com.dumbbudget.core.database.mapper.toEntity
import com.dumbbudget.core.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

interface UserPreferencesRepository {
    fun observePreferences(): Flow<UserPreferences>
    suspend fun setAmoledPureBlack(enabled: Boolean)
    suspend fun setDefaultCurrencyCode(currencyCode: String)
    suspend fun setLocalSlmInstalled(installed: Boolean)
}

@Singleton
class OfflineUserPreferencesRepository @Inject constructor(
    private val userPreferencesDao: UserPreferencesDao,
) : UserPreferencesRepository {

    override fun observePreferences(): Flow<UserPreferences> =
        userPreferencesDao.observe().map { entity ->
            entity?.toDomain() ?: UserPreferences()
        }

    override suspend fun setAmoledPureBlack(enabled: Boolean) {
        update { it.copy(amoledPureBlackEnabled = enabled) }
    }

    override suspend fun setDefaultCurrencyCode(currencyCode: String) {
        val normalized = currencyCode.trim().uppercase()
        require(normalized.length == 3) { "Currency code must be an ISO-4217 3-letter code" }
        update { it.copy(defaultCurrencyCode = normalized) }
    }

    override suspend fun setLocalSlmInstalled(installed: Boolean) {
        update { it.copy(isLocalSlmInstalled = installed) }
    }

    private suspend fun update(transform: (UserPreferences) -> UserPreferences) {
        val current = userPreferencesDao.get(UserPreferencesEntity.SINGLETON_ID)?.toDomain()
            ?: UserPreferences()
        userPreferencesDao.upsert(transform(current).toEntity())
    }
}
