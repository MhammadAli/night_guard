package com.nightguard.detox

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.util.Log
import com.nightguard.detox.data.preferences.DetoxPreferences
import com.nightguard.detox.platform.bridge.DetoxEventStreamHandler
import com.nightguard.detox.platform.enforcement.DetoxScheduler
import com.nightguard.detox.platform.enforcement.DetoxServiceController

class DetoxAlarmReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "DetoxAlarmReceiver"
        private const val WAKE_LOCK_TAG = "DetoxApp:AlarmWakeLock"
        private const val WAKE_LOCK_TIMEOUT = 10_000L
    }

    override fun onReceive(context: Context, intent: Intent) {
        val prefs = DetoxPreferences(context)
        val hasEnabledSchedule = prefs.isScheduled || prefs.getScheduleWindows().any { it.isEnabled }
        val hasQuickLock = prefs.quickLockEndTimeMillis > 0L
        if (!hasEnabledSchedule && !hasQuickLock) {
            Log.d(TAG, "Received alarm but no detox schedule or quick lock active. Ignoring.")
            return
        }

        val action = intent.action
        Log.d(TAG, "onReceive: $action")

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG)
        wakeLock.acquire(WAKE_LOCK_TIMEOUT)

        try {
            when (action) {
                DetoxScheduler.ACTION_DETOX_START -> {
                    Log.d(TAG, "Detox Session Started!")
                    prefs.isActive = true
                    DetoxServiceController.startSessionOverlay(context)
                    DetoxEventStreamHandler.sendEvent("SESSION_STARTED")
                }

                DetoxScheduler.ACTION_DETOX_END -> {
                    Log.d(TAG, "Detox Session Ended!")
                    if (prefs.quickLockEndTimeMillis <= System.currentTimeMillis()) {
                        prefs.quickLockEndTimeMillis = 0L
                    }
                    prefs.isActive = false
                    DetoxServiceController.stopOverlay(context)
                    DetoxEventStreamHandler.sendEvent("SESSION_ENDED")
                }
            }

            DetoxScheduler(context).schedule(isFromAlarm = true)
        } finally {
            if (wakeLock.isHeld) {
                wakeLock.release()
            }
        }
    }
}
