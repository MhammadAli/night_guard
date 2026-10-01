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

            // Always start watcher if permissions are granted
            try {
                val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as android.app.admin.DevicePolicyManager
                val hasAdmin = dpm.isAdminActive(android.content.ComponentName(context, DetoxDeviceAdminReceiver::class.java))
                
                val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as android.app.AppOpsManager
                val mode = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    appOps.unsafeCheckOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), context.packageName)
                } else {
                    appOps.checkOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), context.packageName)
                }
                
                if (hasAdmin && mode == android.app.AppOpsManager.MODE_ALLOWED) {
                    androidx.core.content.ContextCompat.startForegroundService(
                        context,
                        Intent(context, DetoxWatcherService::class.java)
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start watcher service on boot", e)
            }
        }
    }
}
