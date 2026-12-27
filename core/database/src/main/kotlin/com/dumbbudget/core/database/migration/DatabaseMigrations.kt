package com.dumbbudget.core.database.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseMigrations {

    const val CREATE_USER_PREFERENCES_TABLE_SQL = """
        CREATE TABLE IF NOT EXISTS `user_preferences` (
            `id` TEXT NOT NULL,
            `amoledPureBlackEnabled` INTEGER NOT NULL,
            `defaultCurrencyCode` TEXT NOT NULL,
            `isLocalSlmInstalled` INTEGER NOT NULL,
            PRIMARY KEY(`id`)
        )
    """

    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(CREATE_USER_PREFERENCES_TABLE_SQL)
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2)
}
