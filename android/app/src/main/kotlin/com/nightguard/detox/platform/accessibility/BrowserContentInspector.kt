package com.nightguard.detox.platform.accessibility

import android.content.Context
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.nightguard.detox.domain.engine.ContentMatchingEngine
import com.nightguard.detox.domain.engine.SafeSearchDebounceManager
import com.nightguard.detox.domain.engine.SafeSearchEngine
import com.nightguard.detox.domain.model.ContentMatchResult
import com.nightguard.detox.domain.repository.DetoxSettingsRepository
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BrowserContentInspector(
    private val context: Context,
    private val settings: DetoxSettingsRepository,
    private val scope: CoroutineScope,
    private val onPreviewBlocked: () -> Unit,
    private val onContentBlocked: (ContentMatchResult) -> Unit
) {

    companion object {
        private const val TAG = "BrowserContentInspector"
        private const val EVENT_DEDUP_MS = 1500L
        private const val BROWSER_CONTENT_THROTTLE_MS = 350L
        private const val SOCIAL_CONTENT_THROTTLE_MS = 750L
        private const val MAX_COLLECTED_TEXTS = 25
        private const val MAX_TREE_DEPTH = 12
        private const val MAX_NODES_VISITED = 120

        private val HISTORY_CLEANUP_CLASSES = listOf(
            "HistoryActivity",
            "ClearBrowsingData",
            "DeleteBrowsingData",
            "BrowsingData",
            "SettingsActivity"
        )

        private val HISTORY_CLEANUP_HEADERS = listOf(
            "clear browsing data",
            "delete browsing data",
            "محو بيانات التصفح",
            "حذف بيانات التصفح"
        )

        internal fun isBrowserHistoryOrDataCleanupScreen(
            className: String?,
            headerTexts: List<String>
        ): Boolean {
            val cls = className ?: ""
            if (HISTORY_CLEANUP_CLASSES.any { cls.contains(it, ignoreCase = true) }) {
                return true
            }
            val topHeader = headerTexts
                .take(6)
                .joinToString(" ")
                .lowercase(Locale.ROOT)
            return HISTORY_CLEANUP_HEADERS.any { topHeader.contains(it) }
        }
    }

    private val lastEvaluatedBySource = ConcurrentHashMap<String, Pair<String, Long>>()
    private val lastInspectedByPackage = ConcurrentHashMap<String, Long>()

    fun shouldInspectEvent(
        eventType: Int,
        packageName: String?,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val pkg = packageName?.trim()
        if (pkg.isNullOrEmpty()) return false
        val isBrowser = BrowserViewIdResolver.isSupportedBrowser(pkg)
        val isSocial = !isBrowser && BrowserViewIdResolver.isSupportedSocialMedia(pkg)
        if (!isBrowser && !isSocial) return false

        if (eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            lastInspectedByPackage[pkg] = nowMs
            return true
        }

        val throttleMs = if (isBrowser) BROWSER_CONTENT_THROTTLE_MS else SOCIAL_CONTENT_THROTTLE_MS
        val last = lastInspectedByPackage[pkg] ?: 0L
        if (nowMs - last < throttleMs) {
            return false
        }
        lastInspectedByPackage[pkg] = nowMs
        return true
    }

    fun inspect(
        event: AccessibilityEvent,
        rootNode: AccessibilityNodeInfo,
        windowsProvider: () -> List<AccessibilityWindowInfo>?
    ) {
        try {
            val packageName = event.packageName?.toString()
                ?: rootNode.packageName?.toString()
                ?: return

            if (BrowserViewIdResolver.isSupportedBrowser(packageName)) {
                if (isPreviewPageClick(event)) {
                    Log.w(TAG, "Blocked Preview Page menu action in $packageName")
                    onPreviewBlocked()
                    return
                }
                checkUrlInSupportedBrowsers(
                    packageName = packageName,
                    rootNode = rootNode,
                    windows = windowsProvider(),
                    eventClassName = event.className?.toString()
                )
                return
            }

            if (BrowserViewIdResolver.isSupportedSocialMedia(packageName)) {
                if (settings.userWhitelistedApps.contains(packageName)) {
                    return
                }
                val extractedTexts = mutableListOf<String>()
                collectNodeTexts(rootNode, extractedTexts, MAX_COLLECTED_TEXTS)
                if (extractedTexts.isNotEmpty()) {
                    processExtractedContent(extractedTexts.joinToString(" "), packageName)
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Inspection error", t)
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
        packageName: String,
        windows: List<AccessibilityWindowInfo>?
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
        rootNode: AccessibilityNodeInfo,
        windows: List<AccessibilityWindowInfo>?,
        eventClassName: String? = null
    ) {
        val browserRoots = collectBrowserRoots(rootNode, packageName, windows)
        val hasPreviewSheet = inspectBrowserPreviewNodes(packageName, browserRoots)

        val targetViewIds = BrowserViewIdResolver.resolveTargetViewIds(packageName, context)
        var foundAddressBar = false
        for (root in browserRoots) {
            for (viewId in targetViewIds) {
                val matchedNodes = safeFindByViewId(root, viewId)
                if (!matchedNodes.isNullOrEmpty() && checkInBrowserTextNode(matchedNodes, viewId, packageName)) {
                    foundAddressBar = true
                    break
                }
            }
            if (foundAddressBar) break
        }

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

        if (hasPreviewSheet || !foundAddressBar) {
            for (root in browserRoots) {
                val extractedTexts = mutableListOf<String>()
                collectNodeTexts(root, extractedTexts, MAX_COLLECTED_TEXTS)
                if (extractedTexts.isNotEmpty()) {
                    if (!hasPreviewSheet &&
                        !foundAddressBar &&
                        isBrowserHistoryOrDataCleanupScreen(eventClassName, extractedTexts)
                    ) {
                        continue
                    }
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
        var hasPreviewSheet = false

        for (root in browserRoots) {
            if (markerIds.any { !safeFindByViewId(root, it).isNullOrEmpty() }) {
                hasPreviewSheet = true
                break
            }
        }

        if (!hasPreviewSheet && browserRoots.size <= 1) {
            return false
        }

        val previewIds = BrowserViewIdResolver.getBrowserPreviewViewIds(packageName)
        for (root in browserRoots) {
            for (previewId in previewIds) {
                val nodes = safeFindByViewId(root, previewId) ?: continue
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
            val rawUrlOrQuery = node.text?.toString()?.trim()
            if (!rawUrlOrQuery.isNullOrEmpty()) {
                val pkgName = node.packageName?.toString() ?: packageName
                BrowserViewIdResolver.cacheWorkingViewId(pkgName, viewId)
                processExtractedContent(rawUrlOrQuery, pkgName, sourceKey = "url_bar")
                handleSafeSearchEnforcement(node, rawUrlOrQuery, pkgName)
                return true
            }
        }
        return false
    }

    private fun handleSafeSearchEnforcement(
        node: AccessibilityNodeInfo,
        rawUrlOrQuery: String,
        packageName: String
    ): Boolean {
        return try {
            if (!settings.isNoVpnSafeSearchOn ||
                !settings.isAdultBlockingEnabled ||
                SafeSearchEngine.isUrlIsSafeUrl(rawUrlOrQuery)
            ) {
                return false
            }

            val transformedSafeUrl = SafeSearchEngine.preparedSafeSearchUrl(rawUrlOrQuery)
            if (transformedSafeUrl.isEmpty() || !SafeSearchEngine.isUrlIsSafeUrl(transformedSafeUrl)) {
                return false
            }

            val shouldRedirect = SafeSearchDebounceManager.shouldLoadSafeSearchRedirect(
                rawUrl = rawUrlOrQuery,
                safeSearchUrl = transformedSafeUrl,
                packageName = packageName
            )
            if (!shouldRedirect) return true

            Log.d(TAG, "Enforcing SafeSearch: '$rawUrlOrQuery' -> '$transformedSafeUrl' on $packageName")

            val injected = SafeSearchActionDispatcher.loadSafeSearchUrlInCurrentTab(
                addressBarNode = node,
                newSafeSearchUrl = transformedSafeUrl,
                packageName = packageName
            )
            if (!injected) {
                SafeSearchActionDispatcher.loadSafeUrlFromNormalUrl(
                    context = context,
                    safeSearchUrl = transformedSafeUrl,
                    browserPackage = packageName,
                    onFailure = { Log.e(TAG, "SafeSearch fallback intent failed for package: $packageName") }
                )
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error in handleSafeSearchEnforcement", e)
            false
        }
    }

    private fun safeFindByViewId(
        node: AccessibilityNodeInfo?,
        viewId: String
    ): List<AccessibilityNodeInfo>? {
        if (node == null) return null
        return try {
            node.findAccessibilityNodeInfosByViewId(viewId)
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun collectNodeTexts(
        node: AccessibilityNodeInfo?,
        outList: MutableList<String>,
        maxCount: Int,
        depth: Int = 0,
        visited: IntArray = intArrayOf(0)
    ) {
        if (node == null ||
            outList.size >= maxCount ||
            depth > MAX_TREE_DEPTH ||
            visited[0] >= MAX_NODES_VISITED
        ) {
            return
        }
        visited[0]++

        val text = node.text?.toString()?.trim()
        if (!text.isNullOrBlank() && text.length >= 3) {
            outList.add(text)
        }
        val count = node.childCount
        for (i in 0 until count) {
            if (outList.size >= maxCount || visited[0] >= MAX_NODES_VISITED) break
            try {
                collectNodeTexts(node.getChild(i), outList, maxCount, depth + 1, visited)
            } catch (_: Exception) {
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
        if (previous != null && previous.first == rawContent && (now - previous.second) < EVENT_DEDUP_MS) {
            return false
        }

        lastEvaluatedBySource[cacheKey] = Pair(rawContent, now)

        scope.launch {
            val result = ContentMatchingEngine.evaluateContent(rawContent, packageName, settings)
            if (result.shouldBlock) {
                withContext(Dispatchers.Main) {
                    onContentBlocked(result)
                }
            }
        }
        return true
    }
}
