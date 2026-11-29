package com.nightguard.detox.platform.bridge

import android.content.Context
import com.nightguard.detox.data.database.BlockedDomainsDatabase
import com.nightguard.detox.data.preferences.DetoxPreferences
import com.nightguard.detox.domain.engine.ContentMatchingEngine
import com.nightguard.detox.domain.engine.KeywordRuleNormalizer
import com.nightguard.detox.domain.engine.UrlNormalizerEngine
import com.nightguard.detox.domain.model.DetoxScheduleEvaluator
import com.nightguard.detox.domain.model.DetoxScheduleWindow
import com.nightguard.detox.platform.enforcement.DetoxScheduler
import com.nightguard.detox.platform.enforcement.DetoxServiceController
import com.nightguard.detox.platform.permission.InstalledAppsHelper
import com.nightguard.detox.platform.permission.SystemPermissionManager
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DetoxMethodCallHandler(
    private val context: Context,
    private val prefs: DetoxPreferences = DetoxPreferences(context),
    private val scheduler: DetoxScheduler = DetoxScheduler(context),
    private val permissionManager: SystemPermissionManager = SystemPermissionManager(context)
) : MethodChannel.MethodCallHandler {

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onMethodCall(call: MethodCall, result: MethodChannel.Result) {
        try {
            when (call.method) {
                "scheduleDetox" -> {
                    reconcileStaleActiveState()
                    if (prefs.isActive) {
                        result.success(false)
                        return
                    }
                    val startHour = call.argument<Int>("startHour") ?: 0
                    val startMinute = call.argument<Int>("startMinute") ?: 0
                    val endHour = call.argument<Int>("endHour") ?: 0
                    val endMinute = call.argument<Int>("endMinute") ?: 0

                    prefs.saveSchedule(startHour, startMinute, endHour, endMinute)
                    scheduler.schedule()
                    result.success(true)
                }

                "saveScheduleWindows" -> {
                    reconcileStaleActiveState()
                    if (prefs.isActive) {
                        result.success(false)
                        return
                    }
                    val rawWindows = call.argument<List<Map<String, Any?>>>("windows").orEmpty()
                    val parsed = rawWindows.mapIndexedNotNull { idx, map ->
                        val startH = (map["startHour"] as? Number)?.toInt() ?: return@mapIndexedNotNull null
                        val startM = (map["startMinute"] as? Number)?.toInt() ?: return@mapIndexedNotNull null
                        val endH = (map["endHour"] as? Number)?.toInt() ?: return@mapIndexedNotNull null
                        val endM = (map["endMinute"] as? Number)?.toInt() ?: return@mapIndexedNotNull null
                        val days = (map["daysOfWeek"] as? List<*>)
                            ?.mapNotNull { (it as? Number)?.toInt() }
                            ?.filter { it in 1..7 }
                            ?.toSet()
                            ?.ifEmpty { DetoxScheduleWindow.ALL_DAYS }
                            ?: DetoxScheduleWindow.ALL_DAYS
                        DetoxScheduleWindow(
                            id = (map["id"] as? String)?.takeIf { it.isNotBlank() } ?: "win_${idx + 1}",
                            label = (map["label"] as? String)?.takeIf { it.isNotBlank() } ?: "Detox Window",
                            startHour = startH.coerceIn(0, 23),
                            startMinute = startM.coerceIn(0, 59),
                            endHour = endH.coerceIn(0, 23),
                            endMinute = endM.coerceIn(0, 59),
                            daysOfWeek = days,
                            isEnabled = (map["isEnabled"] as? Boolean) ?: true
                        ).takeIf { it.isValid }
                    }
                    prefs.saveScheduleWindows(parsed)
                    scheduler.schedule()
                    result.success(true)
                }

                "startQuickFocus" -> {
                    reconcileStaleActiveState()
                    val durationMinutes = call.argument<Int>("durationMinutes") ?: 30
                    scheduler.startQuickFocus(durationMinutes)
                    result.success(true)
                }

                "cancelDetox" -> {
                    reconcileStaleActiveState()
                    if (prefs.isActive) {
                        result.success(false)
                        return
                    }
                    prefs.clearSchedule()
                    scheduler.cancelAlarms()
                    DetoxServiceController.stopOverlay(context)
                    result.success(true)
                }

                "completeOnboarding" -> {
                    prefs.isOnboardingCompleted = true
                    prefs.ensureProtectionStarted()
                    result.success(true)
                }

                "getDetoxState" -> {
                    reconcileStaleActiveState()
                    DetoxServiceController.startWatcherIfPermitted(context, permissionManager)

                    val hasAccessibility = permissionManager.isAccessibilityServiceEnabled()
                    if (hasAccessibility || prefs.isScreenGuardEnabled || prefs.isScheduled) {
                        prefs.ensureProtectionStarted()
                    }

                    val config = prefs.getScheduleConfig()
                    val windowsPayload = prefs.getScheduleWindows().map { w ->
                        mapOf(
                            "id" to w.id,
                            "label" to w.label,
                            "startHour" to w.startHour,
                            "startMinute" to w.startMinute,
                            "endHour" to w.endHour,
                            "endMinute" to w.endMinute,
                            "daysOfWeek" to w.daysOfWeek.sorted(),
                            "isEnabled" to w.isEnabled
                        )
                    }

                    val state = mapOf(
                        "startHour" to config.startHour,
                        "startMinute" to config.startMinute,
                        "endHour" to config.endHour,
                        "endMinute" to config.endMinute,
                        "isScheduled" to config.isScheduled,
                        "isActive" to config.isActive,
                        "scheduleWindows" to windowsPayload,
                        "quickLockEndTimeMillis" to prefs.quickLockEndTimeMillis,
                        "canScheduleExact" to permissionManager.canScheduleExactAlarms(),
                        "hasOverlayPermission" to permissionManager.canDrawOverlays(),
                        "hasAdminPermission" to true,
                        "hasUsageStatsPermission" to permissionManager.hasUsageStatsPermission(),
                        "isIgnoringBatteryOptimizations" to permissionManager.isIgnoringBatteryOptimizations(),
                        "hasAccessibilityPermission" to hasAccessibility,
                        "isNoVpnSafeSearchOn" to prefs.isNoVpnSafeSearchOn,
                        "isAdultBlockingEnabled" to prefs.isAdultBlockingEnabled,
                        "isDrugsBlockingEnabled" to prefs.isDrugsBlockingEnabled,
                        "isGamblingBlockingEnabled" to prefs.isGamblingBlockingEnabled,
                        "isShoppingBlockingEnabled" to prefs.isShoppingBlockingEnabled,
                        "isDatingBlockingEnabled" to prefs.isDatingBlockingEnabled,
                        "isGamingBlockingEnabled" to prefs.isGamingBlockingEnabled,
                        "isAiAppBlockingEnabled" to prefs.isAiAppBlockingEnabled,
                        "isOnboardingCompleted" to prefs.isOnboardingCompleted,
                        "streakDays" to prefs.computeCleanStreakDays(),
                        "todayBlocksCount" to prefs.todayBlocksCount,
                        "totalBlocksCount" to prefs.totalBlocksCount,
                        "userBlockedApps" to prefs.userBlockedApps.sorted(),
                        "userWhitelistedApps" to prefs.userWhitelistedApps.sorted(),
                        "customUserBlockedWebsites" to prefs.customUserBlockedWebsites.sorted(),
                        "userWebsiteWhitelist" to prefs.userWebsiteWhitelist.sorted(),
                        "customBlockedKeywords" to prefs.customBlockedKeywords.sorted(),
                        "customBlockedPhrases" to prefs.customBlockedPhrases.sorted(),
                        "userWhitelistedKeywords" to prefs.userWhitelistedKeywords.sorted(),
                        "userWhitelistedPhrases" to prefs.userWhitelistedPhrases.sorted()
                    )
                    result.success(state)
                }

                "setNoVpnSafeSearch" -> {
                    reconcileStaleActiveState()
                    val enabled = call.argument<Boolean>("enabled") ?: true
                    if (prefs.isActive && !enabled) {
                        result.success(false)
                        return
                    }
                    prefs.isNoVpnSafeSearchOn = enabled
                    result.success(true)
                }

                "setCategoryBlocking" -> {
                    reconcileStaleActiveState()
                    if (prefs.isActive) {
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

                "setExtraCategoryBlocking" -> {
                    reconcileStaleActiveState()
                    val category = call.argument<String>("category")
                    val enabled = call.argument<Boolean>("enabled") ?: false
                    if (prefs.isActive && !enabled) {
                        result.success(false)
                        return
                    }
                    when (category) {
                        "shopping" -> {
                            prefs.isShoppingBlockingEnabled = enabled
                            result.success(true)
                        }
                        "dating" -> {
                            prefs.isDatingBlockingEnabled = enabled
                            result.success(true)
                        }
                        "gaming" -> {
                            prefs.isGamingBlockingEnabled = enabled
                            result.success(true)
                        }
                        "ai" -> {
                            prefs.isAiAppBlockingEnabled = enabled
                            result.success(true)
                        }
                        else -> result.success(false)
                    }
                }

                "getInstalledApps" -> {
                    ioScope.launch {
                        val apps = runCatching { InstalledAppsHelper.getLaunchableApps(context) }
                            .getOrDefault(emptyList())
                        withContext(Dispatchers.Main) {
                            runCatching { result.success(apps) }
                        }
                    }
                }

                "addCustomDomain" -> {
                    reconcileStaleActiveState()
                    val listType = call.argument<String>("listType") ?: "blacklist"
                    val rawDomain = call.argument<String>("domain") ?: ""
                    val normalized = UrlNormalizerEngine.normalizeWebsiteDomain(rawDomain)
                    if (normalized.isNullOrBlank() || !UrlNormalizerEngine.isValidWebUrl(normalized)) {
                        result.error("INVALID_DOMAIN", "Enter a valid domain name (e.g. example.com).", null)
                        return
                    }
                    if (listType == "whitelist" && prefs.isActive) {
                        result.error("SESSION_ACTIVE", "Whitelisting domains is locked during an active detox session.", null)
                        return
                    }

                    ioScope.launch {
                        val db = BlockedDomainsDatabase.getInstance(context)
                        db.ensureInitialized()
                        ContentMatchingEngine.blockedDomainRepository = db
                        val bannedCat = ContentMatchingEngine.findBannedDomainCategory(normalized)

                        withContext(Dispatchers.Main) {
                            if (listType == "whitelist") {
                                if (bannedCat != null) {
                                    result.error(
                                        "BANNED_DOMAIN",
                                        "Cannot whitelist '$normalized' because it is a banned ${bannedCat.categoryCode.lowercase()} domain in Night Guard's database.",
                                        null
                                    )
                                    return@withContext
                                }
                                val wl = HashSet(prefs.userWebsiteWhitelist).apply { add(normalized) }
                                val bl = HashSet(prefs.customUserBlockedWebsites).apply { remove(normalized) }
                                prefs.userWebsiteWhitelist = wl
                                prefs.customUserBlockedWebsites = bl
                                result.success(true)
                            } else {
                                if (bannedCat != null) {
                                    result.error(
                                        "ALREADY_IN_DB",
                                        "'$normalized' is already blocked by Night Guard's built-in ${bannedCat.categoryCode.lowercase()} database.",
                                        null
                                    )
                                    return@withContext
                                }
                                val bl = HashSet(prefs.customUserBlockedWebsites).apply { add(normalized) }
                                val wl = HashSet(prefs.userWebsiteWhitelist).apply { remove(normalized) }
                                prefs.customUserBlockedWebsites = bl
                                prefs.userWebsiteWhitelist = wl
                                result.success(true)
                            }
                        }
                    }
                }

                "removeCustomDomain" -> {
                    reconcileStaleActiveState()
                    val listType = call.argument<String>("listType") ?: "blacklist"
                    val rawDomain = call.argument<String>("domain") ?: ""
                    val normalized = UrlNormalizerEngine.normalizeWebsiteDomain(rawDomain) ?: rawDomain.trim().lowercase()
                    if (listType == "blacklist" && prefs.isActive) {
                        result.error("SESSION_ACTIVE", "Removing blocked domains is locked during an active detox session.", null)
                        return
                    }
                    if (listType == "whitelist") {
                        prefs.userWebsiteWhitelist = HashSet(prefs.userWebsiteWhitelist).apply { remove(normalized) }
                    } else {
                        prefs.customUserBlockedWebsites = HashSet(prefs.customUserBlockedWebsites).apply { remove(normalized) }
                    }
                    result.success(true)
                }

                "addCustomWord" -> {
                    reconcileStaleActiveState()
                    val listType = call.argument<String>("listType") ?: "blacklist"
                    val rawInput = call.argument<String>("input") ?: ""
                    val entry = KeywordRuleNormalizer.normalizeInput(rawInput)
                    if (entry == null || entry.value.length < 2) {
                        result.error("INVALID_WORD", "Enter a word or phrase of at least 2 characters.", null)
                        return
                    }
                    if (listType == "whitelist") {
                        if (prefs.isActive) {
                            result.error("SESSION_ACTIVE", "Whitelisting words is locked during an active detox session.", null)
                            return
                        }
                        if (ContentMatchingEngine.isBuiltInRestrictedKeyword(rawInput)) {
                            result.error("RESTRICTED_KEYWORD", "Cannot whitelist a built-in explicit keyword.", null)
                            return
                        }
                        if (entry.isPhrase) {
                            prefs.userWhitelistedPhrases = HashSet(prefs.userWhitelistedPhrases).apply { add(entry.value) }
                            prefs.customBlockedPhrases = HashSet(prefs.customBlockedPhrases).apply { remove(entry.value) }
                        } else {
                            prefs.userWhitelistedKeywords = HashSet(prefs.userWhitelistedKeywords).apply { add(entry.value) }
                            prefs.customBlockedKeywords = HashSet(prefs.customBlockedKeywords).apply { remove(entry.value) }
                        }
                    } else {
                        if (entry.isPhrase) {
                            prefs.customBlockedPhrases = HashSet(prefs.customBlockedPhrases).apply { add(entry.value) }
                            prefs.userWhitelistedPhrases = HashSet(prefs.userWhitelistedPhrases).apply { remove(entry.value) }
                        } else {
                            prefs.customBlockedKeywords = HashSet(prefs.customBlockedKeywords).apply { add(entry.value) }
                            prefs.userWhitelistedKeywords = HashSet(prefs.userWhitelistedKeywords).apply { remove(entry.value) }
                        }
                    }
                    result.success(
                        mapOf(
                            "saved" to true,
                            "normalized" to entry.value,
                            "isPhrase" to entry.isPhrase
                        )
                    )
                }

                "removeCustomWord" -> {
                    reconcileStaleActiveState()
                    val listType = call.argument<String>("listType") ?: "blacklist"
                    val value = (call.argument<String>("value") ?: "").trim().lowercase()
                    val isPhrase = call.argument<Boolean>("isPhrase") ?: false
                    if (listType == "blacklist" && prefs.isActive) {
                        result.error("SESSION_ACTIVE", "Removing blocked words is locked during an active detox session.", null)
                        return
                    }
                    if (listType == "whitelist") {
                        if (isPhrase) {
                            prefs.userWhitelistedPhrases = HashSet(prefs.userWhitelistedPhrases).apply { remove(value) }
                        } else {
                            prefs.userWhitelistedKeywords = HashSet(prefs.userWhitelistedKeywords).apply { remove(value) }
                        }
                    } else {
                        if (isPhrase) {
                            prefs.customBlockedPhrases = HashSet(prefs.customBlockedPhrases).apply { remove(value) }
                        } else {
                            prefs.customBlockedKeywords = HashSet(prefs.customBlockedKeywords).apply { remove(value) }
                        }
                    }
                    result.success(true)
                }

                "setAppRule" -> {
                    reconcileStaleActiveState()
                    val listType = call.argument<String>("listType") ?: "blacklist"
                    val packageName = (call.argument<String>("packageName") ?: "").trim()
                    val add = call.argument<Boolean>("add") ?: true
                    if (packageName.isEmpty() || packageName == context.packageName) {
                        result.error("INVALID_APP", "Invalid package selection.", null)
                        return
                    }
                    if (prefs.isActive && ((listType == "blacklist" && !add) || (listType == "whitelist" && add))) {
                        result.error("SESSION_ACTIVE", "Modifying app protection rules is locked during an active detox session.", null)
                        return
                    }
                    val blocked = HashSet(prefs.userBlockedApps)
                    val allowed = HashSet(prefs.userWhitelistedApps)
                    if (listType == "whitelist") {
                        if (add) {
                            allowed.add(packageName)
                            blocked.remove(packageName)
                        } else {
                            allowed.remove(packageName)
                        }
                    } else {
                        if (add) {
                            blocked.add(packageName)
                            allowed.remove(packageName)
                        } else {
                            blocked.remove(packageName)
                        }
                    }
                    prefs.userBlockedApps = blocked
                    prefs.userWhitelistedApps = allowed
                    result.success(true)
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
        } catch (t: Throwable) {
            runCatching {
                result.error("INTERNAL_ERROR", t.message ?: "Unexpected native error.", null)
            }
        }
    }

    private fun reconcileStaleActiveState() {
        if (!prefs.isActive) return
        val now = Calendar.getInstance()
        val activeEnd = DetoxScheduleEvaluator.activeEndMillis(
            windows = prefs.getScheduleWindows(),
            quickLockEndMillis = prefs.quickLockEndTimeMillis,
            now = now
        )
        if (activeEnd == null) {
            prefs.quickLockEndTimeMillis = 0L
            prefs.isActive = false
            DetoxServiceController.stopOverlay(context)
        }
    }
}
