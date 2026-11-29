package com.nightguard.detox

import com.nightguard.detox.platform.accessibility.PermissionRequestGuard
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionRequestGuardTest {

    @Test
    fun `expires automatically once monotonic clock passes timeout`() {
        var nowMs = 1_000L
        val guard = PermissionRequestGuard(defaultTimeoutMs = 45_000L) { nowMs }

        assertFalse(guard.isActive())

        guard.begin()
        assertTrue(guard.isActive())

        nowMs = 45_999L
        assertTrue(guard.isActive())

        nowMs = 46_000L
        assertFalse(guard.isActive())

        // Remains cleared even if checked again
        nowMs = 45_000L
        assertFalse(guard.isActive())
    }

    @Test
    fun `clear resets flag immediately and begin extends deadline`() {
        var nowMs = 5_000L
        val guard = PermissionRequestGuard(defaultTimeoutMs = 10_000L) { nowMs }

        guard.begin()
        assertTrue(guard.isActive())

        nowMs = 12_000L
        guard.begin(20_000L)
        nowMs = 31_999L
        assertTrue(guard.isActive())

        guard.clear()
        assertFalse(guard.isActive())
    }
}
