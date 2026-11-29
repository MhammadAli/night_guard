package com.nightguard.detox

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import com.nightguard.detox.data.database.BlockedDomainsDatabase
import com.nightguard.detox.data.preferences.DetoxPreferences
import com.nightguard.detox.domain.engine.ContentMatchingEngine
import com.nightguard.detox.domain.model.ContentMatchResult
import com.nightguard.detox.guard.ModelAssetStager
import com.nightguard.detox.guard.ScreenGuardController
import com.nightguard.detox.platform.accessibility.AntiTamperGuard
import com.nightguard.detox.platform.accessibility.BrowserContentInspector
import com.nightguard.detox.platform.enforcement.DetoxServiceController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DetoxAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "DetoxAccessibility"

        @Volatile
        var instance: DetoxAccessibilityService? = null
            private set

        @Volatile
        var isDoingSettingPermissionRequest: Boolean = false

        @Volatile
        var currentForegroundPackage: String? = null
            private set
    }

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.Default + serviceJob)
    private val antiTamperGuard = AntiTamperGuard()
    private lateinit var browserContentInspector: BrowserContentInspector
    private var lastTriggerTime = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this

        val blockedDb = BlockedDomainsDatabase.getInstance(applicationContext)
        ContentMatchingEngine.blockedDomainRepository = blockedDb

        browserContentInspector = BrowserContentInspector(
            context = applicationContext,
            settings = DetoxPreferences(applicationContext),
            scope = serviceScope,
            onPreviewBlocked = { performGlobalAction(GLOBAL_ACTION_BACK) },
            onContentBlocked = ::triggerUrlBlock
        )
        Log.d(TAG, "DetoxAccessibilityService connected")

        serviceScope.launch(Dispatchers.IO) {
            val ready = blockedDb.ensureInitialized() != null
            Log.d(TAG, "SQLite blocklist ready=$ready")
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            DetoxPreferences(applicationContext).isScreenGuardEnabled &&
            Settings.canDrawOverlays(applicationContext) &&
            ModelAssetStager.areModelsBundled(applicationContext)
        ) {
            ScreenGuardController.startAccessibilityMode(applicationContext)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        val eventType = event.eventType
        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            eventType != AccessibilityEvent.TYPE_VIEW_CLICKED &&
            eventType != AccessibilityEvent.TYPE_VIEW_FOCUSED
        ) {
            return
        }

        val rootNode = rootInActiveWindow
        val sourceNode = event.source

        if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val eventPkg = event.packageName?.toString()?.trim()
            if (!eventPkg.isNullOrEmpty() && !isIgnoredWindowPackage(eventPkg)) {
                val changed = currentForegroundPackage != eventPkg
                currentForegroundPackage = eventPkg
                if (changed) {
                    ScreenGuardController.notifyForegroundAppChanged(eventPkg)
                }
            }
        }

        val tamperMessage = antiTamperGuard.evaluateTamperAttempt(
            event = event,
            rootNode = rootNode,
            sourceNode = sourceNode,
            isDoingPermissionRequest = isDoingSettingPermissionRequest
        )
        if (tamperMessage != null) {
            enforceTamperBlock(tamperMessage)
            return
        }

        if (rootNode != null && ::browserContentInspector.isInitialized) {
            browserContentInspector.inspect(event, rootNode, windows)
        }
    }

    fun lockScreenIfSupported() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        }
    }

    fun resolveActiveAppPackage(): String? {
        val windowList = runCatching { windows }.getOrNull().orEmpty()
        val focusedAppPkg = windowList
            .firstOrNull { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && (it.isActive || it.isFocused) }
            ?.root?.packageName?.toString()?.trim()
        if (!focusedAppPkg.isNullOrEmpty() && !isIgnoredWindowPackage(focusedAppPkg)) {
            return focusedAppPkg
        }

        for (window in windowList) {
            if (window.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
            val pkg = window.root?.packageName?.toString()?.trim()
            if (!pkg.isNullOrEmpty() && !isIgnoredWindowPackage(pkg)) {
                return pkg
            }
        }

        val activeRootPkg = runCatching { rootInActiveWindow?.packageName?.toString()?.trim() }.getOrNull()
        if (!activeRootPkg.isNullOrEmpty() && !isIgnoredWindowPackage(activeRootPkg)) {
            return activeRootPkg
        }

        return currentForegroundPackage?.takeIf { !isIgnoredWindowPackage(it) }
    }

    private fun isIgnoredWindowPackage(pkg: String): Boolean {
        if (pkg.isBlank() || pkg == "com.android.systemui") return true
        val lower = pkg.lowercase()
        return lower.contains("inputmethod") ||
            lower.contains("keyboard") ||
            lower.contains("honeyboard") ||
            lower.contains("gboard") ||
            lower.contains("swiftkey")
    }

    private fun enforceTamperBlock(message: String) {
        performGlobalAction(GLOBAL_ACTION_BACK)
        performGlobalAction(GLOBAL_ACTION_HOME)

        val now = System.currentTimeMillis()
        if (now - lastTriggerTime < 800L) return
        lastTriggerTime = now

        Log.w(TAG, "Tamper interception triggered: $message")
        DetoxServiceController.navigateToHome(this)
        DetoxServiceController.startPenaltyOverlay(this, message = message)
        lockScreenIfSupported()
    }

    private fun triggerUrlBlock(result: ContentMatchResult) {
        Log.w(TAG, "URL/Content blocked: ${result.category} - ${result.matchedTerm}")
        performGlobalAction(GLOBAL_ACTION_BACK)
        DetoxServiceController.startPenaltyOverlay(
            context = this,
            message = result.message,
            title = result.title
        )
    }

    override fun onInterrupt() {
        Log.w(TAG, "DetoxAccessibilityService interrupted")
    }

    override fun onDestroy() {
        super.onDestroy()
        ScreenGuardController.stopIfAccessibilityMode()
        serviceJob.cancel()
        currentForegroundPackage = null
        instance = null
        Log.d(TAG, "DetoxAccessibilityService destroyed")
    }
}
