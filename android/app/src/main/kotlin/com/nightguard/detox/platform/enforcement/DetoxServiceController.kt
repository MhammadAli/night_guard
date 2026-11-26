package com.nightguard.detox.platform.enforcement

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import com.nightguard.detox.DetoxOverlayService
import com.nightguard.detox.DetoxWatcherService
import com.nightguard.detox.platform.permission.SystemPermissionManager

object DetoxServiceController {

    private const val TAG = "DetoxServiceController"

    const val EXTRA_PENALTY_MODE = "PENALTY_MODE"
    const val EXTRA_WARNING_MESSAGE = "WARNING_MESSAGE"
    const val EXTRA_WARNING_TITLE = "WARNING_TITLE"

    fun startSessionOverlay(context: Context) {
        try {
            ContextCompat.startForegroundService(
                context,
                Intent(context, DetoxOverlayService::class.java)
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start session overlay service", e)
        }
    }

    fun startPenaltyOverlay(
        context: Context,
        message: String? = null,
        title: String? = null
    ) {
        try {
            val intent = Intent(context, DetoxOverlayService::class.java).apply {
                putExtra(EXTRA_PENALTY_MODE, true)
                if (message != null) putExtra(EXTRA_WARNING_MESSAGE, message)
                if (title != null) putExtra(EXTRA_WARNING_TITLE, title)
            }
            ContextCompat.startForegroundService(context, intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start penalty overlay service", e)
        }
    }

    fun stopOverlay(context: Context) {
        try {
            context.stopService(Intent(context, DetoxOverlayService::class.java))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to stop overlay service", e)
        }
    }

    fun startWatcherIfPermitted(
        context: Context,
        permissionManager: SystemPermissionManager = SystemPermissionManager(context)
    ) {
        if (!permissionManager.hasUsageStatsPermission()) return
        try {
            ContextCompat.startForegroundService(
                context,
                Intent(context, DetoxWatcherService::class.java)
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start watcher service", e)
        }
    }

    fun navigateToHome(context: Context, clearTask: Boolean = true) {
        try {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = if (clearTask) {
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                } else {
                    Intent.FLAG_ACTIVITY_NEW_TASK
                }
            }
            context.startActivity(homeIntent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to navigate to home screen", e)
        }
    }
}
