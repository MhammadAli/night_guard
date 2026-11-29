package com.nightguard.detox.platform.permission

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

object InstalledAppsHelper {

    fun getLaunchableApps(context: Context): List<Map<String, String>> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )
        } else {
            pm.queryIntentActivities(intent, 0)
        }

        val ownPkg = context.packageName
        val seen = LinkedHashMap<String, String>()
        for (info in resolved) {
            val activityInfo = info.activityInfo ?: continue
            val pkg = activityInfo.packageName ?: continue
            if (pkg == ownPkg || pkg == "com.android.settings" || pkg.contains("launcher", ignoreCase = true)) {
                continue
            }
            if (seen.containsKey(pkg)) continue
            val label = runCatching { info.loadLabel(pm).toString().trim() }.getOrNull()
                ?.takeIf { it.isNotEmpty() } ?: pkg
            seen[pkg] = label
        }

        return seen.entries
            .sortedBy { it.value.lowercase() }
            .map { (pkg, name) ->
                mapOf(
                    "packageName" to pkg,
                    "appName" to name
                )
            }
    }
}
