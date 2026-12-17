package com.motoveyn.app.data

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Offline-first AES-256-GCM + PBKDF2-HMAC-SHA256 encryption for .pnav backup vaults.
 */
object VaultCrypto {
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val ITERATIONS = 65_536
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128

    fun encrypt(plainText: ByteArray, password: String): ByteArray {
        val rng = SecureRandom()
        val salt = ByteArray(SALT_LEN).also { rng.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { rng.nextBytes(it) }
        val key = deriveKey(password, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val cipherText = cipher.doFinal(plainText)

        return ByteArray(SALT_LEN + IV_LEN + cipherText.size).apply {
            System.arraycopy(salt, 0, this, 0, SALT_LEN)
            System.arraycopy(iv, 0, this, SALT_LEN, IV_LEN)
            System.arraycopy(cipherText, 0, this, SALT_LEN + IV_LEN, cipherText.size)
        }
    }

    fun decrypt(payload: ByteArray, password: String): ByteArray {
        require(payload.size > SALT_LEN + IV_LEN) { "Invalid .pnav payload" }
        val salt = payload.copyOfRange(0, SALT_LEN)
        val iv = payload.copyOfRange(SALT_LEN, SALT_LEN + IV_LEN)
        val cipherText = payload.copyOfRange(SALT_LEN + IV_LEN, payload.size)
        val key = deriveKey(password, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(cipherText)
    }

    internal fun deriveKey(password: String, salt: ByteArray, rounds: Int = ITERATIONS): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, rounds, KEY_BITS)
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }
}
