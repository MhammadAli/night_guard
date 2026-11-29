package com.nightguard.detox.guard

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.nightguard.detox.DetoxAccessibilityService
import com.nightguard.detox.platform.accessibility.PermissionRequestGuard
import java.util.Locale

/**
 * Resolves OEM-specific autostart and background battery-killer whitelist screens
 * across MIUI, ColorOS/Realme/OnePlus, EMUI/Honor, OneUI, Vivo/iQOO, and ASUS.
 */
object OemAutostartHelper {

    fun manufacturerDisplayName(): String = Build.MANUFACTURER.ifBlank { "Android" }

    fun openAutostartOrBatterySettings(context: Context): Boolean {
        DetoxAccessibilityService.beginSettingPermissionRequest(
            PermissionRequestGuard.OEM_SETTINGS_TIMEOUT_MS
        )

        val candidates = buildManufacturerIntents(Build.MANUFACTURER.lowercase(Locale.ROOT))
        for (intent in candidates) {
            if (isResolvable(context, intent) && tryStartActivity(context, intent)) {
                return true
            }
        }

        val ignoreBatteryIntent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}")
        )
        if (isResolvable(context, ignoreBatteryIntent) && tryStartActivity(context, ignoreBatteryIntent)) {
            return true
        }

        val appDetailsIntent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )
        val opened = tryStartActivity(context, appDetailsIntent)
        if (!opened) {
            DetoxAccessibilityService.endSettingPermissionRequest()
        }
        return opened
    }

    private fun buildManufacturerIntents(manufacturer: String): List<Intent> {
        val components: List<Pair<String, String>> = when {
            manufacturer.contains("xiaomi") ||
                manufacturer.contains("redmi") ||
                manufacturer.contains("poco") -> listOf(
                "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
                "com.miui.securitycenter" to "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"
            )

            manufacturer.contains("oppo") ||
                manufacturer.contains("realme") ||
                manufacturer.contains("oneplus") -> listOf(
                "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
                "com.coloros.safecenter" to "com.coloros.safecenter.startupapp.StartupAppListActivity",
                "com.oplus.battery" to "com.oplus.powermanager.fuelgaue.PowerControlActivity",
                "com.oppo.safe" to "com.oppo.safe.permission.startup.StartupAppListActivity",
                "com.oneplus.security" to "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"
            )

            manufacturer.contains("huawei") || manufacturer.contains("honor") -> listOf(
                "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                "com.huawei.systemmanager" to "com.huawei.systemmanager.optimize.process.ProtectActivity",
                "com.huawei.systemmanager" to "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity"
            )

            manufacturer.contains("samsung") -> listOf(
                "com.samsung.android.lool" to "com.samsung.android.sm.battery.ui.BatteryActivity",
                "com.samsung.android.sm" to "com.samsung.android.sm.battery.ui.BatteryActivity"
            )

            manufacturer.contains("vivo") || manufacturer.contains("iqoo") -> listOf(
                "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
                "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
            )

            manufacturer.contains("asus") -> listOf(
                "com.asus.mobilemanager" to "com.asus.mobilemanager.autostart.AutoStartActivity"
            )

            else -> emptyList()
        }

        return components.map { (pkg, cls) ->
            Intent().apply {
                component = ComponentName(pkg, cls)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun isResolvable(context: Context, intent: Intent): Boolean {
        val pm = context.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())) != null
        } else {
            pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null
        }
    }

    private fun tryStartActivity(context: Context, intent: Intent): Boolean {
        return try {
            if (context !is Activity) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
