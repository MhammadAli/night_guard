package com.nightguard.detox.guard

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import com.nightguard.detox.DetoxAccessibilityService
import com.nightguard.detox.domain.repository.DetoxSettingsRepository
import com.nightguard.detox.platform.accessibility.BrowserViewIdResolver
import com.nightguard.detox.platform.permission.BankingAppDetector
import java.util.Locale

/**
 * Filters foreground applications so ScreenGuard only runs inference on high-risk
 * browsers, social media, messaging, and video/media players.
 */
class AppFilterGate(
    private val foregroundAppDetector: ForegroundAppDetector
) {
    private var settings: DetoxSettingsRepository? = null

    constructor(
        context: Context,
        settings: DetoxSettingsRepository? = null
    ) : this(UsageAndAccessibilityDetector(context.applicationContext)) {
        this.settings = settings
    }

    constructor(
        foregroundAppDetector: ForegroundAppDetector,
        settings: DetoxSettingsRepository?
    ) : this(foregroundAppDetector) {
        this.settings = settings
    }

    companion object {
        private val EXCLUDED_EXACT_PACKAGES = setOf(
            "com.nightguard.detox",
            "com.android.systemui",
            "com.android.settings",
            "com.google.android.packageinstaller",
            "com.android.packageinstaller",
            "com.android.dialer",
            "com.google.android.dialer",
            "com.samsung.android.dialer",
            "com.android.server.telecom",
            "com.android.contacts",
            "com.google.android.contacts",
            "com.android.calculator2",
            "com.google.android.calculator",
            "com.sec.android.app.popupcalculator",
            "com.miui.calculator",
            "com.android.deskclock",
            "com.google.android.deskclock",
            "com.miui.home",
            "com.sec.android.app.launcher",
            "com.sec.android.app.desktoplauncher",
            "com.android.launcher3",
            "com.google.android.apps.nexuslauncher",
            "com.huawei.android.launcher",
            "com.oppo.launcher",
            "com.oneplus.launcher",
            "com.miui.securitycenter",
            "com.miui.securitycore",
            "com.samsung.android.lool",
            "com.huawei.systemmanager"
        )

        private val EXCLUDED_SUBSTRINGS = listOf(
            "launcher",
            "dialer",
            "calculator",
            "bank",
            "wallet",
            "gpay",
            "samsung.android.spay",
            "paypal",
            "revolut",
            "wise",
            "venmo",
            "cashapp",
            "authenticator",
            "authy",
            "fido",
            "inputmethod",
            "keyboard",
            "honeyboard",
            "gboard",
            "swiftkey"
        )

        private val BROWSER_KEYWORDS = listOf(
            "browser",
            "chrome",
            "firefox",
            "opera",
            "brave",
            "duckduckgo",
            "sbrowser",
            "emmx",
            "vivaldi",
            "yandex",
            "kiwi",
            "ucmobile"
        )

        private val SOCIAL_KEYWORDS = listOf(
            "instagram",
            "tiktok",
            "musically",
            "trill",
            "twitter",
            "com.x.android",
            "reddit",
            "tumblr",
            "pinterest",
            "barcelona",
            "snapchat",
            "facebook",
            "vkontakte",
            "9gag",
            "imgur",
            "bsky",
            "mastodon"
        )

        private val MESSAGING_KEYWORDS = listOf(
            "org.telegram",
            "challegram",
            "whatsapp",
            "discord",
            "securesms",
            "viber",
            "jp.naver.line",
            "facebook.orca",
            "kik.android",
            "kakao.talk",
            "tencent.mm"
        )

        private val VIDEO_MEDIA_KEYWORDS = listOf(
            "youtube",
            "twitch",
            "videolan.vlc",
            "mxtech.videoplayer",
            "mpv",
            "brouken.player",
            "dailymotion",
            "vimeo",
            "bilibili",
            "gallery",
            "photos",
            "nbu.files",
            "documentsui",
            "myfiles",
            "fileexplorer",
            "filemanager",
            "photoviewer",
            "webview"
        )

        fun shouldScanPackage(packageName: String?): Boolean {
            if (packageName.isNullOrBlank()) return false
            val pkg = packageName.trim().lowercase(Locale.ROOT)

            if (pkg in EXCLUDED_EXACT_PACKAGES) return false
            if (BankingAppDetector.isProtectedBankingPackage(pkg)) return false
            if (EXCLUDED_SUBSTRINGS.any { pkg.contains(it) }) return false

            if (BrowserViewIdResolver.isSupportedBrowser(pkg) ||
                BrowserViewIdResolver.isSupportedSocialMedia(pkg)
            ) {
                return true
            }

            return BROWSER_KEYWORDS.any { pkg.contains(it) } ||
                    SOCIAL_KEYWORDS.any { pkg.contains(it) } ||
                    MESSAGING_KEYWORDS.any { pkg.contains(it) } ||
                    VIDEO_MEDIA_KEYWORDS.any { pkg.contains(it) }
        }
    }

    fun currentScanTargetPackage(): String? {
        val pkg = foregroundAppDetector.currentForegroundPackage()
        if (BankingAppDetector.isProtectedBankingPackage(pkg, settings)) {
            return null
        }
        if (pkg != null && settings?.userWhitelistedApps?.contains(pkg) == true) {
            return null
        }
        return if (shouldScanPackage(pkg)) pkg else null
    }
}

private class UsageAndAccessibilityDetector(
    private val context: Context
) : ForegroundAppDetector {

    private val usageStatsManager =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager

    @Volatile
    private var lastUsagePackage: String? = null
    @Volatile
    private var lastUsageQueryMs: Long = 0L

    override fun currentForegroundPackage(): String? {
        DetoxAccessibilityService.instance?.resolveActiveAppPackage()?.let { pkg ->
            if (pkg.isNotBlank()) return pkg
        }
        DetoxAccessibilityService.currentForegroundPackage?.let { pkg ->
            if (pkg.isNotBlank()) return pkg
        }

        val usm = usageStatsManager ?: return null
        val now = System.currentTimeMillis()
        val lookbackStart = if (lastUsageQueryMs > 0L) {
            (lastUsageQueryMs - 2_000L).coerceAtLeast(now - 600_000L)
        } else {
            now - 600_000L
        }
        val events = runCatching { usm.queryEvents(lookbackStart, now) }.getOrNull()
        lastUsageQueryMs = now

        if (events != null) {
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED && !event.packageName.isNullOrBlank()) {
                    lastUsagePackage = event.packageName
                }
            }
        }

        if (lastUsagePackage.isNullOrBlank()) {
            val stats = runCatching {
                usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 600_000L, now)
            }.getOrNull()
            lastUsagePackage = stats
                ?.filter { !it.packageName.isNullOrBlank() && it.lastTimeUsed > 0L }
                ?.maxByOrNull { it.lastTimeUsed }
                ?.packageName
        }

        return lastUsagePackage
    }
}
