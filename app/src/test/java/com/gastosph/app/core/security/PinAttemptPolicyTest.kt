package com.gastosph.app.core.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinAttemptPolicyTest {

    private val policy = PinAttemptPolicy()

    @Test
    fun `attempts 1 to 4 incur no lockout`() {
        var state = PinAttemptState()
        val now = 1_000_000L
        repeat(4) { index ->
            state = policy.recordFailure(state, now)
            assertEquals(index + 1, state.failedAttempts)
            assertFalse(state.isLockedOut(now))
            assertEquals(0L, state.remainingLockoutMillis(now))
        }
    }

    @Test
    fun `attempt 5 triggers 30s lockout and doubles up to 15 minute cap`() {
        val now = 1_000_000L
        assertEquals(30_000L, policy.lockoutDelayMillisForFailureCount(5))
        assertEquals(60_000L, policy.lockoutDelayMillisForFailureCount(6))
        assertEquals(120_000L, policy.lockoutDelayMillisForFailureCount(7))
        assertEquals(240_000L, policy.lockoutDelayMillisForFailureCount(8))
        assertEquals(480_000L, policy.lockoutDelayMillisForFailureCount(9))
        assertEquals(900_000L, policy.lockoutDelayMillisForFailureCount(10))
        assertEquals(900_000L, policy.lockoutDelayMillisForFailureCount(25))

        val fifth = policy.recordFailure(PinAttemptState(failedAttempts = 4), now)
        assertTrue(fifth.isLockedOut(now))
        assertEquals(30_000L, fifth.remainingLockoutMillis(now))
        assertFalse(fifth.isLockedOut(now + 30_000L))
    }

    @Test
    fun `successful unlock resets failure count and lockout`() {
        val reset = policy.recordSuccess()
        assertEquals(0, reset.failedAttempts)
        assertEquals(0L, reset.lockoutUntilEpochMillis)
    }
}
