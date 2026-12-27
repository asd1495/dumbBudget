package com.dumbbudget.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.dumbbudget.core.database.dao.AccountDao
import com.dumbbudget.core.database.dao.CategoryDao
import com.dumbbudget.core.database.dao.CreditCardDao
import com.dumbbudget.core.database.dao.TransactionDao
import com.dumbbudget.core.database.dao.UserPreferencesDao
import com.dumbbudget.core.database.entity.AccountEntity
import com.dumbbudget.core.database.entity.CategoryEntity
import com.dumbbudget.core.database.entity.CreditCardEntity
import com.dumbbudget.core.database.entity.TransactionEntity
import com.dumbbudget.core.database.entity.UserPreferencesEntity
import java.time.Instant

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        CreditCardEntity::class,
        UserPreferencesEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
@TypeConverters(DumbBudgetTypeConverters::class)
abstract class DumbBudgetDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun creditCardDao(): CreditCardDao
    abstract fun userPreferencesDao(): UserPreferencesDao
}

class DumbBudgetTypeConverters {
    @TypeConverter
    fun instantToEpochMillis(value: Instant?): Long? = value?.toEpochMilli()

    @TypeConverter
    fun epochMillisToInstant(value: Long?): Instant? = value?.let(Instant::ofEpochMilli)
}
