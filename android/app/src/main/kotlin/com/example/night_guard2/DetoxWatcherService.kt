package com.example.night_guard2

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log

class DetoxWatcherService : Service() {
    private val TAG = "DetoxWatcherService"
    private val NOTIFICATION_ID = 456
    private val CHANNEL_ID = "detox_watcher_channel"
    
    private var isRunning = false
    private val handler = Handler(Looper.getMainLooper())
    private var watcherRunnable: Runnable? = null
    
    private var lastResumedPackage = ""
    private var lastResumedClass = ""
    private var lastTriggeredTime = 0L

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, createNotification(), android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, createNotification())
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!isRunning) {
            isRunning = true
            startWatching()
        }
        return START_STICKY
    }

    private fun startWatching() {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        
        watcherRunnable = object : Runnable {
            override fun run() {
                // When DetoxAccessibilityService is connected, it handles zero-latency real-time
                // interception. Keep watcher in low-frequency check (2000ms) as a resilient watchdog.
                if (DetoxAccessibilityService.instance != null) {
                    handler.postDelayed(this, 2000)
                    return
                }

                val now = System.currentTimeMillis()
                // Check events up to 1 hour ago just in case we missed some, but UsageStats usually keeps recent events
                val events = usm.queryEvents(now - 60000, now)
                val e = UsageEvents.Event()
                
                while (events.hasNextEvent()) {
                    events.getNextEvent(e)
                    if (e.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                        lastResumedPackage = e.packageName ?: ""
                        lastResumedClass = e.className ?: ""
                    } else if (e.eventType == UsageEvents.Event.ACTIVITY_PAUSED) {
                        // If the current top activity is paused, we clear it (though the next RESUMED usually handles it)
                        if (e.packageName == lastResumedPackage && e.className == lastResumedClass) {
                            lastResumedPackage = ""
                            lastResumedClass = ""
                        }
                    }
                }
                
                if (lastResumedPackage.isNotEmpty()) {
                    checkIfRestricted(lastResumedPackage, lastResumedClass)
                }
                
                handler.postDelayed(this, 500)
            }
        }
        handler.post(watcherRunnable!!)
    }

    private fun checkIfRestricted(pkg: String, cls: String) {
        val isSettings = pkg == "com.android.settings"
        val isPackageInstaller = pkg == "com.google.android.packageinstaller" || pkg == "com.android.packageinstaller"
        
        val isUninstalling = isPackageInstaller && cls.contains("UninstallerActivity", ignoreCase = true)
        val isDeviceAdmin = isSettings && (cls.contains("DeviceAdmin", ignoreCase = true) || cls.contains("DeviceAdminAdd", ignoreCase = true) || cls.contains("DeviceAdminSettings", ignoreCase = true))
        val isAppInfo = isSettings && (cls.contains("InstalledAppDetails", ignoreCase = true) || cls.contains("AppInfo", ignoreCase = true))
        val isAccessibility = isSettings && (cls.contains("ToggleAccessibility", ignoreCase = true) || cls.contains("AccessibilityDetails", ignoreCase = true))
        
        if (isUninstalling || isDeviceAdmin || isAppInfo || isAccessibility) {
            val now = System.currentTimeMillis()
            // Aggressive lock loop: almost no debounce (500ms)
            // This will instantly lock the device every time they wake the screen
            // while on the deactivation page, making it impossible to click the button.
            if (now - lastTriggeredTime < 500) {
                return
            }
            lastTriggeredTime = now
            
            Log.d(TAG, "Restricted screen detected: $pkg / $cls")
            
            // First, force the user to the home screen so they don't get stuck in a loop when they unlock
            try {
                val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                startActivity(homeIntent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to launch home intent", e)
            }
            
            // Instantly lock the device if possible
            try {
                val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as android.app.admin.DevicePolicyManager
                if (dpm.isAdminActive(android.content.ComponentName(this@DetoxWatcherService, DetoxDeviceAdminReceiver::class.java))) {
                    dpm.lockNow()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to lock device", e)
            }

            // Launch the 1-hour penalty overlay
            try {
                val overlayIntent = Intent(this, DetoxOverlayService::class.java).apply {
                    putExtra("PENALTY_MODE", true)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(overlayIntent)
                } else {
                    startService(overlayIntent)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start overlay service", e)
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Night Guard Protection",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps the anti-uninstall protection active"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            Notification.Builder(this)
        }
        return builder
            .setContentTitle("Night Guard Protection")
            .setContentText("Anti-uninstall shield is active")
            .setSmallIcon(android.R.drawable.ic_secure)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        watcherRunnable?.let { handler.removeCallbacks(it) }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
