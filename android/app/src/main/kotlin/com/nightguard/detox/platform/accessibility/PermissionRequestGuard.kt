package com.nightguard.detox.platform.accessibility

import android.os.SystemClock

/**
 * Thread-safe, timeout-bounded suppression flag used while the user is legitimately navigating
 * Android or OEM permission screens so anti-tamper guards automatically re-arm if the user
 * never returns directly to MainActivity.
 */
class PermissionRequestGuard(
    private val defaultTimeoutMs: Long = DEFAULT_TIMEOUT_MS,
    private val clockMs: () -> Long = { SystemClock.elapsedRealtime() }
) {
    companion object {
        const val DEFAULT_TIMEOUT_MS = 45_000L
        const val OEM_SETTINGS_TIMEOUT_MS = 60_000L
    }

    private val lock = Any()
    private var active = false
    private var expiresAtMs = 0L

    fun begin(timeoutMs: Long = defaultTimeoutMs) {
        val boundedTimeout = timeoutMs.coerceAtLeast(1_000L)
        synchronized(lock) {
            active = true
            expiresAtMs = clockMs() + boundedTimeout
        }
    }

    fun clear() {
        synchronized(lock) {
            active = false
            expiresAtMs = 0L
        }
    }

    fun isActive(): Boolean {
        synchronized(lock) {
            if (!active) return false
            if (clockMs() >= expiresAtMs) {
                active = false
                expiresAtMs = 0L
                return false
            }
            return true
        }
    }
}
