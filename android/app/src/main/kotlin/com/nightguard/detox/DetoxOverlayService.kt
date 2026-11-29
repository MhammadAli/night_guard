package com.nightguard.detox

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.core.app.NotificationCompat
import com.nightguard.detox.data.preferences.DetoxPreferences
import com.nightguard.detox.platform.enforcement.DetoxServiceController
import com.nightguard.detox.platform.enforcement.ProtectionNotificationManager
import com.nightguard.detox.platform.overlay.OverlayTimerController

class DetoxOverlayService : Service() {

    companion object {
        private const val TAG = "DetoxOverlayService"
        private const val NOTIFICATION_CHANNEL_ID = "detox_overlay_channel"
        private const val NOTIFICATION_ID = 1001
        private const val PENALTY_DURATION_MS = 3_000L

        @Volatile
        var isRunning = false
            private set
    }

    private lateinit var windowManager: WindowManager
    private lateinit var timerController: OverlayTimerController
    private var overlayView: View? = null

    private var isPenaltyMode = false
    private var penaltyEndTime: Long = 0L
    private var customWarningMessage: String? = null
    private var customWarningTitle: String? = null

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "onCreate")
        try {
            timerController = OverlayTimerController(
                settings = DetoxPreferences(this),
                onPenaltyFinished = {
                    runCatching {
                        DetoxServiceController.navigateToHome(this, clearTask = false)
                        stopSelf()
                    }
                }
            )
            ProtectionNotificationManager.ensureChannel(this)
            ProtectionNotificationManager.updateOverlay(this, active = true, isSession = false)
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
        } catch (t: Throwable) {
            Log.e(TAG, "onCreate failed", t)
            runCatching { stopSelf() }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "onStartCommand")
        try {
            val penalty = intent?.getBooleanExtra(DetoxServiceController.EXTRA_PENALTY_MODE, false) ?: false
            intent?.getStringExtra(DetoxServiceController.EXTRA_WARNING_MESSAGE)?.let {
                customWarningMessage = it
            }
            intent?.getStringExtra(DetoxServiceController.EXTRA_WARNING_TITLE)?.let {
                customWarningTitle = it
            }

            if (penalty) {
                isPenaltyMode = true
                penaltyEndTime = System.currentTimeMillis() + PENALTY_DURATION_MS
            }
            ProtectionNotificationManager.updateOverlay(this, active = true, isSession = !isPenaltyMode)

            if (!isRunning) {
                isRunning = true
                showOverlay()
            } else if (isPenaltyMode && overlayView != null) {
                startTimer()
            }
        } catch (t: Throwable) {
            Log.e(TAG, "onStartCommand error", t)
            isRunning = false
            runCatching { stopSelf() }
        }
        return START_STICKY
    }

    private fun showOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            Log.w(TAG, "Cannot draw overlays, permission denied.")
            return
        }
        if (overlayView != null) return

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val inflater = getSystemService(Context.LAYOUT_INFLATER_SERVICE) as LayoutInflater

        val wrapper = object : FrameLayout(this) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }

        inflater.inflate(R.layout.overlay_detox, wrapper, true)
        overlayView = wrapper
        timerController.bindView(wrapper)

        @Suppress("DEPRECATION")
        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        wrapper.isFocusableInTouchMode = true
        wrapper.isClickable = true
        wrapper.requestFocus()

        try {
            windowManager.addView(overlayView, params)
            Log.d(TAG, "Overlay added successfully")
            startTimer()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to add overlay view", e)
        }
    }

    private fun startTimer() {
        timerController.start(
            isPenaltyMode = isPenaltyMode,
            penaltyEndTimeMillis = penaltyEndTime,
            customWarningTitle = customWarningTitle,
            customWarningMessage = customWarningMessage
        )
    }

    override fun onDestroy() {
        Log.d(TAG, "onDestroy")
        isRunning = false
        try {
            if (::timerController.isInitialized) {
                timerController.stop()
            }
            overlayView?.let { view ->
                try {
                    if (::windowManager.isInitialized) {
                        windowManager.removeView(view)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to remove overlay view", e)
                }
                overlayView = null
            }
        } catch (t: Throwable) {
            Log.e(TAG, "onDestroy error", t)
        } finally {
            ProtectionNotificationManager.updateOverlay(this, active = false, isSession = false)
            ProtectionNotificationManager.stopForegroundAndRefresh(this)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "Detox Active Session",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps the detox overlay active"
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle("Detox Active")
            .setContentText("Your scheduled detox session is currently running.")
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setOngoing(true)
            .build()
    }
}
