package com.nightguard.detox.guard

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.nightguard.detox.MainActivity
import com.nightguard.detox.data.preferences.DetoxPreferences
import com.nightguard.detox.platform.enforcement.ProtectionNotificationManager

/**
 * MediaProjection Foreground Service fallback used strictly on Android 9-10 (API 28-29),
 * where AccessibilityService.takeScreenshot() is not available.
 */
class ScreenGuardService : Service() {

    companion object {
        private const val TAG = "ScreenGuardService"
        private const val CHANNEL_ID = "screen_guard_channel"
        private const val ALERT_CHANNEL_ID = "screen_guard_alerts_channel"
        private const val NOTIFICATION_ID = 2002
        private const val NOTIFICATION_ID_INTERRUPTED = 2003

        const val ACTION_START = "com.nightguard.detox.guard.ACTION_START"
        const val ACTION_STOP = "com.nightguard.detox.guard.ACTION_STOP"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"

        fun cancelInterruptedNotification(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching {
                    context.getSystemService(NotificationManager::class.java)
                        ?.cancel(NOTIFICATION_ID_INTERRUPTED)
                }
            }
        }

        fun showInterruptedNotification(context: Context, reason: String) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    ALERT_CHANNEL_ID,
                    "AI Screen Guard Alerts",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notifies when AI Screen Guard needs to be resumed"
                }
                nm.createNotificationChannel(channel)
            }
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID_INTERRUPTED,
                launchIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
                .setContentTitle("AI Screen Guard Paused")
                .setContentText(reason)
                .setStyle(NotificationCompat.BigTextStyle().bigText(reason))
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()
            runCatching { nm.notify(NOTIFICATION_ID_INTERRUPTED, notification) }
        }
    }

    override fun onCreate() {
        super.onCreate()
        try {
            ProtectionNotificationManager.ensureChannel(this)
        } catch (t: Throwable) {
            Log.e(TAG, "onCreate error", t)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            val isStop = intent?.action == ACTION_STOP
            if (!isStop) {
                ProtectionNotificationManager.updateScreenGuard(this, true)
            }
            startForegroundCompat()

            if (isStop) {
                ScreenGuardController.stop(reason = "")
                stopSelf()
                return START_NOT_STICKY
            }

            val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                ?: Activity.RESULT_CANCELED
            val resultData = extractParcelableIntent(intent, EXTRA_RESULT_DATA)
            if (resultCode != Activity.RESULT_OK || resultData == null) {
                ProtectionNotificationManager.updateScreenGuard(this, false)
                ScreenGuardController.notifyProjectionStartResult(false, "Screen capture permission data was missing.")
                stopSelf()
                return START_NOT_STICKY
            }

            cancelInterruptedNotification(this)

            ScreenGuardController.startProjectionMode(
                context = this,
                resultCode = resultCode,
                resultData = resultData,
                onProjectionStopped = {
                    runCatching {
                        if (DetoxPreferences(this).isScreenGuardEnabled) {
                            showInterruptedNotification(
                                this,
                                "MediaProjection was stopped by Android/EMUI. Tap to re-enable."
                            )
                        }
                        stopSelf()
                    }
                }
            )
        } catch (t: Throwable) {
            Log.e(TAG, "Failed in onStartCommand", t)
            ProtectionNotificationManager.updateScreenGuard(this, false)
            val message = t.message ?: "Failed to start MediaProjection"
            ScreenGuardController.notifyProjectionStartResult(false, message)
            ScreenGuardController.stop(reason = "Startup failed: $message")
            runCatching { stopSelf() }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        try {
            val prefs = DetoxPreferences(this)
            val wasRunning = ScreenGuardController.getStatsSnapshot(this, prefs).isRunning
            if (prefs.isScreenGuardEnabled && wasRunning) {
                showInterruptedNotification(
                    this,
                    "AI Screen Guard service was stopped by Android/EMUI. Tap to re-enable."
                )
                ScreenGuardController.stop(reason = "AI Screen Guard service was stopped by Android/EMUI.")
            } else {
                ScreenGuardController.stop()
            }
        } catch (t: Throwable) {
            Log.e(TAG, "onDestroy error", t)
            runCatching { ScreenGuardController.stop() }
        } finally {
            ProtectionNotificationManager.updateScreenGuard(this, false)
            ProtectionNotificationManager.stopForegroundAndRefresh(this)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundCompat() {
        try {
            val notification = ProtectionNotificationManager.buildNotification(this)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    ProtectionNotificationManager.NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                )
            } else {
                startForeground(ProtectionNotificationManager.NOTIFICATION_ID, notification)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "startForegroundCompat failed", t)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "AI Screen Guard", NotificationManager.IMPORTANCE_LOW).apply {
                description = "On-device local NSFW screen protection"
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Night Guard AI Shield")
            .setContentText("On-device screen protection is active")
            .setSmallIcon(android.R.drawable.ic_secure)
            .setOngoing(true)
            .build()

    @Suppress("DEPRECATION")
    private fun extractParcelableIntent(intent: Intent?, key: String): Intent? {
        if (intent == null) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(key, Intent::class.java)
        } else {
            intent.getParcelableExtra(key)
        }
    }
}
