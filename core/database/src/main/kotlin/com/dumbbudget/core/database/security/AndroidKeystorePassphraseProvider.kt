package com.dumbbudget.core.database.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Generates and persists a random 256-bit SQLCipher passphrase wrapped with a hardware-backed
 * AES-256-GCM key managed by the Android Keystore System.
 *
 * The wrapped blob is stored exclusively in [Context.getNoBackupFilesDir] so it is never
 * included in unencrypted cloud backups.
 */
@Singleton
class AndroidKeystorePassphraseProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) : DatabasePassphraseProvider {

    private val lock = Any()

    override fun getOrCreatePassphrase(): ByteArray = synchronized(lock) {
        val secretKey = getOrCreateMasterKey()
        val encryptedFile = File(context.noBackupFilesDir, PASSPHRASE_FILE_NAME)

        if (encryptedFile.exists()) {
            decryptPassphrase(encryptedFile.readBytes(), secretKey)
        } else {
            val rawPassphrase = ByteArray(PASSPHRASE_SIZE_BYTES).also {
                SecureRandom().nextBytes(it)
            }
            val encryptedBlob = encryptPassphrase(rawPassphrase, secretKey)
            encryptedFile.writeBytes(encryptedBlob)
            rawPassphrase
        }
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE_PROVIDER).apply {
            load(null)
        }
        val existingKey = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existingKey != null) {
            return existingKey
        }

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE_PROVIDER,
        )
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(AES_KEY_SIZE_BITS)
            .setRandomizedEncryptionRequired(true)
            .build()

        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun encryptPassphrase(passphrase: ByteArray, secretKey: SecretKey): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(passphrase)

        return ByteBuffer.allocate(Int.SIZE_BYTES + iv.size + ciphertext.size)
            .putInt(iv.size)
            .put(iv)
            .put(ciphertext)
            .array()
    }

    private fun decryptPassphrase(blob: ByteArray, secretKey: SecretKey): ByteArray {
        require(blob.size > Int.SIZE_BYTES) { "Corrupted encrypted passphrase payload" }
        val buffer = ByteBuffer.wrap(blob)
        val ivLength = buffer.int
        require(ivLength in 1..MAX_IV_LENGTH_BYTES && blob.size > Int.SIZE_BYTES + ivLength) {
            "Invalid GCM IV length in passphrase payload"
        }

        val iv = ByteArray(ivLength)
        buffer.get(iv)
        val ciphertext = ByteArray(buffer.remaining())
        buffer.get(ciphertext)

        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    private companion object {
        const val ANDROID_KEYSTORE_PROVIDER = "AndroidKeyStore"
        const val KEY_ALIAS = "dumbbudget_sqlcipher_master_key"
        const val PASSPHRASE_FILE_NAME = "dumbbudget_db_passphrase.enc"
        const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        const val AES_KEY_SIZE_BITS = 256
        const val GCM_TAG_LENGTH_BITS = 128
        const val PASSPHRASE_SIZE_BYTES = 32
        const val MAX_IV_LENGTH_BYTES = 32
    }
}
