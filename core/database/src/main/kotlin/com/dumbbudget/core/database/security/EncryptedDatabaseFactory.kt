package com.dumbbudget.core.database.security

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteOpenHelper
import com.dumbbudget.core.database.DumbBudgetDatabase
import com.dumbbudget.core.database.migration.DatabaseMigrations
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

/**
 * Factory enforcing that [DumbBudgetDatabase] is ALWAYS created with SQLCipher encryption
 * and a non-empty Keystore-backed passphrase.
 */
object EncryptedDatabaseFactory {

    const val DATABASE_NAME = "dumbbudget_encrypted.db"
    const val MIN_PASSPHRASE_BYTES = 16

    fun createOpenHelperFactory(
        passphraseProvider: DatabasePassphraseProvider,
        loadNativeLibrary: Boolean = true,
    ): SupportSQLiteOpenHelper.Factory {
        val passphrase = passphraseProvider.getOrCreatePassphrase()
        require(passphrase.size >= MIN_PASSPHRASE_BYTES) {
            "SQLCipher passphrase must be at least $MIN_PASSPHRASE_BYTES bytes"
        }
        if (loadNativeLibrary) {
            System.loadLibrary("sqlcipher")
        }
        return SupportOpenHelperFactory(passphrase)
    }

    fun build(
        context: Context,
        passphraseProvider: DatabasePassphraseProvider,
    ): DumbBudgetDatabase {
        val openHelperFactory = createOpenHelperFactory(passphraseProvider)
        return Room.databaseBuilder(
            context.applicationContext,
            DumbBudgetDatabase::class.java,
            DATABASE_NAME,
        )
            .openHelperFactory(openHelperFactory)
            .addMigrations(*DatabaseMigrations.ALL)
            .build()
    }
}
