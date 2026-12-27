package com.dumbbudget.core.database.repository

import com.dumbbudget.core.database.dao.CategoryDao
import com.dumbbudget.core.database.mapper.toDomain
import com.dumbbudget.core.database.mapper.toEntity
import com.dumbbudget.core.database.seed.DefaultCategoriesSeed
import com.dumbbudget.core.model.Category
import com.dumbbudget.core.model.CategoryType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

interface CategoryRepository {
    fun observeAll(): Flow<List<Category>>
    fun observeByType(type: CategoryType): Flow<List<Category>>
    suspend fun getById(id: String): Category?
    suspend fun upsert(category: Category)
    suspend fun seedDefaultCategoriesIfEmpty()
}

@Singleton
class OfflineCategoryRepository @Inject constructor(
    private val categoryDao: CategoryDao,
) : CategoryRepository {

    override fun observeAll(): Flow<List<Category>> =
        categoryDao.observeAll().map { entities ->
            entities.map { it.toDomain() }
        }

    override fun observeByType(type: CategoryType): Flow<List<Category>> =
        categoryDao.observeByType(type.name).map { entities ->
            entities.map { it.toDomain() }
        }

    override suspend fun getById(id: String): Category? =
        categoryDao.getById(id)?.toDomain()

    override suspend fun upsert(category: Category) {
        categoryDao.upsert(category.toEntity())
    }

    override suspend fun seedDefaultCategoriesIfEmpty() {
        if (categoryDao.count() == 0) {
            categoryDao.upsertAll(DefaultCategoriesSeed.categories.map { it.toEntity() })
        }
    }
}
