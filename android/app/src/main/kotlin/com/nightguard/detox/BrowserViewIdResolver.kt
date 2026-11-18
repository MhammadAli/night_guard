package com.nightguard.detox

import android.content.Context
import com.nightguard.detox.database.AppWithUrlViewIdDatabase
import java.util.concurrent.ConcurrentHashMap

/**
 * Hardcoded & Dynamic Browser View-ID Resolver with High-Performance In-Memory Caching.
 *
 * Optimizations:
 * 1. Pre-mapped table for 14 leading Android web browsers.
 * 2. Dynamic Room / SQLite fallback for newly updated browsers.
 * 3. Working View-ID Cache (ConcurrentHashMap): Once a browser's address bar is found,
 *    its specific View ID is cached and placed first in line for instant O(1) retrieval
 *    on subsequent accessibility events without repeated tree lookups.
 */
object BrowserViewIdResolver {

    const val APP_TYPE_SOCIAL_MEDIA = 1
    const val APP_TYPE_BROWSER = 2
    const val APP_TYPE_AI = 3

    // Working View ID Cache (PackageName -> WorkingViewIdResName)
    // Avoids checking 3-5 fallback IDs on every frame once the active one is identified
    private val workingViewIdCache = ConcurrentHashMap<String, String>()

    // Set of known browser & search app package prefixes/identifiers
    private val SUPPORTED_BROWSER_PACKAGES = setOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.chrome.dev",
        "com.chrome.canary",
        "org.chromium.chrome",
        "org.mozilla.firefox",
        "org.mozilla.rocket",
        "com.brave.browser",
        "com.nationaledtech.spinbrowser",
        "com.opera.browser",
        "com.opera.mini.native",
        "org.torproject.torbrowser",
        "com.vivaldi.browser",
        "com.microsoft.emmx",
        "com.microsoft.bing",
        "com.google.android.apps.searchlite",
        "com.google.android.googlequicksearchbox",
        "com.duckduckgo.mobile.android",
        "com.yandex.browser",
        "ru.yandex.searchplugin",
        "com.instantbits.cast.webvideo",
        "com.hsv.freeadblockerbrowser",
        "com.aloha.browser",
        "com.sec.android.app.sbrowser" // Samsung Internet
    )

    private val SUPPORTED_SOCIAL_MEDIA_PACKAGES = setOf(
        "com.instagram.android",
        "com.zhiliaoapp.musically", // TikTok
        "com.ss.android.ugc.trill",  // TikTok regional
        "com.twitter.android",
        "com.reddit.frontpage",
        "com.facebook.katana",
        "com.facebook.lite",
        "com.snapchat.android"
    )

    private val SUPPORTED_AI_PACKAGES = setOf(
        "com.openai.chatgpt",
        "com.anthropic.claude",
        "ai.perplexity.app.android",
        "com.microsoft.copilot"
    )

    /**
     * Resolves target view IDs for a package according to category:
     * 1 = Social Media (read by text hierarchy)
     * 2 = Supported Browsers (resolved by View ID)
     * 3 = AI Apps (read by text hierarchy)
     */
    fun getSupportedAppViewIdFromPackageName(packageName: String, appType: Int): ArrayList<String> {
        return when (appType) {
            APP_TYPE_SOCIAL_MEDIA -> ArrayList()
            APP_TYPE_BROWSER -> getBrowserViewIds(packageName)
            APP_TYPE_AI -> ArrayList()
            else -> ArrayList()
        }
    }

    /**
     * Resolves browser address-bar View IDs in prioritized order:
     * 1. Cached successful View ID (if available, tested first).
     * 2. Hardcoded known View IDs for the 14 browsers.
     * 3. Dynamic database fallback entries (from SQLite).
     */
    fun resolveTargetViewIds(packageName: String, context: Context? = null): ArrayList<String> {
        val result = LinkedHashSet<String>()

        // 1. Check Working Cache first (Optimization #3)
        workingViewIdCache[packageName]?.let { cachedId ->
            result.add(cachedId)
        }

        // 2. Add Hardcoded known IDs
        val hardcodedIds = getBrowserViewIds(packageName)
        result.addAll(hardcodedIds)

        // 3. Fallback: Query dynamic SQLite DB if hardcoded list is empty or for extra custom IDs
        try {
            val dbDao = AppWithUrlViewIdDatabase.getDao(context)
            val dbEntries = dbDao.findViewIdUsingPackageName(packageName)
            for (entry in dbEntries) {
                result.add(entry.viewIdResName)
            }
        } catch (e: Exception) {
            // Non-critical fallback failure
        }

        return ArrayList(result)
    }

    /**
     * Caches the View ID that successfully returned an address bar node.
     */
    fun cacheWorkingViewId(packageName: String, viewId: String) {
        workingViewIdCache[packageName] = viewId
    }

    /**
     * Retrieves the cached View ID for a package, if any.
     */
    fun getCachedWorkingViewId(packageName: String): String? {
        return workingViewIdCache[packageName]
    }

    /**
     * Invalidates cache for a specific package or all packages (e.g. after browser update).
     */
    fun clearCache(packageName: String? = null) {
        if (packageName != null) {
            workingViewIdCache.remove(packageName)
        } else {
            workingViewIdCache.clear()
        }
    }

    /**
     * Checks if the package is a known web browser.
     */
    fun isSupportedBrowser(packageName: String): Boolean {
        for (browserPkg in SUPPORTED_BROWSER_PACKAGES) {
            if (packageName.contains(browserPkg, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    /**
     * Checks if the package is a monitored social media app.
     */
    fun isSupportedSocialMedia(packageName: String): Boolean {
        for (socialPkg in SUPPORTED_SOCIAL_MEDIA_PACKAGES) {
            if (packageName.contains(socialPkg, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    /**
     * Checks if the package is a monitored AI app.
     */
    fun isSupportedAiApp(packageName: String): Boolean {
        for (aiPkg in SUPPORTED_AI_PACKAGES) {
            if (packageName.contains(aiPkg, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    /**
     * Returns View IDs used by Chromium / browser Preview Page bottom sheets and link context menus.
     */
    fun getBrowserPreviewViewIds(packageName: String): List<String> {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) return emptyList()
        return listOf(
            "$pkg:id/origin",
            "$pkg:id/title",
            "$pkg:id/sheet_title",
            "$pkg:id/subtitle",
            "$pkg:id/publisher",
            "$pkg:id/context_menu_title",
            "$pkg:id/title_and_url",
            "$pkg:id/url",
            "$pkg:id/toolbar_url"
        )
    }

    /**
     * Returns View IDs that uniquely indicate an open Chrome/Chromium Preview Page bottom sheet.
     */
    fun getPreviewSheetMarkerViewIds(packageName: String): List<String> {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) return emptyList()
        return listOf(
            "$pkg:id/open_in_new_tab",
            "$pkg:id/ephemeral_tab_control_bar"
        )
    }

    /**
     * Hardcoded View-ID mappings for major Android browsers and search apps.
     */
    private fun getBrowserViewIds(pkg: String): ArrayList<String> {
        val lowerPkg = pkg.lowercase()

        // 1. Google Chrome & Chromium variants
        if (lowerPkg.contains("com.android.chrome") ||
            lowerPkg.contains("com.chrome.") ||
            lowerPkg.contains("org.chromium.chrome")
        ) {
            return arrayListOf(
                "$pkg:id/url_bar",
                "$pkg:id/title_bar"
            )
        }

        // 2. Mozilla Firefox
        if (lowerPkg.contains("org.mozilla.firefox")) {
            return arrayListOf(
                "org.mozilla.firefox:id/mozac_browser_toolbar_url_view",
                "ADDRESSBAR_URL_BOX",
                "ADDRESSBAR_SEARCH_BOX"
            )
        }

        // 3. Firefox Lite / Rocket
        if (lowerPkg.contains("org.mozilla.rocket")) {
            return arrayListOf("org.mozilla.rocket:id/display_url")
        }

        // 4. Brave Browser
        if (lowerPkg.contains("com.brave.browser")) {
            return arrayListOf("com.brave.browser:id/url_bar")
        }

        // 5. Spin Browser
        if (lowerPkg.contains("com.nationaledtech.spinbrowser")) {
            return arrayListOf("com.nationaledtech.spinbrowser:id/mozac_browser_toolbar_url_view")
        }

        // 6. Opera Browser
        if (lowerPkg.contains("com.opera.browser")) {
            return arrayListOf("com.opera.browser:id/url_field")
        }

        // 7. Opera Mini
        if (lowerPkg.contains("com.opera.mini.native")) {
            return arrayListOf("com.opera.mini.native:id/url_field")
        }

        // 8. Tor Browser
        if (lowerPkg.contains("org.torproject.torbrowser")) {
            return arrayListOf("org.torproject.torbrowser:id/mozac_browser_toolbar_url_view")
        }

        // 9. Vivaldi Browser
        if (lowerPkg.contains("com.vivaldi.browser")) {
            return arrayListOf("com.vivaldi.browser:id/url_bar")
        }

        // 10. Microsoft Edge & Bing App
        if (lowerPkg.contains("com.microsoft.emmx")) {
            return arrayListOf("com.microsoft.emmx:id/url_bar")
        }
        if (lowerPkg.contains("com.microsoft.bing")) {
            return arrayListOf(
                "com.microsoft.bing:id/url_bar",
                "com.microsoft.bing:id/search_box"
            )
        }

        // 11. Google Go (Search Lite) & Google App
        if (lowerPkg.contains("com.google.android.apps.searchlite")) {
            return arrayListOf("com.google.android.apps.searchlite:id/webx_url_bar")
        }
        if (lowerPkg.contains("com.google.android.googlequicksearchbox")) {
            return arrayListOf(
                "com.google.android.googlequicksearchbox:id/url_bar",
                "com.google.android.googlequicksearchbox:id/googleapp_search_box",
                "com.google.android.googlequicksearchbox:id/search_box"
            )
        }

        // 12. Web Video Cast
        if (lowerPkg.contains("com.instantbits.cast.webvideo")) {
            return arrayListOf("com.instantbits.cast.webvideo:id/addressBar")
        }

        // 13. Free Adblocker Browser
        if (lowerPkg.contains("com.hsv.freeadblockerbrowser")) {
            return arrayListOf("com.hsv.freeadblockerbrowser:id/url_bar")
        }

        // 14. Aloha Browser
        if (lowerPkg.contains("com.aloha.browser")) {
            return arrayListOf("com.aloha.browser:id/addressBarEditText")
        }

        // 15. Samsung Internet
        if (lowerPkg.contains("com.sec.android.app.sbrowser")) {
            return arrayListOf("com.sec.android.app.sbrowser:id/location_bar_edit_text")
        }

        // 16. DuckDuckGo Privacy Browser
        if (lowerPkg.contains("com.duckduckgo.mobile.android")) {
            return arrayListOf(
                "com.duckduckgo.mobile.android:id/omnibarTextInput",
                "com.duckduckgo.mobile.android:id/url_bar"
            )
        }

        // 17. Yandex Browser & Yandex Search App
        if (lowerPkg.contains("com.yandex.browser")) {
            return arrayListOf(
                "com.yandex.browser:id/bro_omnibar_address_title_text",
                "com.yandex.browser:id/url_bar"
            )
        }
        if (lowerPkg.contains("ru.yandex.searchplugin")) {
            return arrayListOf(
                "ru.yandex.searchplugin:id/bro_omnibar_address_title_text",
                "ru.yandex.searchplugin:id/url_bar"
            )
        }

        return arrayListOf()
    }
}

/**
 * Compatibility wrapper matching original pseudo-code signature:
 * MyAccessibilityServiceUtils.getSupportedAppViewIdFromPackageName(packageName, appType)
 */
object MyAccessibilityServiceUtils {
    fun getSupportedAppViewIdFromPackageName(packageName: String, appType: Int): ArrayList<String> {
        return BrowserViewIdResolver.getSupportedAppViewIdFromPackageName(packageName, appType)
    }
}
