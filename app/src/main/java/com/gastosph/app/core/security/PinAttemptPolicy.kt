package com.gastosph.app.core.security

import javax.inject.Inject
import javax.inject.Singleton

/** Immutable state of failed PIN attempts and temporary lockout. */
data class PinAttemptState(
    val failedAttempts: Int = 0,
    val lockoutUntilEpochMillis: Long = 0L,
) {
    fun isLockedOut(nowEpochMillis: Long): Boolean =
        lockoutUntilEpochMillis > nowEpochMillis

    fun remainingLockoutMillis(nowEpochMillis: Long): Long =
        (lockoutUntilEpochMillis - nowEpochMillis).coerceAtLeast(0L)
}

/**
 * Escalating retry-delay policy for incorrect PIN attempts (FR-AUTH-009, OD-014).
 *
 * - Attempts 1..4: no lockout delay.
 * - Attempt 5: 30 seconds.
 * - Each subsequent failed attempt doubles the delay (60s, 120s, 240s, 480s), capped at
 *   15 minutes (900s).
 * - A successful unlock resets the counter and lockout timestamp.
 * - Never wipes or destroys user data (spec §3.2 open decision constraint).
 */
@Singleton
class PinAttemptPolicy @Inject constructor() {

    fun recordFailure(current: PinAttemptState, nowEpochMillis: Long): PinAttemptState {
        val nextFailures = current.failedAttempts + 1
        val delayMillis = lockoutDelayMillisForFailureCount(nextFailures)
        val lockoutUntil = if (delayMillis > 0L) nowEpochMillis + delayMillis else 0L
        return PinAttemptState(
            failedAttempts = nextFailures,
            lockoutUntilEpochMillis = lockoutUntil,
        )
    }

    fun recordSuccess(): PinAttemptState = PinAttemptState(
        failedAttempts = 0,
        lockoutUntilEpochMillis = 0L,
    )

    fun lockoutDelayMillisForFailureCount(failureCount: Int): Long {
        if (failureCount < LOCKOUT_THRESHOLD) return 0L
        val exponent = (failureCount - LOCKOUT_THRESHOLD).coerceAtMost(MAX_EXPONENT)
        val rawDelay = BASE_LOCKOUT_MILLIS shl exponent
        return rawDelay.coerceAtMost(MAX_LOCKOUT_MILLIS)
    }

    companion object {
        const val LOCKOUT_THRESHOLD = 5
        const val BASE_LOCKOUT_MILLIS = 30_000L
        const val MAX_LOCKOUT_MILLIS = 15 * 60_000L // 15 minutes
        private const val MAX_EXPONENT = 10
    }
}
