package com.gastosph.app.core.backup

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.fail
import org.junit.Test

class BackupCryptoContainerTest {

    private val container = BackupCryptoContainer()
    private val fastIterations = BackupCryptoContainer.MIN_KDF_ITERATIONS

    @Test
    fun `encrypts and decrypts payload with unique salt and iv`() {
        val plaintext = "GastosPH sensitive offline financial payload".toByteArray(Charsets.UTF_8)
        val password = "StrongBackupPassword!2026".toCharArray()

        val encrypted1 = container.encrypt(plaintext, password, kdfIterations = fastIterations)
        val encrypted2 = container.encrypt(plaintext, password, kdfIterations = fastIterations)

        assertFalse("Identical payloads must encrypt to distinct ciphertexts", encrypted1.contentEquals(encrypted2))

        val header = container.inspectHeader(encrypted1)
        assertEquals(BackupCryptoContainer.FORMAT_VERSION, header.formatVersion)
        assertEquals(fastIterations, header.kdfIterations)

        val decrypted = container.decrypt(encrypted1, password)
        assertArrayEquals(plaintext, decrypted)
    }

    @Test(expected = BackupCryptoException.AuthenticationFailed::class)
    fun `wrong password is rejected with AuthenticationFailed`() {
        val encrypted = container.encrypt(
            "secret".toByteArray(),
            "CorrectPassword99".toCharArray(),
            kdfIterations = fastIterations,
        )
        container.decrypt(encrypted, "WrongPassword99".toCharArray())
    }

    @Test(expected = BackupCryptoException.AuthenticationFailed::class)
    fun `tampered ciphertext fails GCM authentication`() {
        val encrypted = container.encrypt(
            "secret payload".toByteArray(),
            "CorrectPassword99".toCharArray(),
            kdfIterations = fastIterations,
        )
        // Flip last byte (inside GCM auth tag)
        encrypted[encrypted.lastIndex] = (encrypted[encrypted.lastIndex].toInt() xor 0xFF).toByte()
        container.decrypt(encrypted, "CorrectPassword99".toCharArray())
    }

    @Test
    fun `tampered header bytes fail AAD authentication and invalid magic is rejected`() {
        val encrypted = container.encrypt(
            "secret payload".toByteArray(),
            "CorrectPassword99".toCharArray(),
            kdfIterations = fastIterations,
        )
        // Flip a byte in the salt region inside the header (bound as AAD)
        val tamperedHeader = encrypted.copyOf()
        tamperedHeader[22] = (tamperedHeader[22].toInt() xor 0x01).toByte()
        try {
            container.decrypt(tamperedHeader, "CorrectPassword99".toCharArray())
            fail("Expected AuthenticationFailed when header AAD is modified")
        } catch (_: BackupCryptoException.AuthenticationFailed) {
            // Expected
        }

        try {
            container.inspectHeader("NOT_A_BACKUP_FILE_1234567890123456789012345678901234567890".toByteArray())
            fail("Expected InvalidFormat for non-backup magic")
        } catch (_: BackupCryptoException.InvalidFormat) {
            // Expected
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `short backup password below 8 chars is rejected`() {
        container.encrypt("data".toByteArray(), "123456".toCharArray(), kdfIterations = fastIterations)
    }
}
