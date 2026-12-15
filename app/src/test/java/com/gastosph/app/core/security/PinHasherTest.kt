package com.gastosph.app.core.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHasherTest {

    private val hasher = PinHasher()

    @Test
    fun `validates 4 to 6 ASCII digit PINs only`() {
        assertTrue(hasher.isValidPinFormat("1234".toCharArray()))
        assertTrue(hasher.isValidPinFormat("12345".toCharArray()))
        assertTrue(hasher.isValidPinFormat("012345".toCharArray()))

        assertFalse(hasher.isValidPinFormat("123".toCharArray()))
        assertFalse(hasher.isValidPinFormat("1234567".toCharArray()))
        assertFalse(hasher.isValidPinFormat("12a4".toCharArray()))
        assertFalse(hasher.isValidPinFormat("12 4".toCharArray()))
        assertFalse(hasher.isValidPinFormat("".toCharArray()))
    }

    @Test
    fun `hashes with unique random salt and verifies matching PIN only`() {
        // Use minimum allowed iterations in JVM unit test for speed while testing real PBKDF2.
        val pin = "482910".toCharArray()
        val first = hasher.hash(pin, iterations = PinHasher.MIN_ALLOWED_ITERATIONS)
        val second = hasher.hash(pin, iterations = PinHasher.MIN_ALLOWED_ITERATIONS)

        assertFalse("Each hash must generate a unique salt", first.salt.contentEquals(second.salt))
        assertFalse("Distinct salts must produce distinct hashes", first.hash.contentEquals(second.hash))

        assertTrue(hasher.verify("482910".toCharArray(), first))
        assertTrue(hasher.verify("482910".toCharArray(), second))
        assertFalse(hasher.verify("482911".toCharArray(), first))
        assertFalse(hasher.verify("4829".toCharArray(), first))
    }

    @Test
    fun `tampered hash fails verification`() {
        val record = hasher.hash("2468".toCharArray(), iterations = PinHasher.MIN_ALLOWED_ITERATIONS)
        val tamperedHash = record.hash.copyOf().apply { this[0] = (this[0].toInt() xor 0xFF).toByte() }
        val tampered = record.copy(hash = tamperedHash)
        assertFalse(hasher.verify("2468".toCharArray(), tampered))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `hashing invalid PIN throws IllegalArgumentException`() {
        hasher.hash("12".toCharArray(), iterations = PinHasher.MIN_ALLOWED_ITERATIONS)
    }
}
