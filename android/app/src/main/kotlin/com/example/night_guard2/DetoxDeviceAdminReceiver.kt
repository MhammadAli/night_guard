package com.example.night_guard2

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

class DetoxDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        DetoxPreferences(context).bindAdmin = true
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
        DetoxPreferences(context).bindAdmin = false
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        try {
            // Start the overlay in 1-hour penalty mode
            val overlayIntent = Intent(context, DetoxOverlayService::class.java).apply {
                putExtra("PENALTY_MODE", true)
            }
            
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                context.startForegroundService(overlayIntent)
            } else {
                context.startService(overlayIntent)
            }
        } catch (e: Exception) {
            android.util.Log.e("DetoxAdmin", "Failed to start penalty overlay", e)
        }

        return "WARNING: Deactivating this will lock your phone for 1 hour. Are you absolutely sure?"
    }
}
