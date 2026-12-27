package com.dumbbudget.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_preferences")
data class UserPreferencesEntity(
    @PrimaryKey val id: String = SINGLETON_ID,
    val amoledPureBlackEnabled: Boolean = false,
    val defaultCurrencyCode: String = "MXN",
    val isLocalSlmInstalled: Boolean = false,
) {
    companion object {
        const val SINGLETON_ID = "default"
    }
}
