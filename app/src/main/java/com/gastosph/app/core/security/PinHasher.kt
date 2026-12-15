package com.gastosph.app.core.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/** Salted PBKDF2 PIN verifier record stored in security metadata (never plaintext PIN). */
data class PinHashRecord(
    val salt: ByteArray,
    val hash: ByteArray,
    val iterations: Int,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PinHashRecord) return false
        return iterations == other.iterations &&
            salt.contentEquals(other.salt) &&
            hash.contentEquals(other.hash)
    }

    override fun hashCode(): Int {
        var result = salt.contentHashCode()
        result = 31 * result + hash.contentHashCode()
        result = 31 * result + iterations
        return result
    }
}

/**
 * Vetted PIN hashing and verification using PBKDF2-HMAC-SHA256 with a unique random
 * 128-bit salt and OWASP-recommended work factor (spec FR-AUTH-006, FR-AUTH-008, NFR-SEC-008).
 *
 * Accepts [CharArray] so callers can clear sensitive PIN characters from memory immediately.
 */
@Singleton
class PinHasher @Inject constructor() {

    private val secureRandom = SecureRandom()

    /**
     * Validates that [pin] matches the required 4–6 ASCII digit policy (FR-SET-005).
     */
    fun isValidPinFormat(pin: CharArray): Boolean =
        pin.size in MIN_PIN_LENGTH..MAX_PIN_LENGTH && pin.all { it in '0'..'9' }

    /**
     * Derives a salted PBKDF2-HMAC-SHA256 verifier for [pin].
     * @throws IllegalArgumentException if [pin] does not satisfy [isValidPinFormat].
     */
    fun hash(pin: CharArray, iterations: Int = DEFAULT_ITERATIONS): PinHashRecord {
        require(isValidPinFormat(pin)) { "PIN must be $MIN_PIN_LENGTH to $MAX_PIN_LENGTH ASCII digits" }
        require(iterations >= MIN_ALLOWED_ITERATIONS) { "PBKDF2 iterations too low" }
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val derived = derive(pin, salt, iterations)
        return PinHashRecord(salt = salt, hash = derived, iterations = iterations)
    }

    /**
     * Constant-time verification of [candidatePin] against a stored [record].
     */
    fun verify(candidatePin: CharArray, record: PinHashRecord): Boolean {
        if (!isValidPinFormat(candidatePin)) return false
        if (record.salt.isEmpty() || record.hash.isEmpty() || record.iterations < MIN_ALLOWED_ITERATIONS) {
            return false
        }
        val candidateHash = derive(candidatePin, record.salt, record.iterations)
        return try {
            MessageDigest.isEqual(candidateHash, record.hash)
        } finally {
            candidateHash.fill(0)
        }
    }

    private fun derive(pin: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin, salt, iterations, DERIVED_KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    companion object {
        const val MIN_PIN_LENGTH = 4
        const val MAX_PIN_LENGTH = 6
        const val SALT_BYTES = 16
        const val DERIVED_KEY_BITS = 256
        const val DEFAULT_ITERATIONS = 210_000
        const val MIN_ALLOWED_ITERATIONS = 10_000
        private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    }
}
