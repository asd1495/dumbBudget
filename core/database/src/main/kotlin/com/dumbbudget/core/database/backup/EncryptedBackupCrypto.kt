package com.dumbbudget.core.database.backup

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * End-to-end AES-256-GCM backup encryption using PBKDF2-HMAC-SHA256 key derivation
 * from a user-supplied passphrase (SAFEGUARD.md Section 2).
 *
 * Binary layout:
 * - Magic header: "DBKP" (4 bytes)
 * - Format version: 1 (1 byte)
 * - PBKDF2 salt: 16 random bytes
 * - GCM IV / nonce: 12 random bytes
 * - AES-256-GCM ciphertext + 128-bit authentication tag
 */
object EncryptedBackupCrypto {

    const val MIN_PASSPHRASE_LENGTH = 8

    private val MAGIC = byteArrayOf('D'.code.toByte(), 'B'.code.toByte(), 'K'.code.toByte(), 'P'.code.toByte())
    private const val FORMAT_VERSION: Byte = 1
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128
    private const val PBKDF2_ITERATIONS = 210_000
    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"

    fun encrypt(plaintext: ByteArray, passphrase: CharArray): ByteArray {
        require(passphrase.size >= MIN_PASSPHRASE_LENGTH) {
            "La contraseña debe tener al menos $MIN_PASSPHRASE_LENGTH caracteres."
        }
        val secureRandom = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(secureRandom::nextBytes)
        val iv = ByteArray(IV_BYTES).also(secureRandom::nextBytes)

        val keyBytes = deriveKeyBytes(passphrase, salt)
        return try {
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(keyBytes, "AES"),
                GCMParameterSpec(GCM_TAG_BITS, iv),
            )
            cipher.updateAAD(buildAad(salt))
            val ciphertext = cipher.doFinal(plaintext)

            ByteBuffer.allocate(MAGIC.size + 1 + SALT_BYTES + IV_BYTES + ciphertext.size)
                .put(MAGIC)
                .put(FORMAT_VERSION)
                .put(salt)
                .put(iv)
                .put(ciphertext)
                .array()
        } finally {
            keyBytes.fill(0)
        }
    }

    fun decrypt(encryptedPayload: ByteArray, passphrase: CharArray): ByteArray {
        require(passphrase.size >= MIN_PASSPHRASE_LENGTH) {
            "La contraseña debe tener al menos $MIN_PASSPHRASE_LENGTH caracteres."
        }
        val minHeaderSize = MAGIC.size + 1 + SALT_BYTES + IV_BYTES + (GCM_TAG_BITS / 8)
        require(encryptedPayload.size >= minHeaderSize) {
            "Archivo de respaldo inválido o corrupto."
        }

        val buffer = ByteBuffer.wrap(encryptedPayload)
        val headerMagic = ByteArray(MAGIC.size)
        buffer.get(headerMagic)
        require(headerMagic.contentEquals(MAGIC)) {
            "El archivo no es un respaldo cifrado de dumbBudget."
        }

        val version = buffer.get()
        require(version == FORMAT_VERSION) {
            "Versión de respaldo no soportada: $version"
        }

        val salt = ByteArray(SALT_BYTES)
        buffer.get(salt)
        val iv = ByteArray(IV_BYTES)
        buffer.get(iv)
        val ciphertext = ByteArray(buffer.remaining())
        buffer.get(ciphertext)

        val keyBytes = deriveKeyBytes(passphrase, salt)
        return try {
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(keyBytes, "AES"),
                GCMParameterSpec(GCM_TAG_BITS, iv),
            )
            cipher.updateAAD(buildAad(salt))
            cipher.doFinal(ciphertext)
        } finally {
            keyBytes.fill(0)
        }
    }

    private fun deriveKeyBytes(passphrase: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(passphrase, salt, PBKDF2_ITERATIONS, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun buildAad(salt: ByteArray): ByteArray =
        ByteBuffer.allocate(MAGIC.size + 1 + salt.size)
            .put(MAGIC)
            .put(FORMAT_VERSION)
            .put(salt)
            .array()
}
