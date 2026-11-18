package com.nightguard.detox

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DetoxAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "DetoxAccessibility"
        var instance: DetoxAccessibilityService? = null
            private set

        var isDoingSettingPermissionRequest: Boolean = false
    }

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.Default + serviceJob)

    // Optimization: Debounce / Deduplicate repeated events per package & view source
    private val lastEvaluatedBySource = ConcurrentHashMap<String, Pair<String, Long>>()

    private var lastTriggerTime = 0L
    private val preventUninstallDefaultMessage = "Settings modification is restricted by Night Guard."

    // Performance Optimization: Cache device admin & enforcement state (avoids Binder IPC on every event)
    @Volatile
    private var lastAdminCheckTime = 0L
    @Volatile
    private var cachedShouldEnforce = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Log.d(TAG, "DetoxAccessibilityService connected")

        // Preload the 935k domain blocklist from assets in background IO
        serviceScope.launch(Dispatchers.IO) {
            try {
                if (!NormalizedDomainFastMatcher.isReady()) {
                    val (success, timeMs) = NormalizedDomainFastMatcher.loadFromAssets(applicationContext)
                    Log.d(TAG, "Loaded million-domain blocklist: success=$success count=${NormalizedDomainFastMatcher.count()} in ${timeMs}ms")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load blocklist from assets", e)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        val eventType = event.eventType
        if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED ||
            eventType == AccessibilityEvent.TYPE_VIEW_CLICKED ||
            eventType == AccessibilityEvent.TYPE_VIEW_FOCUSED) {

            val isContentChanged = (eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
            val rootNode = rootInActiveWindow
            val sourceNode = event.source

            // 1. Settings Anti-Tamper & Anti-Uninstall Protection
            val blockedSetting = blockSettings(
                isContentChanged = isContentChanged,
                eventData = event,
                rootNode = rootNode,
                sourceNode = sourceNode
            )
            if (blockedSetting) return

            // 2. Browser & Social App Screen/URL Inspection
            if (rootNode != null) {
                handleScreenContentChange(event, rootNode)
            }
        }
    }

    private fun checkShouldEnforce(): Boolean {
        // Anti-tampering is always enforced while Accessibility is active
        // (except during explicit in-app permission flows guarded by isDoingSettingPermissionRequest).
        return true
    }

    private fun nodeMentionsNightGuard(node: AccessibilityNodeInfo?, depth: Int = 0): Boolean {
        if (node == null || depth > 4) return false
        val text = node.text?.toString()
        if (text != null && (text.contains("night_guard", ignoreCase = true) || text.contains("night guard", ignoreCase = true))) {
            return true
        }
        val desc = node.contentDescription?.toString()
        if (desc != null && (desc.contains("night_guard", ignoreCase = true) || desc.contains("night guard", ignoreCase = true))) {
            return true
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = nodeMentionsNightGuard(child, depth + 1)
            try {
                child.recycle()
            } catch (_: Exception) {}
            if (found) return true
        }
        return false
    }

    private fun blockSettings(
        isContentChanged: Boolean,
        eventData: AccessibilityEvent,
        rootNode: AccessibilityNodeInfo?,
        sourceNode: AccessibilityNodeInfo?
    ): Boolean {
        // Guard 1: Onboarding / Setting permissions mode
        if (isDoingSettingPermissionRequest) {
            return false
        }

        // Guard 2: Fast cached enforcement check (eliminates Binder IPC overhead on Android 9 & 14)
        if (!checkShouldEnforce()) {
            return false
        }

        val packageName = eventData.packageName?.toString()?.lowercase(Locale.ROOT) ?: ""
        val className = eventData.className?.toString() ?: ""
        val screenText = eventData.text.joinToString(" ") { it?.toString() ?: "" }.lowercase(Locale.ROOT)
        val eventType = eventData.eventType

        // ------------------------------------------------------------------------
        // LEVEL 1 INTERCEPTION: Immediate Click / Focus on Night Guard in Settings
        // (Prevents opening any deactivation or detail screen in the first place)
        // ------------------------------------------------------------------------
        if (packageName == "com.android.settings") {
            val clickedOrFocused = (eventType == AccessibilityEvent.TYPE_VIEW_CLICKED ||
                    eventType == AccessibilityEvent.TYPE_VIEW_FOCUSED)
            if (clickedOrFocused) {
                val mentionsApp = screenText.contains("night_guard") ||
                        screenText.contains("night guard") ||
                        nodeMentionsNightGuard(sourceNode)

                if (mentionsApp) {
                    return showPuBlankBlockWindowWithReturnTrue(
                        "Settings modification for Night Guard is locked.",
                        0x01
                    )
                }
            }
        }

        // Intercept dangerous button clicks on any deactivation dialog/screen
        if (packageName == "com.android.settings" ||
            packageName == "com.google.android.packageinstaller" ||
            packageName == "com.android.packageinstaller") {
            if (eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
                val buttonText = (sourceNode?.text?.toString() ?: screenText).lowercase(Locale.ROOT)
                val isDangerousButton = buttonText.contains("deactivate") ||
                        buttonText.contains("uninstall") ||
                        buttonText.contains("force stop") ||
                        buttonText.contains("turn off") ||
                        buttonText.contains("stop")

                if (isDangerousButton) {
                    val screenHasApp = screenText.contains("night_guard") ||
                            screenText.contains("night guard") ||
                            containsText(rootNode, "night_guard") ||
                            containsText(rootNode, "night guard")
                    if (screenHasApp) {
                        return showPuBlankBlockWindowWithReturnTrue(
                            "Tampering with Night Guard is restricted.",
                            0x01
                        )
                    }
                }
            }
        }

        // ------------------------------------------------------------------------
        // VECTOR 1: Intercepting Device Admin Deactivation Screen (Android 9 - 14)
        // ------------------------------------------------------------------------
        if (packageName == "com.android.settings") {
            val isDeviceAdminClass = className.contains("DeviceAdminSettingsActivity", ignoreCase = true) ||
                    className.contains("DeviceAdminAdd", ignoreCase = true) ||
                    className.contains("DeviceAdmin", ignoreCase = true) ||
                    className.contains("SpaActivity", ignoreCase = true) ||
                    className == "com.android.settings.SubSettings"

            val mentionsDeviceAdmin = screenText.contains("device admin") ||
                    screenText.contains("device administrator") ||
                    screenText.contains("deactivate & uninstall") ||
                    screenText.contains("deactivate this device admin") ||
                    screenText.contains("deactivate") ||
                    containsText(rootNode, "device admin") ||
                    containsText(rootNode, "deactivate")

            val mentionsNightGuardInScreen = screenText.contains("night_guard") ||
                    screenText.contains("night guard") ||
                    containsText(rootNode, "night_guard") ||
                    containsText(rootNode, "night guard")

            // Check for the "Deactivate" action button view ID directly (Android 9 - 12)
            val hasActionBtnNode = !rootNode?.findAccessibilityNodeInfosByViewId("com.android.settings:id/action_button").isNullOrEmpty() ||
                    !rootNode?.findAccessibilityNodeInfosByViewId("com.android.settings:id/restricted_action").isNullOrEmpty() ||
                    !rootNode?.findAccessibilityNodeInfosByViewId("android:id/button1").isNullOrEmpty()

            if ((isDeviceAdminClass && mentionsDeviceAdmin && mentionsNightGuardInScreen) ||
                (mentionsNightGuardInScreen && (screenText.contains("deactivate") || containsText(rootNode, "deactivate"))) ||
                (hasActionBtnNode && mentionsNightGuardInScreen)) {
                return showPuBlankBlockWindowWithReturnTrue("Device Administrator deactivation is locked by Night Guard.", 0x01)
            }
        }

        // ------------------------------------------------------------------------
        // VECTOR 2: Intercepting App Info, Overlay, Usage Access & Special Access (Android 9 - 14)
        // ------------------------------------------------------------------------
        if (packageName == "com.android.settings") {
            val isAppDetailsClass = className.contains("InstalledAppDetailsTop", ignoreCase = true) ||
                    className.contains("AppInfoDashboardFragment", ignoreCase = true) ||
                    className.contains("AppDetails", ignoreCase = true) ||
                    className.contains("InstalledAppDetails", ignoreCase = true) ||
                    className.contains("AppInfo", ignoreCase = true) ||
                    className.contains("DrawOverlayDetails", ignoreCase = true) ||
                    className.contains("OverlaySettings", ignoreCase = true) ||
                    className.contains("UsageAccessDetails", ignoreCase = true) ||
                    className.contains("HighPowerDetail", ignoreCase = true) ||
                    className.contains("WriteSettings", ignoreCase = true) ||
                    className.contains("SpaActivity", ignoreCase = true) ||
                    className.contains("SubSettings", ignoreCase = true)

            val mentionsNightGuardInScreen = screenText.contains("night_guard") ||
                    screenText.contains("night guard") ||
                    containsText(rootNode, "night_guard") ||
                    containsText(rootNode, "night guard")

            val isAppInfoContext = screenText.contains("uninstall") ||
                    screenText.contains("force stop") ||
                    screenText.contains("storage & cache") ||
                    screenText.contains("storage and cache") ||
                    screenText.contains("clear storage") ||
                    screenText.contains("clear data") ||
                    screenText.contains("app info") ||
                    screenText.contains("display over other apps") ||
                    screenText.contains("draw over other apps") ||
                    screenText.contains("appear on top") ||
                    screenText.contains("usage access") ||
                    screenText.contains("modify system settings") ||
                    screenText.contains("battery optimization") ||
                    containsText(rootNode, "force stop") ||
                    containsText(rootNode, "uninstall") ||
                    containsText(rootNode, "display over other apps") ||
                    containsText(rootNode, "draw over other apps") ||
                    containsText(rootNode, "appear on top") ||
                    containsText(rootNode, "usage access")

            if (mentionsNightGuardInScreen && isAppDetailsClass && isAppInfoContext) {
                return showPuBlankBlockWindowWithReturnTrue("Night Guard settings cannot be modified during active sessions.", 0x02)
            }

            // Inspect header view IDs that display the target application's name (Android 9 - 12)
            var headerNodes = rootNode?.findAccessibilityNodeInfosByViewId("com.android.settings:id/entity_header_title")
            if (headerNodes.isNullOrEmpty()) {
                headerNodes = rootNode?.findAccessibilityNodeInfosByViewId("com.android.settings:id/app_detail_title")
            }

            headerNodes?.forEach { node ->
                val title = node.text?.toString()?.lowercase(Locale.ROOT) ?: ""
                if (title.contains("night_guard") || title.contains("night guard")) {
                    return showPuBlankBlockWindowWithReturnTrue("Night Guard settings cannot be modified during active sessions.", 0x02)
                }
            }
        }

        // ------------------------------------------------------------------------
        // VECTOR 8: Intercepting Accessibility Service Deactivation (Android 9 - 14)
        // ------------------------------------------------------------------------
        if (packageName == "com.android.settings") {
            val isAccessibilityToggleClass = className.contains("ToggleAccessibilityServicePreferenceFragment", ignoreCase = true) ||
                    className.contains("AccessibilityDetailsSettingsFragment", ignoreCase = true) ||
                    className.contains("ToggleFeaturePreferenceFragment", ignoreCase = true) ||
                    className.contains("ToggleScreenMagnificationPreferenceFragment", ignoreCase = true) ||
                    className.contains("AccessibilitySettings", ignoreCase = true) ||
                    className.contains("SpaActivity", ignoreCase = true) ||
                    className.contains("SubSettings", ignoreCase = true)

            val mentionsNightGuardInScreen = screenText.contains("night_guard") ||
                    screenText.contains("night guard") ||
                    containsText(rootNode, "night_guard") ||
                    containsText(rootNode, "night guard")

            val isAccessibilityContext = screenText.contains("use night_guard") ||
                    screenText.contains("use night guard") ||
                    screenText.contains("shortcut") ||
                    screenText.contains("accessibility") ||
                    screenText.contains("downloaded apps") ||
                    screenText.contains("downloaded services") ||
                    screenText.contains("installed apps") ||
                    screenText.contains("installed services") ||
                    containsText(rootNode, "use night_guard") ||
                    containsText(rootNode, "use night guard") ||
                    containsText(rootNode, "accessibility")

            // Stop / Turn off confirmation dialog (Android 9 through 14)
            val isStopConfirmation = screenText.contains("stop night_guard") ||
                    screenText.contains("stop night guard") ||
                    screenText.contains("turn off night_guard") ||
                    screenText.contains("turn off night guard") ||
                    containsText(rootNode, "stop night_guard") ||
                    containsText(rootNode, "stop night guard") ||
                    containsText(rootNode, "turn off night_guard") ||
                    containsText(rootNode, "turn off night guard")

            if (isStopConfirmation || (mentionsNightGuardInScreen && isAccessibilityToggleClass && isAccessibilityContext)) {
                return showPuBlankBlockWindowWithReturnTrue("Disabling Accessibility Service is locked by Night Guard.", 0x08)
            }
        }

        // ------------------------------------------------------------------------
        // VECTOR 5: Intercepting Factory Reset & Preference Clearing
        // ------------------------------------------------------------------------
        if (packageName == "com.android.settings") {
            if (screenText.contains("reset phone") ||
                screenText.contains("reset all your preferences") ||
                screenText.contains("erase all data") ||
                screenText.contains("factory reset") ||
                containsText(rootNode, "erase all data") ||
                containsText(rootNode, "reset phone")) {
                return showPuBlankBlockWindowWithReturnTrue("Factory reset is restricted by Night Guard.", 0x45)
            }

            val masterClearNodes = rootNode?.findAccessibilityNodeInfosByViewId("com.android.settings:id/initiate_master_clear")
            if (!masterClearNodes.isNullOrEmpty()) {
                return showPuBlankBlockWindowWithReturnTrue("Factory reset is restricted by Night Guard.", 0x01)
            }
        }

        // ------------------------------------------------------------------------
        // VECTOR 6: Intercepting Multi-User / Guest Profile / PrivateSpace
        // ------------------------------------------------------------------------
        if (className == "com.android.systemui.user.ui.dialog.UserSwitchDialog" ||
            className.contains("UserSwitchDialog", ignoreCase = true)) {
            return showPuBlankBlockWindowWithReturnTrue("Switching user profiles is restricted by Night Guard.", 0x3D)
        }

        val multiUserNodes = rootNode?.findAccessibilityNodeInfosByViewId("com.android.systemui:id/multi_user_switch")
        if (!multiUserNodes.isNullOrEmpty()) {
            return showPuBlankBlockWindowWithReturnTrue("Switching user profiles is restricted by Night Guard.", 0x3D)
        }

        if (packageName == "com.android.settings" && 
            (screenText.contains("privatespace") || containsText(rootNode, "privatespace"))) {
            return showPuBlankBlockWindowWithReturnTrue("Accessing PrivateSpace is restricted by Night Guard.", 0x3D)
        }

        // ------------------------------------------------------------------------
        // VECTOR: Package Installer Direct Uninstall (Android 9 - 14)
        // ------------------------------------------------------------------------
        if (packageName == "com.google.android.packageinstaller" || 
            packageName == "com.android.packageinstaller") {
            val mentionsApp = screenText.contains("night_guard") || screenText.contains("night guard") ||
                    containsText(rootNode, "night_guard") || containsText(rootNode, "night guard")

            if (mentionsApp && (screenText.contains("uninstall") || containsText(rootNode, "uninstall") ||
                className.contains("UninstallerActivity", ignoreCase = true))) {
                return showPuBlankBlockWindowWithReturnTrue("Uninstalling Night Guard is restricted.", 0x01)
            }
        }

        // ------------------------------------------------------------------------
        // VECTOR 3: Intercepting Google Play Store Uninstall Flow
        // ------------------------------------------------------------------------
        if (packageName == "com.android.vending") {
            val mentionsApp = screenText.contains("night_guard") || screenText.contains("night guard") ||
                    containsText(rootNode, "night_guard") || containsText(rootNode, "night guard")

            if (mentionsApp && (screenText.contains("uninstall") || containsText(rootNode, "uninstall"))) {
                return showPuBlankBlockWindowWithReturnTrue("Uninstalling Night Guard via Google Play is restricted.", 0x13)
            }

            // Check "Manage apps & device" section
            val accountNodes = rootNode?.findAccessibilityNodeInfosByViewId("com.android.vending:id/my_account")
            if (!accountNodes.isNullOrEmpty()) {
                if (screenText.contains("manage") && mentionsApp) {
                    return showPuBlankBlockWindowWithReturnTrue("Uninstalling Night Guard via Google Play is restricted.", 0x13)
                }
            }
        }

        // ------------------------------------------------------------------------
        // VECTOR 4: Intercepting Launcher Drag-and-Drop / Long-Press Uninstall
        // ------------------------------------------------------------------------
        // Samsung One UI Launcher
        if (packageName == "com.sec.android.app.launcher" || 
            packageName == "com.sec.android.app.desktoplauncher") {
            val uninstallNodes = rootNode?.findAccessibilityNodeInfosByViewId("com.sec.android.app.launcher:id/multi_select_uninstall")
            if (!uninstallNodes.isNullOrEmpty()) {
                return showPuBlankBlockWindowWithReturnTrue("Uninstalling Night Guard is restricted.", 0x4C)
            }
        }

        // AOSP / Pixel / Popular Android Launchers
        if (packageName == "com.android.launcher3" || 
            packageName == "com.google.android.apps.nexuslauncher" ||
            className.contains("DesktopSettingsActivity", ignoreCase = true)) {
            val removeBtnNodes = rootNode?.findAccessibilityNodeInfosByViewId("com.android.launcher:id/btn_remove") ?:
                                 rootNode?.findAccessibilityNodeInfosByViewId("com.android.launcher3:id/btn_remove") ?:
                                 rootNode?.findAccessibilityNodeInfosByViewId("com.google.android.apps.nexuslauncher:id/btn_remove")
            if (!removeBtnNodes.isNullOrEmpty()) {
                return showPuBlankBlockWindowWithReturnTrue("Uninstalling Night Guard is restricted.", 0x4C)
            }
        }

        // Huawei Home Launcher & Minimalist Phone / third-party launchers
        if (packageName == "com.huawei.android.launcher" ||
            packageName == "com.qqlabs.minimalistlauncher" ||
            packageName.contains("launcher", ignoreCase = true)) {
            if (screenText.contains("uninstall") || containsText(rootNode, "uninstall")) {
                if (screenText.contains("night_guard") || screenText.contains("night guard") ||
                    containsText(rootNode, "night_guard") || containsText(rootNode, "night guard")) {
                    return showPuBlankBlockWindowWithReturnTrue("Uninstalling Night Guard is restricted.", 0x4C)
                }
            }
        }

        // ------------------------------------------------------------------------
        // VECTOR 7: Intercepting OEM App Managers & Second Spaces
        // ------------------------------------------------------------------------
        // Xiaomi / MIUI Security
        if (packageName == "com.miui.securitycenter" || packageName == "com.miui.securitycore") {
            val miuiDetailNodes = rootNode?.findAccessibilityNodeInfosByViewId("com.miui.securitycenter:id/app_manager_details_applabel")
            if (!miuiDetailNodes.isNullOrEmpty()) {
                val appLabel = miuiDetailNodes[0].text?.toString()?.lowercase(Locale.ROOT) ?: ""
                if (appLabel.contains("night_guard") || appLabel.contains("night guard") ||
                    screenText.contains("night_guard") || screenText.contains("night guard")) {
                    return showPuBlankBlockWindowWithReturnTrue("Tampering via device manager is restricted by Night Guard.", 0x01)
                }
            }
            if (className.contains("XSpaceSettingActivity", ignoreCase = true) ||
                !rootNode?.findAccessibilityNodeInfosByViewId("com.miui.securitycore:id/creteSpace").isNullOrEmpty()) {
                return showPuBlankBlockWindowWithReturnTrue("Tampering via Second Space is restricted by Night Guard.", 0x01)
            }
        }

        // Samsung Device Care
        if (packageName == "com.samsung.android.lool") {
            val storageBtnNodes = rootNode?.findAccessibilityNodeInfosByViewId("com.samsung.android.lool:id/storage_clean_button")
            val isCleaning = screenText.contains("storage") || screenText.contains("clean") || !storageBtnNodes.isNullOrEmpty()
            if (isCleaning &&
                (screenText.contains("night_guard") || screenText.contains("night guard") ||
                 containsText(rootNode, "night_guard") || containsText(rootNode, "night guard"))) {
                return showPuBlankBlockWindowWithReturnTrue("Tampering via Device Care is restricted by Night Guard.", 0x01)
            }
        }

        // Huawei Optimizer / Phone Manager & Ultra Power Saving
        if (packageName == "com.huawei.systemmanager") {
            val superSaveNodes = rootNode?.findAccessibilityNodeInfosByViewId("com.huawei.systemmanager:id/super_save_mode_switch")
            if (!superSaveNodes.isNullOrEmpty()) {
                return showPuBlankBlockWindowWithReturnTrue("Bypassing restrictions via Ultra Power Saving is restricted.", 0x01)
            }

            if (screenText.contains("night_guard") || screenText.contains("night guard") ||
                containsText(rootNode, "night_guard") || containsText(rootNode, "night guard")) {
                return showPuBlankBlockWindowWithReturnTrue("Tampering via Huawei Optimizer is restricted by Night Guard.", 0x01)
            }
        }

        // Huawei AppGallery
        if (packageName == "com.huawei.appmarket") {
            if ((screenText.contains("uninstall") || containsText(rootNode, "uninstall")) &&
                (screenText.contains("night_guard") || screenText.contains("night guard") ||
                 containsText(rootNode, "night_guard") || containsText(rootNode, "night guard"))) {
                return showPuBlankBlockWindowWithReturnTrue("Uninstalling Night Guard via AppGallery is restricted.", 0x13)
            }
        }

        // OPPO / ColorOS System Clone
        if (packageName == "com.coloros.systemclone") {
            return showPuBlankBlockWindowWithReturnTrue("Tampering via System Clone is restricted by Night Guard.", 0x01)
        }

        return false
    }

    private fun containsText(rootNode: AccessibilityNodeInfo?, targetText: String): Boolean {
        if (rootNode == null) return false
        val nodes = rootNode.findAccessibilityNodeInfosByText(targetText)
        return !nodes.isNullOrEmpty()
    }

    fun lockScreenIfSupported() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        }
    }

    private fun showPuBlankBlockWindowWithReturnTrue(message: String, identifier: Int): Boolean {
        // ALWAYS fire the native window manager kick actions immediately (<16ms)
        // GLOBAL_ACTION_BACK (1) + GLOBAL_ACTION_HOME (2) are native API 16+ calls across Android 9 to 14+
        performGlobalAction(GLOBAL_ACTION_BACK)
        performGlobalAction(GLOBAL_ACTION_HOME)

        val now = System.currentTimeMillis()
        if (now - lastTriggerTime < 800) {
            return true
        }
        lastTriggerTime = now
        Log.w(TAG, "Interception triggered! Vector ID: $identifier, Message: $message")

        // Step 1: Also launch Home intent as a backup in case global action is delayed by system server
        try {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            startActivity(homeIntent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start home intent", e)
        }

        // Step 2: Display overlay window with warning
        try {
            val overlayIntent = Intent(this, DetoxOverlayService::class.java).apply {
                putExtra("PENALTY_MODE", true)
                putExtra("WARNING_MESSAGE", message)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(overlayIntent)
            } else {
                startService(overlayIntent)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start overlay service", e)
        }

        // Step 3: Lock the screen natively on Android 9+ without Device Admin
        lockScreenIfSupported()

        return true
    }

    // ========================================================================
    // BROWSER & SCREEN CONTENT INSPECTION PIPELINE (PHASE 3)
    // ========================================================================

    private fun handleScreenContentChange(
        event: AccessibilityEvent,
        rootNode: AccessibilityNodeInfo
    ) {
        val packageName = event.packageName?.toString() ?: rootNode.packageName?.toString() ?: return

        // Step 1: Check if the foreground package is a browser or search app
        if (BrowserViewIdResolver.isSupportedBrowser(packageName)) {
            if (isPreviewPageClick(event)) {
                Log.w(TAG, "Blocked Preview Page menu action in $packageName")
                performGlobalAction(GLOBAL_ACTION_BACK)
                return
            }
            checkUrlInSupportedBrowsers(packageName, event, rootNode)
            return
        }

        // Step 2: Check if the package is a monitored social media app
        if (BrowserViewIdResolver.isSupportedSocialMedia(packageName)) {
            findTextAndMatchWord(packageName, event, rootNode)
            return
        }
    }

    private fun isPreviewPageClick(event: AccessibilityEvent): Boolean {
        if (event.eventType != AccessibilityEvent.TYPE_VIEW_CLICKED) return false
        val eventText = event.text.joinToString(" ") { it?.toString() ?: "" }.lowercase(Locale.ROOT)
        val sourceText = (event.source?.text?.toString() ?: "").lowercase(Locale.ROOT)
        val sourceDesc = (event.source?.contentDescription?.toString() ?: "").lowercase(Locale.ROOT)
        val combined = "$eventText $sourceText $sourceDesc"
        return combined.contains("preview page") || combined.contains("معاينة الصفحة")
    }

    private fun collectBrowserRoots(
        primaryRoot: AccessibilityNodeInfo,
        packageName: String
    ): List<AccessibilityNodeInfo> {
        val roots = ArrayList<AccessibilityNodeInfo>()
        roots.add(primaryRoot)
        try {
            for (window in windows ?: emptyList()) {
                val winRoot = window.root ?: continue
                if (winRoot != primaryRoot && winRoot.packageName?.toString() == packageName) {
                    roots.add(winRoot)
                }
            }
        } catch (_: Exception) {
            // Fall back to primaryRoot if multi-window inspection is unavailable
        }
        return roots
    }

    private fun checkUrlInSupportedBrowsers(
        packageName: String,
        event: AccessibilityEvent,
        rootNode: AccessibilityNodeInfo
    ) {
        val browserRoots = collectBrowserRoots(rootNode, packageName)

        // 1. Inspect Preview Page bottom sheets & link context menus across browser windows
        //    (Must run independently of url_bar so background safe URLs cannot mask a preview sheet)
        val hasPreviewSheet = inspectBrowserPreviewNodes(packageName, browserRoots)

        // 2. Inspect main address bar View IDs (Working Cache -> Hardcoded -> SQLite DB)
        val targetViewIds = BrowserViewIdResolver.resolveTargetViewIds(packageName, this)
        var foundAddressBar = false
        for (root in browserRoots) {
            for (viewId in targetViewIds) {
                val matchedNodes = blockerFindAccessibilityNodeInfosByViewId(root, viewId)
                if (!matchedNodes.isNullOrEmpty()) {
                    if (checkInBrowserTextNode(matchedNodes, viewId, packageName)) {
                        foundAddressBar = true
                        break
                    }
                }
            }
            if (foundAddressBar) break
        }

        // 3. Fallback: check focused editable input if address bar View ID wasn't found
        if (!foundAddressBar) {
            try {
                val focusedNode = rootNode.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                if (focusedNode != null && focusedNode.isEditable) {
                    val text = focusedNode.text?.toString()?.trim()
                    if (!text.isNullOrEmpty()) {
                        foundAddressBar = true
                        processExtractedContent(text, packageName, sourceKey = "focused_input")
                        handleSafeSearchEnforcement(focusedNode, text, packageName)
                    }
                }
            } catch (_: Exception) {
                // Safe fallback
            }
        }

        // 4. Fallback text scan when a Preview Sheet is active or no address bar was found
        //    (Covers in-app search WebViews like Google App / Bing App and renamed preview headers)
        if (hasPreviewSheet || !foundAddressBar) {
            for (root in browserRoots) {
                val extractedTexts = mutableListOf<String>()
                collectNodeTexts(root, extractedTexts, maxCount = 25)
                if (extractedTexts.isNotEmpty()) {
                    processExtractedContent(
                        extractedTexts.joinToString(" "),
                        packageName,
                        sourceKey = if (hasPreviewSheet) "preview_scan" else "webview_scan"
                    )
                }
            }
        }
    }

    private fun inspectBrowserPreviewNodes(
        packageName: String,
        browserRoots: List<AccessibilityNodeInfo>
    ): Boolean {
        val markerIds = BrowserViewIdResolver.getPreviewSheetMarkerViewIds(packageName)
        val previewIds = BrowserViewIdResolver.getBrowserPreviewViewIds(packageName)
        var hasPreviewSheet = false

        for (root in browserRoots) {
            for (markerId in markerIds) {
                if (!blockerFindAccessibilityNodeInfosByViewId(root, markerId).isNullOrEmpty()) {
                    hasPreviewSheet = true
                    break
                }
            }

            for (previewId in previewIds) {
                val nodes = blockerFindAccessibilityNodeInfosByViewId(root, previewId) ?: continue
                for (node in nodes) {
                    val text = node.text?.toString()?.trim()
                    if (!text.isNullOrEmpty()) {
                        val pkgName = node.packageName?.toString() ?: packageName
                        processExtractedContent(text, pkgName, sourceKey = "preview:$previewId")
                    }
                }
            }
        }

        return hasPreviewSheet
    }

    private fun checkInBrowserTextNode(
        nodes: List<AccessibilityNodeInfo>,
        viewId: String,
        packageName: String
    ): Boolean {
        for (node in nodes) {
            val textSequence = node.text
            if (!textSequence.isNullOrEmpty()) {
                val rawUrlOrQuery = textSequence.toString().trim()
                if (rawUrlOrQuery.isNotEmpty()) {
                    val pkgName = node.packageName?.toString() ?: packageName

                    // Optimization #3: Cache working View ID for O(1) instant match
                    BrowserViewIdResolver.cacheWorkingViewId(pkgName, viewId)

                    // Always evaluate URL/query content first so restricted searches or
                    // AMP/Turbo/redirect URLs are blocked even if SafeSearch is active
                    processExtractedContent(rawUrlOrQuery, pkgName, sourceKey = "url_bar")

                    // SafeSearch Enforcement (Anti-Loop Debounce & In-Tab Injection / Fallback)
                    handleSafeSearchEnforcement(node, rawUrlOrQuery, pkgName)
                    return true
                }
            }
        }
        return false
    }

    /**
     * SafeSearch Enforcement Pipeline (BlockerX reversed parity)
     *
     * 1. Checks if isNoVpnSafeSearchOn is enabled in DetoxPreferences.
     * 2. Checks if URL is already compliant with SafeSearch flags.
     * 3. Transforms non-safe search queries into SafeSearch URL (Google &safe=active, DDG safe.duckduckgo.com, etc.).
     * 4. Enforces 5000ms debounce window via SafeSearchDebounceManager to prevent reload loops.
     * 5. Injects URL into Chrome address bar via ACTION_SET_TEXT + ACTION_IME_ENTER on API 30+.
     * 6. Falls back to explicit ACTION_VIEW Intent with tab reuse flags for other browsers or older Android.
     */
    private fun handleSafeSearchEnforcement(
        node: AccessibilityNodeInfo,
        rawUrlOrQuery: String,
        packageName: String
    ): Boolean {
        try {
            val prefs = DetoxPreferences(this)
            if (!prefs.isNoVpnSafeSearchOn) {
                return false
            }

            // If already safe, no redirection is needed
            if (SafeSearchEngine.isUrlIsSafeUrl(rawUrlOrQuery)) {
                return false
            }

            // Generate transformed SafeSearch URL
            val transformedSafeUrl = SafeSearchEngine.preparedSafeSearchUrl(rawUrlOrQuery)
            if (transformedSafeUrl.isEmpty() || !SafeSearchEngine.isUrlIsSafeUrl(transformedSafeUrl)) {
                return false
            }

            // Debounce check: Prevent infinite reload loops within 5000ms for identical fingerprint
            val shouldRedirect = SafeSearchDebounceManager.shouldLoadSafeSearchRedirect(
                rawUrl = rawUrlOrQuery,
                safeSearchUrl = transformedSafeUrl,
                packageName = packageName
            )
            if (!shouldRedirect) {
                // Debounced: URL redirect was already dispatched recently for this query
                return true
            }

            Log.d(TAG, "Enforcing SafeSearch: '$rawUrlOrQuery' -> '$transformedSafeUrl' on $packageName")

            // Attempt in-tab injection (Chrome on Android 11+ / API 30+)
            val injected = SafeSearchActionDispatcher.loadSafeSearchUrlInCurrentTab(
                addressBarNode = node,
                newSafeSearchUrl = transformedSafeUrl,
                packageName = packageName
            )

            if (!injected) {
                // Fallback: Launch explicit ACTION_VIEW Intent reusing the current tab
                SafeSearchActionDispatcher.loadSafeUrlFromNormalUrl(
                    context = this,
                    safeSearchUrl = transformedSafeUrl,
                    browserPackage = packageName,
                    onFailure = {
                        Log.e(TAG, "SafeSearch fallback intent failed for package: $packageName")
                    }
                )
            }

            return true
        } catch (e: Exception) {
            Log.e(TAG, "Error in handleSafeSearchEnforcement", e)
            return false
        }
    }

    // Safe wrapper around Android findAccessibilityNodeInfosByViewId
    private fun blockerFindAccessibilityNodeInfosByViewId(
        node: AccessibilityNodeInfo?,
        viewId: String
    ): List<AccessibilityNodeInfo>? {
        if (node == null) return null
        return try {
            node.findAccessibilityNodeInfosByViewId(viewId)
        } catch (e: SecurityException) {
            null
        } catch (e: Exception) {
            null
        }
    }

    private fun findTextAndMatchWord(
        packageName: String,
        event: AccessibilityEvent,
        rootNode: AccessibilityNodeInfo
    ) {
        val extractedTexts = mutableListOf<String>()
        collectNodeTexts(rootNode, extractedTexts, maxCount = 25)
        if (extractedTexts.isEmpty()) return

        val combined = extractedTexts.joinToString(" ")
        processExtractedContent(combined, packageName)
    }

    private fun collectNodeTexts(
        node: AccessibilityNodeInfo?,
        outList: MutableList<String>,
        maxCount: Int
    ) {
        if (node == null || outList.size >= maxCount) return
        val text = node.text?.toString()?.trim()
        if (!text.isNullOrBlank() && text.length >= 3) {
            outList.add(text)
        }
        val count = node.childCount
        for (i in 0 until count) {
            if (outList.size >= maxCount) break
            try {
                val child = node.getChild(i)
                collectNodeTexts(child, outList, maxCount)
            } catch (e: Exception) {
                // Ignore recycled node exceptions
            }
        }
    }

    private fun processExtractedContent(
        rawContent: String,
        packageName: String,
        sourceKey: String = "default"
    ): Boolean {
        val now = System.currentTimeMillis()
        val cacheKey = "$packageName|$sourceKey"
        val previous = lastEvaluatedBySource[cacheKey]

        // Critical Optimization: Skip duplicate evaluations per source while scrolling
        if (previous != null && previous.first == rawContent && (now - previous.second) < 1500L) {
            return false
        }

        lastEvaluatedBySource[cacheKey] = Pair(rawContent, now)

        // Critical Optimization #1: Move matching logic off the UI thread to Dispatchers.Default
        val appContext = applicationContext
        serviceScope.launch {
            val result = ContentMatchingEngine.evaluateContent(rawContent, packageName, context = appContext)
            if (result.shouldBlock) {
                withContext(Dispatchers.Main) {
                    triggerUrlBlock(result, rawContent, packageName)
                }
            }
        }

        return true
    }

    private fun triggerUrlBlock(
        result: ContentMatchResult,
        url: String,
        packageName: String
    ) {
        Log.w(TAG, "URL/Content blocked: ${result.category} - $url")

        // 1. Immediately press system BACK button to kick browser away from URL
        performGlobalAction(GLOBAL_ACTION_BACK)

        // 2. Launch fullscreen block overlay
        try {
            val overlayIntent = Intent(this, DetoxOverlayService::class.java).apply {
                putExtra("PENALTY_MODE", true)
                putExtra("WARNING_TITLE", result.title)
                putExtra("WARNING_MESSAGE", result.message)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(overlayIntent)
            } else {
                startService(overlayIntent)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start overlay for URL block", e)
        }
    }

    override fun onInterrupt() {
        Log.w(TAG, "DetoxAccessibilityService interrupted")
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceJob.cancel()
        instance = null
        Log.d(TAG, "DetoxAccessibilityService destroyed")
    }
}
