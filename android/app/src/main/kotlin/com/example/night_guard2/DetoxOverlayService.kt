package com.example.night_guard2

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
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
import androidx.core.app.NotificationCompat

import android.os.Handler
import android.os.Looper
import android.widget.TextView

class DetoxOverlayService : Service() {
    companion object {
        private const val TAG = "DetoxOverlayService"
        private const val NOTIFICATION_CHANNEL_ID = "detox_overlay_channel"
        private const val NOTIFICATION_ID = 1001
        
        var isRunning = false
            private set
    }

    private lateinit var windowManager: WindowManager
    private var overlayView: View? = null
    
    private var countdownText: TextView? = null
    private var endsAtText: TextView? = null
    private val handler = Handler(Looper.getMainLooper())
    private var timerRunnable: Runnable? = null

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "onCreate")
        createNotificationChannel()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, createNotification(), android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, createNotification())
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "onStartCommand")
        if (!isRunning) {
            isRunning = true
            showOverlay()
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
        
        // Wrap the inflated layout in a custom FrameLayout to reliably intercept key events
        // Without this, if the view doesn't explicitly have focus, ViewRootImpl will catch 
        // the unhandled BACK press and automatically dismiss the overlay window.
        val wrapper = object : android.widget.FrameLayout(this) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                    Log.d(TAG, "Intercepted BACK key press in dispatchKeyEvent")
                    return true // Consume the back button so the window isn't dismissed
                }
                return super.dispatchKeyEvent(event)
            }
        }
        
        inflater.inflate(R.layout.overlay_detox, wrapper, true)
        overlayView = wrapper
        countdownText = wrapper.findViewById(R.id.countdown_text)
        endsAtText = wrapper.findViewById(R.id.ends_at_text)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) 
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY 
            else 
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        params.gravity = Gravity.CENTER

        // CRITICAL: The view must be focusable to receive key events, 
        // otherwise ViewRootImpl handles the BACK key and auto-dismisses the window!
        wrapper.isFocusableInTouchMode = true
        wrapper.isClickable = true // Ensure touches don't pass through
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
        val prefs = DetoxPreferences(this)
        
        val endHour = prefs.endHour
        val endMinute = prefs.endMinute
        val isPm = endHour >= 12
        val displayHour = if (endHour % 12 == 0) 12 else endHour % 12
        val amPm = if (isPm) "PM" else "AM"
        endsAtText?.text = String.format("Session ends at %02d:%02d %s", displayHour, endMinute, amPm)

        timerRunnable = object : Runnable {
            override fun run() {
                val now = java.util.Calendar.getInstance()
                
                var target = java.util.Calendar.getInstance()
                target.set(java.util.Calendar.HOUR_OF_DAY, endHour)
                target.set(java.util.Calendar.MINUTE, endMinute)
                target.set(java.util.Calendar.SECOND, 0)
                
                val startMin = prefs.startHour * 60 + prefs.startMinute
                val endMin = endHour * 60 + endMinute
                val crossesMidnight = startMin > endMin || (startMin == endMin && prefs.startMinute > endMinute)
                
                if (crossesMidnight) {
                    val nowHour = now.get(java.util.Calendar.HOUR_OF_DAY)
                    val nowMin = now.get(java.util.Calendar.MINUTE)
                    if (nowHour > endHour || (nowHour == endHour && nowMin >= endMinute)) {
                        target.add(java.util.Calendar.DAY_OF_YEAR, 1)
                    }
                } else {
                    if (now.after(target)) {
                        target.add(java.util.Calendar.DAY_OF_YEAR, 1)
                    }
                }

                val diffMillis = target.timeInMillis - now.timeInMillis
                if (diffMillis <= 0) {
                    countdownText?.text = "00:00:00"
                } else {
                    val hours = (diffMillis / (1000 * 60 * 60)) % 24
                    val minutes = (diffMillis / (1000 * 60)) % 60
                    val seconds = (diffMillis / 1000) % 60
                    countdownText?.text = String.format("%02d:%02d:%02d", hours, minutes, seconds)
                }
                
                handler.postDelayed(this, 1000)
            }
        }
        handler.post(timerRunnable!!)
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "onDestroy")
        isRunning = false
        timerRunnable?.let { handler.removeCallbacks(it) }
        if (overlayView != null) {
            try {
                windowManager.removeView(overlayView)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to remove overlay view", e)
            }
            overlayView = null
        }
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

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
