package com.gastosph.app.core.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/** Encrypted blob produced by [KeystoreCipher] using authenticated encryption (AES-GCM). */
data class WrappedSecret(
    val iv: ByteArray,
    val ciphertext: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is WrappedSecret) return false
        return iv.contentEquals(other.iv) && ciphertext.contentEquals(other.ciphertext)
    }

    override fun hashCode(): Int = 31 * iv.contentHashCode() + ciphertext.contentHashCode()
}

/**
 * Abstraction for wrapping/unwrapping local secret key material with an authenticated
 * device-bound cipher (Android Keystore in production; fakeable in JVM unit tests).
 */
interface KeystoreCipher {
    fun encrypt(keyAlias: String, plaintext: ByteArray): WrappedSecret
    fun decrypt(keyAlias: String, wrapped: WrappedSecret): ByteArray
}

/**
 * Protects local key material using Android Keystore AES-256-GCM keys (NFR-SEC-003,
 * NFR-SEC-008, OD-016).
 *
 * Key material never leaves the Android Keystore; each encryption uses a fresh
 * Keystore-generated 12-byte GCM IV and 128-bit authentication tag.
 */
@Singleton
class AndroidKeystoreCipher @Inject constructor() : KeystoreCipher {

    override fun encrypt(keyAlias: String, plaintext: ByteArray): WrappedSecret {
        val secretKey = getOrCreateKey(keyAlias)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val ciphertext = cipher.doFinal(plaintext)
        return WrappedSecret(iv = cipher.iv.copyOf(), ciphertext = ciphertext)
    }

    override fun decrypt(keyAlias: String, wrapped: WrappedSecret): ByteArray {
        val secretKey = getExistingKey(keyAlias)
            ?: throw IllegalStateException("Keystore key not found for alias '$keyAlias'")
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, wrapped.iv))
        return cipher.doFinal(wrapped.ciphertext)
    }

    private fun getOrCreateKey(keyAlias: String): SecretKey {
        getExistingKey(keyAlias)?.let { return it }
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_SIZE_BITS)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun getExistingKey(keyAlias: String): SecretKey? {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val entry = keyStore.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry
        return entry?.secretKey
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_SIZE_BITS = 256
        const val GCM_TAG_BITS = 128
    }
}
