package com.gastosph.app.core.security

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

/** Storage abstraction for the wrapped database key envelope (file-backed in production). */
interface WrappedKeyStore {
    fun read(): WrappedSecret?
    fun write(wrapped: WrappedSecret)
}

/**
 * Stores only the AES-GCM wrapped database key envelope (version + IV + ciphertext)
 * in app-private storage (`filesDir/security/db_key.bin`). Plaintext keys are never
 * written to disk (NFR-SEC-001, NFR-SEC-003).
 */
@Singleton
class PrivateFileWrappedKeyStore @Inject constructor(
    @ApplicationContext private val context: Context,
) : WrappedKeyStore {

    private val keyFile: File
        get() = File(File(context.filesDir, SECURITY_DIR), KEY_FILE_NAME)

    @Synchronized
    override fun read(): WrappedSecret? {
        val file = keyFile
        if (!file.exists()) return null
        val bytes = file.readBytes()
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            val version = input.readInt()
            check(version == ENVELOPE_VERSION) { "Unsupported wrapped key version: $version" }
            val ivLen = input.readInt()
            require(ivLen in 1..64) { "Invalid IV length: $ivLen" }
            val iv = ByteArray(ivLen)
            input.readFully(iv)
            val ctLen = input.readInt()
            require(ctLen in 1..4096) { "Invalid ciphertext length: $ctLen" }
            val ciphertext = ByteArray(ctLen)
            input.readFully(ciphertext)
            return WrappedSecret(iv = iv, ciphertext = ciphertext)
        }
    }

    @Synchronized
    override fun write(wrapped: WrappedSecret) {
        val target = keyFile
        target.parentFile?.mkdirs()
        val tempFile = File(target.parentFile, "$KEY_FILE_NAME.tmp")
        val payload = ByteArrayOutputStream().use { out ->
            DataOutputStream(out).use { data ->
                data.writeInt(ENVELOPE_VERSION)
                data.writeInt(wrapped.iv.size)
                data.write(wrapped.iv)
                data.writeInt(wrapped.ciphertext.size)
                data.write(wrapped.ciphertext)
            }
            out.toByteArray()
        }
        tempFile.writeBytes(payload)
        if (!tempFile.renameTo(target)) {
            target.writeBytes(payload)
            tempFile.delete()
        }
    }

    private companion object {
        const val SECURITY_DIR = "security"
        const val KEY_FILE_NAME = "db_key.bin"
        const val ENVELOPE_VERSION = 1
    }
}

/**
 * Manages the lifecycle of the SQLCipher database encryption key (spec §12.2, §12.3, OD-016):
 *
 * - Generates a cryptographically random 256-bit (32-byte) key completely independent of
 *   the user's 4–6 digit app PIN.
 * - Wraps the raw key using [KeystoreCipher] (Android Keystore AES-256-GCM) before storing.
 * - Unwraps on demand and returns a 64-byte lowercase ASCII hex [ByteArray] (full 256-bit
 *   entropy, zero NUL bytes, no [String] allocation on the heap) suitable for SQLCipher.
 * - Callers must zero the returned [ByteArray] immediately after handing it to SQLCipher.
 *
 * Portability note (spec §12.2): Because the wrapping key lives in this device's Android
 * Keystore, the database file itself is device-bound. Moving data to another device uses
 * the separate password-encrypted portable backup format (Phase 10).
 */
@Singleton
class DatabaseKeyManager @Inject constructor(
    private val keystoreCipher: KeystoreCipher,
    private val wrappedKeyStore: WrappedKeyStore,
) {
    private val secureRandom = SecureRandom()

    @Synchronized
    fun getOrCreatePassphraseBytes(): ByteArray {
        val rawKey = readRawKeyOrNull() ?: createAndStoreRawKey()
        return try {
            rawBytesToAsciiHex(rawKey)
        } finally {
            rawKey.fill(0)
        }
    }

    private fun readRawKeyOrNull(): ByteArray? {
        val wrapped = wrappedKeyStore.read() ?: return null
        val decrypted = keystoreCipher.decrypt(DB_KEY_ALIAS, wrapped)
        check(decrypted.size == RAW_KEY_BYTES) {
            "Unexpected database key length: ${decrypted.size}"
        }
        return decrypted
    }

    private fun createAndStoreRawKey(): ByteArray {
        val rawKey = ByteArray(RAW_KEY_BYTES)
        secureRandom.nextBytes(rawKey)
        val wrapped = keystoreCipher.encrypt(DB_KEY_ALIAS, rawKey)
        wrappedKeyStore.write(wrapped)
        return rawKey
    }

    companion object {
        const val DB_KEY_ALIAS = "gastosph_room_db_key_v1"
        const val RAW_KEY_BYTES = 32
        private val HEX_DIGITS = "0123456789abcdef".toByteArray(Charsets.US_ASCII)

        internal fun rawBytesToAsciiHex(raw: ByteArray): ByteArray {
            val hex = ByteArray(raw.size * 2)
            for (i in raw.indices) {
                val unsigned = raw[i].toInt() and 0xFF
                hex[i * 2] = HEX_DIGITS[unsigned ushr 4]
                hex[i * 2 + 1] = HEX_DIGITS[unsigned and 0x0F]
            }
            return hex
        }
    }
}
