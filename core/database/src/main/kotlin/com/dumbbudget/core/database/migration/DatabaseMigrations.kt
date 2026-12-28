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

    const val CREATE_RECURRING_PAYMENTS_TABLE_SQL = """
        CREATE TABLE IF NOT EXISTS `recurring_payments` (
            `id` TEXT NOT NULL,
            `name` TEXT NOT NULL,
            `amountCents` INTEGER NOT NULL,
            `categoryId` TEXT NOT NULL,
            `accountId` TEXT NOT NULL,
            `creditCardId` TEXT,
            `billingDay` INTEGER NOT NULL,
            `lastProcessedYearMonth` TEXT,
            `isActive` INTEGER NOT NULL,
            PRIMARY KEY(`id`)
        )
    """

    const val CREATE_INSTALLMENT_PLANS_TABLE_SQL = """
        CREATE TABLE IF NOT EXISTS `installment_plans` (
            `id` TEXT NOT NULL,
            `creditCardId` TEXT NOT NULL,
            `transactionId` TEXT NOT NULL,
            `description` TEXT NOT NULL,
            `principalCents` INTEGER NOT NULL,
            `totalPayableCents` INTEGER NOT NULL,
            `firstInstallmentCents` INTEGER NOT NULL,
            `monthlyInstallmentCents` INTEGER NOT NULL,
            `totalMonths` INTEGER NOT NULL,
            `paidMonths` INTEGER NOT NULL,
            `annualInterestRateBps` INTEGER NOT NULL,
            `startYearMonth` TEXT NOT NULL,
            `isActive` INTEGER NOT NULL,
            PRIMARY KEY(`id`)
        )
    """

    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(CREATE_RECURRING_PAYMENTS_TABLE_SQL)
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_recurring_payments_accountId` ON `recurring_payments` (`accountId`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_recurring_payments_creditCardId` ON `recurring_payments` (`creditCardId`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_recurring_payments_categoryId` ON `recurring_payments` (`categoryId`)",
            )
            db.execSQL(CREATE_INSTALLMENT_PLANS_TABLE_SQL)
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_installment_plans_creditCardId` ON `installment_plans` (`creditCardId`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_installment_plans_transactionId` ON `installment_plans` (`transactionId`)",
            )
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
}
