package com.gastosph.app.core.backup

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/** Parsed unencrypted header metadata from a `.gastosph` backup container. */
data class BackupContainerHeader(
    val formatVersion: Int,
    val kdfIterations: Int,
    val salt: ByteArray,
    val iv: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BackupContainerHeader) return false
        return formatVersion == other.formatVersion &&
            kdfIterations == other.kdfIterations &&
            salt.contentEquals(other.salt) &&
            iv.contentEquals(other.iv)
    }

    override fun hashCode(): Int {
        var result = formatVersion
        result = 31 * result + kdfIterations
        result = 31 * result + salt.contentHashCode()
        result = 31 * result + iv.contentHashCode()
        return result
    }
}

sealed class BackupCryptoException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class InvalidFormat(message: String) : BackupCryptoException(message)
    class UnsupportedVersion(version: Int) : BackupCryptoException("Unsupported backup container version: $version")
    class AuthenticationFailed(cause: Throwable? = null) :
        BackupCryptoException("Wrong backup password or corrupted backup file.", cause)
}

/**
 * Portable password-encrypted container for `.gastosph` local backups
 * (spec FR-BKP-002, FR-BKP-003, FR-BKP-007, NFR-SEC-008, OD-017).
 *
 * Container binary layout:
 * - 8 bytes  : ASCII magic `"GASTOSPH"`
 * - 4 bytes  : format version (`1`, big-endian Int)
 * - 4 bytes  : PBKDF2 iteration count (big-endian Int)
 * - 4 bytes  : salt length (`16`) + salt bytes
 * - 4 bytes  : GCM IV length (`12`) + IV bytes
 * - remaining: AES-256-GCM ciphertext + 16-byte authentication tag
 *
 * The entire binary header is passed as GCM Additional Authenticated Data (AAD),
 * so modifying any header byte, salt, IV, or ciphertext causes decryption to fail
 * with [BackupCryptoException.AuthenticationFailed].
 */
@Singleton
class BackupCryptoContainer @Inject constructor() {

    private val secureRandom = SecureRandom()

    /** Validates container magic bytes and header structure without decrypting. */
    fun inspectHeader(containerBytes: ByteArray): BackupContainerHeader =
        parseContainer(containerBytes).first

