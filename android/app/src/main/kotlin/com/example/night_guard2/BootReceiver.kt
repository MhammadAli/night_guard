package com.example.night_guard2

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class BootReceiver : BroadcastReceiver() {
    companion object {
        private const val TAG = "BootReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        Log.d(TAG, "BootReceiver invoked with action: $action")

        if (action == Intent.ACTION_BOOT_COMPLETED || 
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED || 
            action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            
            val prefs = DetoxPreferences(context)
            if (prefs.isScheduled) {
                Log.d(TAG, "Detox is scheduled. Rescheduling alarms after boot/update.")
                val scheduler = DetoxScheduler(context)
                scheduler.schedule()
                
                if (prefs.isActive) {
                    Log.d(TAG, "Detox is active upon boot. Restoring overlay.")
                    try {
                        androidx.core.content.ContextCompat.startForegroundService(
                            context, 
                            Intent(context, DetoxOverlayService::class.java)
                        )
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to start overlay service on boot", e)
                    }
                }
            } else {
                Log.d(TAG, "Detox is not scheduled. No action needed.")
            }
        }
    }
}
