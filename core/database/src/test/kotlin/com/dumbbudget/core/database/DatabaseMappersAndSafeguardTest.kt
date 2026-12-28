package com.dumbbudget.core.database

import com.dumbbudget.core.database.mapper.toDomain
import com.dumbbudget.core.database.mapper.toEntity
import com.dumbbudget.core.database.migration.DatabaseMigrations
import com.dumbbudget.core.database.security.DatabasePassphraseProvider
import com.dumbbudget.core.database.security.EncryptedDatabaseFactory
import com.dumbbudget.core.model.Account
import com.dumbbudget.core.model.AccountType
import com.dumbbudget.core.model.Category
import com.dumbbudget.core.model.CategoryType
import com.dumbbudget.core.model.CreditCard
import com.dumbbudget.core.model.InstallmentPlan
import com.dumbbudget.core.model.RecurringPayment
import com.dumbbudget.core.model.Transaction
import com.dumbbudget.core.model.TransactionType
import com.dumbbudget.core.model.UserPreferences
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class DatabaseMappersAndSafeguardTest {

    @Test
    fun `entities round trip cleanly to domain models`() {
        val account = Account(
            id = "acc-1",
            name = "Cuenta Nómina",
            type = AccountType.CHECKING,
            balanceCents = 2_500_000L,
        )
        assertEquals(account, account.toEntity().toDomain())

        val category = Category(
            id = "cat-1",
            name = "Alimentos",
            type = CategoryType.EXPENSE,
            iconName = "restaurant",
            isDefault = true,
        )
        assertEquals(category, category.toEntity().toDomain())

        val transaction = Transaction(
            id = "tx-1",
            accountId = "acc-1",
            categoryId = "cat-1",
            amountCents = 14_500L,
            type = TransactionType.EXPENSE,
            note = "Café de especialidad",
            occurredAt = Instant.ofEpochMilli(1_760_000_000_000L),
            creditCardId = "card-1",
        )
        assertEquals(transaction, transaction.toEntity().toDomain())

        val card = CreditCard(
            id = "card-1",
            name = "Banamex Oro",
            creditLimitCents = 3_000_000L,
            currentBalanceCents = 450_000L,
            statementBalanceCents = 450_000L,
            minimumPaymentCents = 45_000L,
            cutoffDay = 12,
            paymentDueDay = 2,
            annualInterestRateBps = 6200,
        )
        assertEquals(card, card.toEntity().toDomain())

        val prefs = UserPreferences(
            amoledPureBlackEnabled = true,
            defaultCurrencyCode = "USD",
            isLocalSlmInstalled = false,
        )
        assertEquals(prefs, prefs.toEntity().toDomain())

        val recurring = RecurringPayment(
            id = "rec-1",
            name = "Netflix",
            amountCents = 21_900L,
            categoryId = "cat-subs",
            accountId = "acc-1",
            creditCardId = "card-1",
            billingDay = 15,
            lastProcessedYearMonth = "2026-04",
            isActive = true,
        )
        assertEquals(recurring, recurring.toEntity().toDomain())

        val plan = InstallmentPlan(
            id = "plan-1",
            creditCardId = "card-1",
            transactionId = "tx-1",
            description = "Laptop 12 MSI",
            principalCents = 1_200_000L,
            totalPayableCents = 1_200_000L,
            firstInstallmentCents = 100_000L,
            monthlyInstallmentCents = 100_000L,
            totalMonths = 12,
            paidMonths = 2,
            annualInterestRateBps = 0,
            startYearMonth = "2026-04",
            isActive = true,
        )
        assertEquals(plan, plan.toEntity().toDomain())

        assertEquals(1, DatabaseMigrations.MIGRATION_1_2.startVersion)
        assertEquals(2, DatabaseMigrations.MIGRATION_1_2.endVersion)
        assertEquals(2, DatabaseMigrations.MIGRATION_2_3.startVersion)
        assertEquals(3, DatabaseMigrations.MIGRATION_2_3.endVersion)
        assertEquals(2, DatabaseMigrations.ALL.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `encrypted database factory rejects empty SQLCipher passphrase`() {
        val emptyProvider = object : DatabasePassphraseProvider {
            override fun getOrCreatePassphrase(): ByteArray = ByteArray(0)
        }
        EncryptedDatabaseFactory.createOpenHelperFactory(
            passphraseProvider = emptyProvider,
            loadNativeLibrary = false,
        )
    }

    @Test
    fun `encrypted database factory returns SQLCipher SupportOpenHelperFactory for valid passphrase`() {
        val validProvider = object : DatabasePassphraseProvider {
            override fun getOrCreatePassphrase(): ByteArray = ByteArray(32) { it.toByte() }
        }
        val factory = EncryptedDatabaseFactory.createOpenHelperFactory(
            passphraseProvider = validProvider,
            loadNativeLibrary = false,
        )
        assertTrue(factory is SupportOpenHelperFactory)
    }
}
