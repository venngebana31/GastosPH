package com.gastosph.app.core.security

import com.gastosph.app.core.time.ClockProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages the in-memory app unlock session and enforces the mandatory lock policy
 * (spec FR-AUTH-001, FR-AUTH-004, FR-AUTH-005):
 *
 * - Starts locked (`isUnlocked = false`) on every cold start.
 * - Automatically locks after 60 seconds (1 minute) of user inactivity.
 * - Immediately locks whenever the app enters the background.
 */
@Singleton
class SessionLockManager @Inject constructor(
    private val clockProvider: ClockProvider,
) {
    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    @Volatile
    private var lastActivityEpochMillis: Long = 0L

    fun unlock() {
        lastActivityEpochMillis = clockProvider.nowEpochMillis()
        _isUnlocked.value = true
    }

    fun recordUserActivity() {
        if (_isUnlocked.value) {
            lastActivityEpochMillis = clockProvider.nowEpochMillis()
        }
    }

    /**
     * Checks whether the 60-second inactivity window has elapsed.
     * Returns `true` if the session was locked due to inactivity.
     */
    fun checkInactivityTimeout(): Boolean {
        if (!_isUnlocked.value) return false
        val elapsed = clockProvider.nowEpochMillis() - lastActivityEpochMillis
        if (elapsed >= INACTIVITY_TIMEOUT_MILLIS) {
            lockNow()
            return true
        }
        return false
    }

    /** Locks immediately whenever the app moves to the background (FR-AUTH-005). */
    fun onAppBackgrounded() {
        lockNow()
    }

    fun lockNow() {
        _isUnlocked.value = false
        lastActivityEpochMillis = 0L
    }

    companion object {
        const val INACTIVITY_TIMEOUT_MILLIS: Long = 60_000L
    }
}
