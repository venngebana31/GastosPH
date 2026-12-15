package com.gastosph.app.core.security

import com.gastosph.app.core.time.ClockProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class SessionLockManagerTest {

    private class MutableClockProvider(var currentMillis: Long) : ClockProvider {
        override val zoneId: ZoneId = ZoneId.of("Asia/Manila")
        override val clock: Clock
            get() = Clock.fixed(Instant.ofEpochMilli(currentMillis), zoneId)
    }

    @Test
    fun `starts locked on cold start and locks after 60 seconds of inactivity`() {
        val clock = MutableClockProvider(1_000_000L)
        val manager = SessionLockManager(clock)

        assertFalse("Must start locked on cold start", manager.isUnlocked.value)

        manager.unlock()
        assertTrue(manager.isUnlocked.value)

        // 59.999 seconds later -> still unlocked
        clock.currentMillis += 59_999L
        assertFalse(manager.checkInactivityTimeout())
        assertTrue(manager.isUnlocked.value)

        // 60.000 seconds total -> auto-locks (FR-AUTH-004)
        clock.currentMillis += 1L
        assertTrue(manager.checkInactivityTimeout())
        assertFalse(manager.isUnlocked.value)
    }

    @Test
    fun `user activity resets inactivity timer and backgrounding locks immediately`() {
        val clock = MutableClockProvider(1_000_000L)
        val manager = SessionLockManager(clock)
        manager.unlock()

        clock.currentMillis += 45_000L
        manager.recordUserActivity()

        // 45s after activity (90s after initial unlock) -> still unlocked
        clock.currentMillis += 45_000L
        assertFalse(manager.checkInactivityTimeout())
        assertTrue(manager.isUnlocked.value)

        // Background transition locks immediately (FR-AUTH-005)
        manager.onAppBackgrounded()
        assertFalse(manager.isUnlocked.value)
    }
}
