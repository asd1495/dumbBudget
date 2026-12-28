package com.dumbbudget.core.database

import com.dumbbudget.core.database.backup.BackupPayloadSerializer
import com.dumbbudget.core.database.backup.BackupSnapshot
import com.dumbbudget.core.database.backup.EncryptedBackupCrypto
import com.dumbbudget.core.model.Account
import com.dumbbudget.core.model.AccountType
import com.dumbbudget.core.model.Category
import com.dumbbudget.core.model.CategoryType
import com.dumbbudget.core.model.CreditCard
import com.dumbbudget.core.model.Transaction
import com.dumbbudget.core.model.TransactionType
import com.dumbbudget.core.model.UserPreferences
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import javax.crypto.AEADBadTagException

class EncryptedBackupTest {

    @Test
    fun `encrypt and decrypt round-trip preserves payload and produces distinct ciphertexts`() {
        val plaintext = """{"balanceCents":450000,"note":"Café y tacos"}""".toByteArray(Charsets.UTF_8)
        val passphrase = "MiPasswordSegura123!".toCharArray()

        val encrypted1 = EncryptedBackupCrypto.encrypt(plaintext, passphrase)
        val encrypted2 = EncryptedBackupCrypto.encrypt(plaintext, passphrase)

        assertFalse("Ciphertext must not equal plaintext", encrypted1.contentEquals(plaintext))
        assertFalse("Random salt/IV must produce unique ciphertexts", encrypted1.contentEquals(encrypted2))
        assertArrayEquals(plaintext, EncryptedBackupCrypto.decrypt(encrypted1, passphrase))
        assertArrayEquals(plaintext, EncryptedBackupCrypto.decrypt(encrypted2, passphrase))
    }

    @Test(expected = AEADBadTagException::class)
    fun `decrypt with wrong passphrase fails AES-GCM authentication`() {
        val plaintext = "datos financieros confidenciales".toByteArray(Charsets.UTF_8)
        val encrypted = EncryptedBackupCrypto.encrypt(plaintext, "PasswordCorrecta1".toCharArray())
        EncryptedBackupCrypto.decrypt(encrypted, "PasswordIncorrecta".toCharArray())
    }

    @Test(expected = AEADBadTagException::class)
    fun `decrypt rejects tampered ciphertext`() {
        val plaintext = "datos financieros confidenciales".toByteArray(Charsets.UTF_8)
        val encrypted = EncryptedBackupCrypto.encrypt(plaintext, "PasswordCorrecta1".toCharArray())
        encrypted[encrypted.lastIndex] = (encrypted[encrypted.lastIndex].toInt() xor 0xFF).toByte()
        EncryptedBackupCrypto.decrypt(encrypted, "PasswordCorrecta1".toCharArray())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `encrypt rejects passphrase shorter than 8 characters`() {
        EncryptedBackupCrypto.encrypt("test".toByteArray(), "short".toCharArray())
    }

    @Test
    fun `backup payload serializer round-trips full snapshot cleanly`() {
        val snapshot = BackupSnapshot(
            exportedAtEpochMillis = 1_760_000_000_000L,
            accounts = listOf(
                Account("acc-1", "Débito \"BBVA\"", AccountType.CHECKING, 125_000L, "MXN", true),
            ),
            categories = listOf(
                Category("cat-1", "Alimentos", CategoryType.EXPENSE, "restaurant", true),
            ),
            transactions = listOf(
                Transaction(
                    id = "tx-1",
                    accountId = "acc-1",
                    categoryId = "cat-1",
                    amountCents = 15_500L,
                    type = TransactionType.EXPENSE,
                    note = "Tacos\ncon salsa",
                    occurredAt = Instant.ofEpochMilli(1_760_000_005_000L),
                    creditCardId = null,
                ),
            ),
            creditCards = listOf(
                CreditCard("card-1", "Oro", 2_000_000L, 450_000L, 450_000L, 45_000L, 15, 5, 6200, true),
            ),
            preferences = UserPreferences(
                amoledPureBlackEnabled = true,
                defaultCurrencyCode = "USD",
                isLocalSlmInstalled = false,
            ),
        )

        val encoded = BackupPayloadSerializer.encode(snapshot)
        assertTrue(encoded.contains("\"schemaVersion\":1"))
        val decoded = BackupPayloadSerializer.decode(encoded)
        assertEquals(snapshot, decoded)
    }
}
