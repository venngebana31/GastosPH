package com.gastosph.app.core.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionLockManagerTest {

    @Test
    fun `starts locked on cold start, stays unlocked after unlock, and locks on lockNow`() {
        val manager = SessionLockManager()

        assertFalse("Must start locked on cold start", manager.isUnlocked.value)

        manager.unlock()
        assertTrue(manager.isUnlocked.value)

        manager.lockNow()
        assertFalse(manager.isUnlocked.value)
    }
}
