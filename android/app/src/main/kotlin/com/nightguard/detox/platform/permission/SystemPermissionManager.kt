package com.nightguard.detox.platform.permission

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.AlarmManager
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import com.nightguard.detox.DetoxAccessibilityService

class SystemPermissionManager(private val context: Context) {

    fun canScheduleExactAlarms(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return alarmManager.canScheduleExactAlarms()
    }

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    @Suppress("DEPRECATION")
    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun isIgnoringBatteryOptimizations(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun isAccessibilityServiceEnabled(
        serviceClass: Class<*> = DetoxAccessibilityService::class.java
    ): Boolean {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val enabledServices = am.getEnabledAccessibilityServiceList(
            AccessibilityServiceInfo.FEEDBACK_ALL_MASK
        )
        val targetName = serviceClass.name
        val shortName = serviceClass.simpleName
        return enabledServices.any { service ->
            service.resolveInfo?.serviceInfo?.name == targetName || service.id.contains(shortName)
        }
    }

    fun requestExactAlarmPermission() {
        DetoxAccessibilityService.isDoingSettingPermissionRequest = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !canScheduleExactAlarms()) {
            launchSettings(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
        }
    }

    fun requestOverlayPermission() {
        DetoxAccessibilityService.isDoingSettingPermissionRequest = true
        if (!canDrawOverlays()) {
            launchSettings(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                )
            )
        }
    }

    fun requestUsageStatsPermission() {
        DetoxAccessibilityService.isDoingSettingPermissionRequest = true
        launchSettings(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
    }

    fun requestIgnoreBatteryOptimizations() {
        DetoxAccessibilityService.isDoingSettingPermissionRequest = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            launchSettings(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
            )
        }
    }

    fun requestAccessibilityPermission() {
        DetoxAccessibilityService.isDoingSettingPermissionRequest = true
        launchSettings(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun launchSettings(intent: Intent) {
        if (context !is android.app.Activity) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
