package com.dumbbudget.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dumbbudget.core.database.entity.AccountEntity
import com.dumbbudget.core.database.migration.DatabaseMigrations
import com.dumbbudget.core.database.security.DatabasePassphraseProvider
import com.dumbbudget.core.database.security.EncryptedDatabaseFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented safeguard test verifying SQLCipher encryption at rest on device/emulator:
 * 1. Data written with a valid Keystore-style passphrase can be decrypted and read back.
 * 2. Opening the same database file with an incorrect passphrase MUST fail.
 */
@RunWith(AndroidJUnit4::class)
class SqlCipherDatabaseInstrumentedTest {

    private lateinit var context: Context
    private val testDbName = "test_sqlcipher_safeguard.db"

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase(testDbName)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(testDbName)
    }

    @Test
    fun databaseReadsWithCorrectKeyAndRejectsWrongKey() = runTest {
        val validKey = ByteArray(32) { (it + 1).toByte() }
        val wrongKey = ByteArray(32) { (it + 99).toByte() }

        val validDb = openEncryptedDb(validKey)
        try {
            validDb.accountDao().upsert(
                AccountEntity(
                    id = "acc-encrypted",
                    name = "Cuenta Cifrada",
                    type = "CHECKING",
                    balanceCents = 123_456L,
                ),
            )
            val accounts = validDb.accountDao().observeActiveAccounts().first()
            assertEquals(1, accounts.size)
            assertEquals(123_456L, accounts.first().balanceCents)
        } finally {
            validDb.close()
        }

        val wrongDb = openEncryptedDb(wrongKey)
        try {
            wrongDb.accountDao().observeActiveAccounts().first()
            fail("Expected SQLCipher decryption failure when opening database with wrong passphrase")
        } catch (_: Exception) {
            // Expected: SQLCipher refuses to read ciphertext with wrong passphrase
        } finally {
            wrongDb.close()
        }
    }

    private fun openEncryptedDb(key: ByteArray): DumbBudgetDatabase {
        val provider = object : DatabasePassphraseProvider {
            override fun getOrCreatePassphrase(): ByteArray = key.copyOf()
        }
        val factory = EncryptedDatabaseFactory.createOpenHelperFactory(provider)
        return Room.databaseBuilder(context, DumbBudgetDatabase::class.java, testDbName)
            .openHelperFactory(factory)
            .addMigrations(*DatabaseMigrations.ALL)
            .build()
    }
}
