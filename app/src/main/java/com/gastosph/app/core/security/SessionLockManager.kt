package com.gastosph.app.core.security

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages the in-memory app unlock session:
 *
 * - Starts locked (`isUnlocked = false`) on every fresh app launch (cold start).
 * - Remains unlocked while the app is open or backgrounded (no automatic inactivity
 *   or background auto-lock, per owner decision ID-009).
 * - Can be locked manually at any time via [lockNow] (Settings -> "Lock now").
 */
@Singleton
class SessionLockManager @Inject constructor() {
    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    fun unlock() {
        _isUnlocked.value = true
    }

    fun lockNow() {
        _isUnlocked.value = false
    }
}
