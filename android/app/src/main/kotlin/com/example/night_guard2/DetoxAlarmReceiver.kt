package com.example.night_guard2

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.util.Log

class DetoxAlarmReceiver : BroadcastReceiver() {
    companion object {
        private const val TAG = "DetoxAlarmReceiver"
        private const val WAKE_LOCK_TAG = "DetoxApp:AlarmWakeLock"
        private const val WAKE_LOCK_TIMEOUT = 10_000L // 10 seconds
    }

    override fun onReceive(context: Context, intent: Intent) {
        val prefs = DetoxPreferences(context)
        
        if (!prefs.isScheduled) {
            Log.d(TAG, "Received alarm but detox is not scheduled. Ignoring.")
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
                    // Notify Flutter UI if it is running
                    DetoxEventStreamHandler.sendEvent("SESSION_STARTED")
                }
                DetoxScheduler.ACTION_DETOX_END -> {
                    Log.d(TAG, "Detox Session Ended!")
                    prefs.isActive = false
                    // Notify Flutter UI if it is running
                    DetoxEventStreamHandler.sendEvent("SESSION_ENDED")
                }
            }
            
            // Reschedule for the next day immediately
            val scheduler = DetoxScheduler(context)
            scheduler.schedule()
            
        } finally {
            if (wakeLock.isHeld) {
                wakeLock.release()
            }
        }
    }
}
