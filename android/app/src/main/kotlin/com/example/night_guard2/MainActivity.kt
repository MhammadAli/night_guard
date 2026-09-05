package com.example.night_guard2

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {
    private val METHOD_CHANNEL = "com.example.night_guard2/detox_methods"
    private val EVENT_CHANNEL = "com.example.night_guard2/detox_events"

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, METHOD_CHANNEL).setMethodCallHandler { call, result ->
            when (call.method) {
                "scheduleDetox" -> {
                    val startHour = call.argument<Int>("startHour") ?: 0
                    val startMinute = call.argument<Int>("startMinute") ?: 0
                    val endHour = call.argument<Int>("endHour") ?: 0
                    val endMinute = call.argument<Int>("endMinute") ?: 0

                    val prefs = DetoxPreferences(this)
                    prefs.startHour = startHour
                    prefs.startMinute = startMinute
                    prefs.endHour = endHour
                    prefs.endMinute = endMinute
                    prefs.isScheduled = true

                    val scheduler = DetoxScheduler(this)
                    scheduler.schedule()
                    result.success(true)
                }
                "cancelDetox" -> {
                    val prefs = DetoxPreferences(this)
                    prefs.clearSchedule()

                    val scheduler = DetoxScheduler(this)
                    scheduler.cancelAlarms()
                    
                    try {
                        stopService(Intent(this, DetoxOverlayService::class.java))
                    } catch (e: Exception) {
                        // Ignore
                    }
                    
                    result.success(true)
                }
                "getDetoxState" -> {
                    val prefs = DetoxPreferences(this)
                    val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
                    
                    val canScheduleExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        alarmManager.canScheduleExactAlarms()
                    } else {
                        true
                    }

                    val hasOverlayPermission = Settings.canDrawOverlays(this)

                    val state = mapOf(
                        "startHour" to prefs.startHour,
                        "startMinute" to prefs.startMinute,
                        "endHour" to prefs.endHour,
                        "endMinute" to prefs.endMinute,
                        "isScheduled" to prefs.isScheduled,
                        "isActive" to prefs.isActive,
                        "canScheduleExact" to canScheduleExact,
                        "hasOverlayPermission" to hasOverlayPermission
                    )
                    result.success(state)
                }
                "requestExactAlarmPermission" -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
                        if (!alarmManager.canScheduleExactAlarms()) {
                            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                            startActivity(intent)
                        }
                    }
                    result.success(null)
                }
                "requestOverlayPermission" -> {
                    if (!Settings.canDrawOverlays(this)) {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                        startActivity(intent)
                    }
                    result.success(null)
                }
                else -> result.notImplemented()
            }
        }

        EventChannel(flutterEngine.dartExecutor.binaryMessenger, EVENT_CHANNEL).setStreamHandler(
            DetoxEventStreamHandler
        )
    }
}
