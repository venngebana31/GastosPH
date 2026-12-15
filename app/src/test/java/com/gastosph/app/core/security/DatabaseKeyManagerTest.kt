package com.gastosph.app.core.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DatabaseKeyManagerTest {

    @Test
    fun `generates 256-bit key as 64-byte lowercase ASCII hex and reuses wrapped secret`() {
        val fakeCipher = FakeXorKeystoreCipher()
        val fakeStore = InMemoryWrappedKeyStore()
        val manager = DatabaseKeyManager(fakeCipher, fakeStore)

        val firstPassphrase = manager.getOrCreatePassphraseBytes()
        assertEquals(DatabaseKeyManager.RAW_KEY_BYTES * 2, firstPassphrase.size)
        assertTrue(
            "Passphrase bytes must be lowercase ASCII hex without NUL bytes",
            firstPassphrase.all { b ->
                val c = b.toInt().toChar()
                c in '0'..'9' || c in 'a'..'f'
            },
        )
        assertNotNull("Wrapped secret must be persisted", fakeStore.stored)
        assertEquals(1, fakeCipher.encryptCalls)

        val secondPassphrase = manager.getOrCreatePassphraseBytes()
        assertArrayEquals(firstPassphrase, secondPassphrase)
        assertEquals(1, fakeCipher.encryptCalls)
        assertEquals(1, fakeCipher.decryptCalls)
    }

    private class FakeXorKeystoreCipher : KeystoreCipher {
        var encryptCalls = 0
        var decryptCalls = 0

        override fun encrypt(keyAlias: String, plaintext: ByteArray): WrappedSecret {
            encryptCalls++
            val iv = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12)
            val ct = ByteArray(plaintext.size) { i -> (plaintext[i].toInt() xor 0x5A).toByte() }
            return WrappedSecret(iv = iv, ciphertext = ct)
        }

        override fun decrypt(keyAlias: String, wrapped: WrappedSecret): ByteArray {
            decryptCalls++
            return ByteArray(wrapped.ciphertext.size) { i ->
                (wrapped.ciphertext[i].toInt() xor 0x5A).toByte()
            }
        }
    }

    private class InMemoryWrappedKeyStore : WrappedKeyStore {
        var stored: WrappedSecret? = null
        override fun read(): WrappedSecret? = stored
        override fun write(wrapped: WrappedSecret) {
            stored = wrapped
        }
    }
}
