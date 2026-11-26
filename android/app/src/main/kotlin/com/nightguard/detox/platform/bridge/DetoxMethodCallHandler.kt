package com.nightguard.detox.platform.bridge

import android.content.Context
import com.nightguard.detox.data.preferences.DetoxPreferences
import com.nightguard.detox.platform.enforcement.DetoxScheduler
import com.nightguard.detox.platform.enforcement.DetoxServiceController
import com.nightguard.detox.platform.permission.SystemPermissionManager
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import java.util.Calendar

class DetoxMethodCallHandler(
    private val context: Context,
    private val prefs: DetoxPreferences = DetoxPreferences(context),
    private val scheduler: DetoxScheduler = DetoxScheduler(context),
    private val permissionManager: SystemPermissionManager = SystemPermissionManager(context)
) : MethodChannel.MethodCallHandler {

    override fun onMethodCall(call: MethodCall, result: MethodChannel.Result) {
        when (call.method) {
            "scheduleDetox" -> {
                val startHour = call.argument<Int>("startHour") ?: 0
                val startMinute = call.argument<Int>("startMinute") ?: 0
                val endHour = call.argument<Int>("endHour") ?: 0
                val endMinute = call.argument<Int>("endMinute") ?: 0

                prefs.saveSchedule(startHour, startMinute, endHour, endMinute)
                scheduler.schedule()
                result.success(true)
            }

            "cancelDetox" -> {
                prefs.clearSchedule()
                scheduler.cancelAlarms()
                DetoxServiceController.stopOverlay(context)
                result.success(true)
            }

            "getDetoxState" -> {
                reconcileStaleActiveState()
                DetoxServiceController.startWatcherIfPermitted(context, permissionManager)

                val config = prefs.getScheduleConfig()
                val state = mapOf(
                    "startHour" to config.startHour,
                    "startMinute" to config.startMinute,
                    "endHour" to config.endHour,
                    "endMinute" to config.endMinute,
                    "isScheduled" to config.isScheduled,
                    "isActive" to config.isActive,
                    "canScheduleExact" to permissionManager.canScheduleExactAlarms(),
                    "hasOverlayPermission" to permissionManager.canDrawOverlays(),
                    "hasAdminPermission" to true,
                    "hasUsageStatsPermission" to permissionManager.hasUsageStatsPermission(),
                    "isIgnoringBatteryOptimizations" to permissionManager.isIgnoringBatteryOptimizations(),
                    "hasAccessibilityPermission" to permissionManager.isAccessibilityServiceEnabled(),
                    "isNoVpnSafeSearchOn" to prefs.isNoVpnSafeSearchOn,
                    "isAdultBlockingEnabled" to prefs.isAdultBlockingEnabled,
                    "isDrugsBlockingEnabled" to prefs.isDrugsBlockingEnabled,
                    "isGamblingBlockingEnabled" to prefs.isGamblingBlockingEnabled
                )
                result.success(state)
            }

            "setNoVpnSafeSearch" -> {
                prefs.isNoVpnSafeSearchOn = call.argument<Boolean>("enabled") ?: true
                result.success(true)
            }

            "setCategoryBlocking" -> {
                reconcileStaleActiveState()
                if (prefs.isScheduled && prefs.isActive) {
                    result.success(false)
                    return
                }
                val category = call.argument<String>("category")
                val enabled = call.argument<Boolean>("enabled") ?: true
                when (category) {
                    "adult" -> {
                        prefs.isAdultBlockingEnabled = enabled
                        result.success(true)
                    }
                    "drugs" -> {
                        prefs.isDrugsBlockingEnabled = enabled
                        result.success(true)
                    }
                    "gambling" -> {
                        prefs.isGamblingBlockingEnabled = enabled
                        result.success(true)
                    }
                    else -> result.success(false)
                }
            }

            "requestExactAlarmPermission" -> {
                permissionManager.requestExactAlarmPermission()
                result.success(null)
            }

            "requestOverlayPermission" -> {
                permissionManager.requestOverlayPermission()
                result.success(null)
            }

            "requestAdminPermission" -> {
                result.success(null)
            }

            "requestUsageStatsPermission" -> {
                permissionManager.requestUsageStatsPermission()
                result.success(null)
            }

            "requestIgnoreBatteryOptimizations" -> {
                permissionManager.requestIgnoreBatteryOptimizations()
                result.success(null)
            }

            "requestAccessibilityPermission" -> {
                permissionManager.requestAccessibilityPermission()
                result.success(null)
            }

            else -> result.notImplemented()
        }
    }

    private fun reconcileStaleActiveState() {
        val config = prefs.getScheduleConfig()
        if (config.isScheduled && config.isActive && !config.isWithinActiveWindow(Calendar.getInstance())) {
            prefs.isActive = false
            DetoxServiceController.stopOverlay(context)
        }
    }
}
