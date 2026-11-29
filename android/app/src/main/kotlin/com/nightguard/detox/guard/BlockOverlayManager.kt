package com.nightguard.detox.guard

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.nightguard.detox.DetoxAccessibilityService
import com.nightguard.detox.data.preferences.DetoxPreferences
import com.nightguard.detox.platform.accessibility.BrowserViewIdResolver
import com.nightguard.detox.platform.enforcement.DetoxServiceController

/**
 * Bridges NSFW screen detections directly to the native WindowManager penalty overlay
 * without waking or launching the Flutter engine.
 */
class BlockOverlayManager(
    private val context: Context
) : OverlayBlocker {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val prefs = DetoxPreferences(context.applicationContext)

    override fun triggerBlock(result: Tier2Result, foregroundPackage: String?) {
        val label = result.topLabel?.replace('_', ' ')?.lowercase() ?: "explicit content"
        val message = "Explicit visual content ($label) was detected and blocked on screen."

        runCatching { prefs.recordBlockEvent() }

        mainHandler.post {
            try {
                val accessibility = DetoxAccessibilityService.instance
                val isBrowser = foregroundPackage != null &&
                    BrowserViewIdResolver.isSupportedBrowser(foregroundPackage)

                if (accessibility != null) {
                    accessibility.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                }
                if (accessibility == null || !isBrowser) {
                    DetoxServiceController.navigateToHome(context, clearTask = false)
                }

                DetoxServiceController.startPenaltyOverlay(
                    context = context,
                    message = message,
                    title = "NSFW Screen Blocked"
                )
            } catch (t: Throwable) {
                Log.e("BlockOverlayManager", "Failed to trigger block overlay", t)
            }
        }
    }
}
