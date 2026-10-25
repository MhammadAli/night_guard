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
import android.app.AppOpsManager
import android.view.accessibility.AccessibilityManager
import android.accessibilityservice.AccessibilityServiceInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : FlutterActivity() {
    private val METHOD_CHANNEL = "com.example.night_guard2/detox_methods"
    private val EVENT_CHANNEL = "com.example.night_guard2/detox_events"

    override fun onResume() {
        super.onResume()
        DetoxAccessibilityService.isDoingSettingPermissionRequest = false
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val am = getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val enabledServices = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        val myClassName = DetoxAccessibilityService::class.java.name
        for (service in enabledServices) {
            if (service.resolveInfo?.serviceInfo?.name == myClassName || service.id.contains("DetoxAccessibilityService")) {
                return true
            }
        }
        return false
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        // Preload 935k domain blocklist from assets in background IO
        CoroutineScope(Dispatchers.IO).launch {
            if (!NormalizedDomainFastMatcher.isReady()) {
                NormalizedDomainFastMatcher.loadFromAssets(applicationContext)
            }
        }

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
                    
                    // Auto-correct stale active state (e.g. if alarm was missed due to force close)
                    if (prefs.isScheduled && prefs.isActive) {
                        val now = java.util.Calendar.getInstance()
                        val nowMin = now.get(java.util.Calendar.HOUR_OF_DAY) * 60 + now.get(java.util.Calendar.MINUTE)
                        val startMin = prefs.startHour * 60 + prefs.startMinute
                        val endMin = prefs.endHour * 60 + prefs.endMinute
                        
                        val inWindow = if (startMin < endMin) {
                            nowMin in startMin until endMin
                        } else {
                            nowMin >= startMin || nowMin < endMin
                        }
                        
                        if (!inWindow) {
                            prefs.isActive = false
                            try {
                                stopService(Intent(this, DetoxOverlayService::class.java))
                            } catch (e: Exception) {}
                        }
                    }

                    val canScheduleExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        alarmManager.canScheduleExactAlarms()
                    } else {
                        true
                    }

                    val hasOverlayPermission = Settings.canDrawOverlays(this)
                    
                    val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as android.app.admin.DevicePolicyManager
                    val compName = android.content.ComponentName(this, DetoxDeviceAdminReceiver::class.java)
                    val hasAdminPermission = dpm.isAdminActive(compName)

                    val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
                    val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), packageName)
                    } else {
                        appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), packageName)
                    }
                    val hasUsageStatsPermission = mode == AppOpsManager.MODE_ALLOWED

                    val pm = getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
                    val isIgnoringBatteryOptimizations = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        pm.isIgnoringBatteryOptimizations(packageName)
                    } else {
                        true
                    }

                    // Start the watcher service if we have permissions and it's not already running
                    if (hasUsageStatsPermission && hasAdminPermission) {
                        val watcherIntent = Intent(this, DetoxWatcherService::class.java)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            startForegroundService(watcherIntent)
                        } else {
                            startService(watcherIntent)
                        }
                    }

                    val hasAccessibilityPermission = isAccessibilityServiceEnabled()

                    val state = mapOf(
                        "startHour" to prefs.startHour,
                        "startMinute" to prefs.startMinute,
                        "endHour" to prefs.endHour,
                        "endMinute" to prefs.endMinute,
                        "isScheduled" to prefs.isScheduled,
                        "isActive" to prefs.isActive,
                        "canScheduleExact" to canScheduleExact,
                        "hasOverlayPermission" to hasOverlayPermission,
                        "hasAdminPermission" to hasAdminPermission,
                        "hasUsageStatsPermission" to hasUsageStatsPermission,
                        "isIgnoringBatteryOptimizations" to isIgnoringBatteryOptimizations,
                        "hasAccessibilityPermission" to hasAccessibilityPermission,
                        "isNoVpnSafeSearchOn" to prefs.isNoVpnSafeSearchOn
                    )
                    result.success(state)
                }
                "setNoVpnSafeSearch" -> {
                    val enabled = call.argument<Boolean>("enabled") ?: true
                    val prefs = DetoxPreferences(this)
                    prefs.isNoVpnSafeSearchOn = enabled
                    result.success(true)
                }
                "requestExactAlarmPermission" -> {
                    DetoxAccessibilityService.isDoingSettingPermissionRequest = true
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
                    DetoxAccessibilityService.isDoingSettingPermissionRequest = true
                    if (!Settings.canDrawOverlays(this)) {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                        startActivity(intent)
                    }
                    result.success(null)
                }
                "requestAdminPermission" -> {
                    DetoxAccessibilityService.isDoingSettingPermissionRequest = true
                    val compName = android.content.ComponentName(this, DetoxDeviceAdminReceiver::class.java)
                    val intent = Intent(android.app.admin.DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                        putExtra(android.app.admin.DevicePolicyManager.EXTRA_DEVICE_ADMIN, compName)
                        putExtra(android.app.admin.DevicePolicyManager.EXTRA_ADD_EXPLANATION, "This permission is required to prevent the app from being uninstalled during a detox session.")
                    }
                    startActivity(intent)
                    result.success(null)
                }
                "requestUsageStatsPermission" -> {
                    DetoxAccessibilityService.isDoingSettingPermissionRequest = true
                    val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                    startActivity(intent)
                    result.success(null)
                }
                "requestIgnoreBatteryOptimizations" -> {
                    DetoxAccessibilityService.isDoingSettingPermissionRequest = true
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                        intent.data = Uri.parse("package:$packageName")
                        startActivity(intent)
                    }
                    result.success(null)
                }
                "requestAccessibilityPermission" -> {
                    DetoxAccessibilityService.isDoingSettingPermissionRequest = true
                    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    startActivity(intent)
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
