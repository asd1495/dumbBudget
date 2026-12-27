package com.dumbbudget.core.database.security

/**
 * Provides the raw encryption passphrase used by SQLCipher to unlock the local Room database.
 * Implementations MUST back keys with Android Keystore and MUST NOT store plaintext secrets.
 */
interface DatabasePassphraseProvider {
    fun getOrCreatePassphrase(): ByteArray
}
