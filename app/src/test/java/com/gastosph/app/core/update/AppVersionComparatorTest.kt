package com.gastosph.app.core.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionComparatorTest {

    @Test
    fun `detects newer semantic versions numerically across major, minor, and patch`() {
        assertTrue(AppVersionComparator.isNewer("v1.0.1", "1.0.0"))
        assertTrue(AppVersionComparator.isNewer("v1.1.0", "1.0.9"))
        assertTrue(AppVersionComparator.isNewer("v1.10.0", "1.2.0"))
        assertTrue(AppVersionComparator.isNewer("2.0.0", "1.9.9"))
        assertTrue(AppVersionComparator.isNewer("v1.0.1", "1.0.1-rc1"))
    }

    @Test
    fun `returns false for equal, older, or malformed versions`() {
        assertFalse(AppVersionComparator.isNewer("v1.0.0", "1.0.0"))
        assertFalse(AppVersionComparator.isNewer("1.0.0", "1.0.1"))
        assertFalse(AppVersionComparator.isNewer("v1.2.0", "1.10.0"))
        assertFalse(AppVersionComparator.isNewer("v1.0.1-beta1", "1.0.1"))
        assertFalse(AppVersionComparator.isNewer("not-a-version", "1.0.0"))
    }

    @Test
    fun `normalizes leading v prefix for display`() {
        assertEquals("1.2.3", AppVersionComparator.displayVersion("v1.2.3"))
        assertEquals("1.2.3", AppVersionComparator.displayVersion("V1.2.3"))
        assertEquals("1.2.3", AppVersionComparator.displayVersion("1.2.3"))
    }
}