    /** Encrypts [plaintextPayload] with a key derived from [password] via PBKDF2-HMAC-SHA256. */
    fun encrypt(
        plaintextPayload: ByteArray,
        password: CharArray,
        kdfIterations: Int = DEFAULT_KDF_ITERATIONS,
    ): ByteArray {
        require(password.size >= MIN_PASSWORD_LENGTH) {
            "Backup password must be at least $MIN_PASSWORD_LENGTH characters."
        }
        require(kdfIterations in MIN_KDF_ITERATIONS..MAX_KDF_ITERATIONS) {
            "Unsupported KDF iteration count: $kdfIterations"
        }

        val salt = ByteArray(SALT_BYTES).also(secureRandom::nextBytes)
        val iv = ByteArray(IV_BYTES).also(secureRandom::nextBytes)

        val headerBytes = ByteArrayOutputStream().use { out ->
            DataOutputStream(out).use { data ->
                data.write(MAGIC_BYTES)
                data.writeInt(FORMAT_VERSION)
                data.writeInt(kdfIterations)
                data.writeInt(salt.size)
                data.write(salt)
                data.writeInt(iv.size)
                data.write(iv)
            }
            out.toByteArray()
        }

        val keyBytes = deriveAesKey(password, salt, kdfIterations)
        return try {
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(keyBytes, KEY_ALGORITHM),
                GCMParameterSpec(GCM_TAG_BITS, iv),
            )
            cipher.updateAAD(headerBytes)
            val ciphertext = cipher.doFinal(plaintextPayload)

            ByteArrayOutputStream(headerBytes.size + ciphertext.size).use { out ->
                out.write(headerBytes)
                out.write(ciphertext)
                out.toByteArray()
            }
        } finally {
            keyBytes.fill(0)
        }
    }

    /**
     * Authenticates and decrypts [containerBytes] using [password].
     * @throws BackupCryptoException.InvalidFormat if the file is not a GastosPH backup.
     * @throws BackupCryptoException.UnsupportedVersion if the format version is unknown.
     * @throws BackupCryptoException.AuthenticationFailed if password is wrong or data is tampered.
     */
    fun decrypt(containerBytes: ByteArray, password: CharArray): ByteArray {
        val (header, headerBytes, ciphertext) = parseContainer(containerBytes)
        if (password.isEmpty()) {
            throw BackupCryptoException.AuthenticationFailed()
        }
        val keyBytes = deriveAesKey(password, header.salt, header.kdfIterations)
        return try {
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(keyBytes, KEY_ALGORITHM),
                GCMParameterSpec(GCM_TAG_BITS, header.iv),
            )
            cipher.updateAAD(headerBytes)
            cipher.doFinal(ciphertext)
        } catch (e: AEADBadTagException) {
            throw BackupCryptoException.AuthenticationFailed(e)
        } catch (e: Exception) {
            throw BackupCryptoException.AuthenticationFailed(e)
        } finally {
            keyBytes.fill(0)
        }
    }

    private fun parseContainer(
        containerBytes: ByteArray,
    ): Triple<BackupContainerHeader, ByteArray, ByteArray> {
        if (containerBytes.size < MIN_CONTAINER_BYTES) {
            throw BackupCryptoException.InvalidFormat("File is too small to be a valid GastosPH backup.")
        }

        val stream = ByteArrayInputStream(containerBytes)
        val data = DataInputStream(stream)

        val magic = ByteArray(MAGIC_BYTES.size)
        data.readFully(magic)
        if (!magic.contentEquals(MAGIC_BYTES)) {
            throw BackupCryptoException.InvalidFormat("Selected file is not a GastosPH encrypted backup.")
        }

        val version = data.readInt()
        if (version != FORMAT_VERSION) {
            throw BackupCryptoException.UnsupportedVersion(version)
        }

        val iterations = data.readInt()
        if (iterations !in MIN_KDF_ITERATIONS..MAX_KDF_ITERATIONS) {
            throw BackupCryptoException.InvalidFormat("Backup header contains invalid KDF parameters.")
        }

        val saltLen = data.readInt()
        if (saltLen !in 16..64 || saltLen > stream.available()) {
            throw BackupCryptoException.InvalidFormat("Backup header contains invalid salt length.")
        }
        val salt = ByteArray(saltLen).also(data::readFully)

        val ivLen = data.readInt()
        if (ivLen !in 12..32 || ivLen > stream.available()) {
            throw BackupCryptoException.InvalidFormat("Backup header contains invalid IV length.")
        }
        val iv = ByteArray(ivLen).also(data::readFully)

        val ciphertextLen = stream.available()
        if (ciphertextLen < GCM_TAG_BYTES) {
            throw BackupCryptoException.InvalidFormat("Backup payload is truncated or corrupted.")
        }
        val headerLength = containerBytes.size - ciphertextLen
        val headerBytes = containerBytes.copyOfRange(0, headerLength)
        val ciphertext = containerBytes.copyOfRange(headerLength, containerBytes.size)

        return Triple(
            BackupContainerHeader(
                formatVersion = version,
                kdfIterations = iterations,
                salt = salt,
                iv = iv,
            ),
            headerBytes,
            ciphertext,
        )
    }

    private fun deriveAesKey(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance(KDF_ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    companion object {
        const val FILE_EXTENSION = "gastosph"
        const val FORMAT_VERSION = 1
        const val MIN_PASSWORD_LENGTH = 8
        const val DEFAULT_KDF_ITERATIONS = 210_000
        const val MIN_KDF_ITERATIONS = 10_000
        const val MAX_KDF_ITERATIONS = 2_000_000

        private val MAGIC_BYTES = "GASTOSPH".toByteArray(Charsets.US_ASCII)
        private const val SALT_BYTES = 16
        private const val IV_BYTES = 12
        private const val KEY_BITS = 256
        private const val GCM_TAG_BITS = 128
        private const val GCM_TAG_BYTES = GCM_TAG_BITS / 8
        private const val MIN_CONTAINER_BYTES = 8 + 4 + 4 + 4 + 16 + 4 + 12 + GCM_TAG_BYTES

        private const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
        private const val KEY_ALGORITHM = "AES"
        private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
