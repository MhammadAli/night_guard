package com.nightguard.detox

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import com.nightguard.detox.platform.enforcement.DetoxServiceController
import com.nightguard.detox.platform.enforcement.ProtectionNotificationManager

class DetoxWatcherService : Service() {

    companion object {
        private const val TAG = "DetoxWatcherService"
        private const val NOTIFICATION_ID = 456
        private const val CHANNEL_ID = "detox_watcher_channel"
    }

    private var isRunning = false
    private val handler = Handler(Looper.getMainLooper())
    private var watcherRunnable: Runnable? = null

    private var lastResumedPackage = ""
    private var lastResumedClass = ""
    private var lastTriggeredTime = 0L

    override fun onCreate() {
        super.onCreate()
        ProtectionNotificationManager.ensureChannel(this)
        ProtectionNotificationManager.updateWatcher(this, true)
        val notification = ProtectionNotificationManager.buildNotification(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                ProtectionNotificationManager.NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(ProtectionNotificationManager.NOTIFICATION_ID, notification)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ProtectionNotificationManager.updateWatcher(this, true)
        if (!isRunning) {
            isRunning = true
            startWatching()
        }
        return START_STICKY
    }

    private fun startWatching() {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

        val runnable = object : Runnable {
            override fun run() {
                if (DetoxAccessibilityService.instance != null) {
                    handler.postDelayed(this, 2000L)
                    return
                }

                val now = System.currentTimeMillis()
                val events = usm.queryEvents(now - 60_000L, now)
                val event = UsageEvents.Event()

                while (events.hasNextEvent()) {
                    events.getNextEvent(event)
                    if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                        lastResumedPackage = event.packageName ?: ""
                        lastResumedClass = event.className ?: ""
                    } else if (event.eventType == UsageEvents.Event.ACTIVITY_PAUSED &&
                        event.packageName == lastResumedPackage &&
                        event.className == lastResumedClass
                    ) {
                        lastResumedPackage = ""
                        lastResumedClass = ""
                    }
                }

                if (lastResumedPackage.isNotEmpty()) {
                    checkIfRestricted(lastResumedPackage, lastResumedClass)
                }

                handler.postDelayed(this, 500L)
            }
        }
        watcherRunnable = runnable
        handler.post(runnable)
    }

    private fun checkIfRestricted(pkg: String, cls: String) {
        val isSettings = pkg == "com.android.settings"
        val isPackageInstaller =
            pkg == "com.google.android.packageinstaller" || pkg == "com.android.packageinstaller"

        val isUninstalling = isPackageInstaller && cls.contains("UninstallerActivity", ignoreCase = true)
        val isDeviceAdmin = isSettings && (
            cls.contains("DeviceAdmin", ignoreCase = true) ||
                cls.contains("DeviceAdminAdd", ignoreCase = true) ||
                cls.contains("DeviceAdminSettings", ignoreCase = true)
            )
        val isAppInfo = isSettings && (
            cls.contains("InstalledAppDetails", ignoreCase = true) ||
                cls.contains("AppInfo", ignoreCase = true)
            )
        val isAccessibility = isSettings && (
            cls.contains("ToggleAccessibility", ignoreCase = true) ||
                cls.contains("AccessibilityDetails", ignoreCase = true)
            )

        if (!isUninstalling && !isDeviceAdmin && !isAppInfo && !isAccessibility) return

        val now = System.currentTimeMillis()
        if (now - lastTriggeredTime < 500L) return
        lastTriggeredTime = now

        Log.d(TAG, "Restricted screen detected: $pkg / $cls")
        DetoxServiceController.navigateToHome(this)
        DetoxAccessibilityService.instance?.lockScreenIfSupported()
        DetoxServiceController.startPenaltyOverlay(this)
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
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Night Guard Protection")
            .setContentText("Anti-uninstall shield is active")
            .setSmallIcon(android.R.drawable.ic_secure)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        isRunning = false
        watcherRunnable?.let { handler.removeCallbacks(it) }
        ProtectionNotificationManager.updateWatcher(this, false)
        ProtectionNotificationManager.stopForegroundAndRefresh(this)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
