package com.nightguard.detox.platform.accessibility

import android.content.Context
import com.nightguard.detox.data.database.AppWithUrlViewIdDatabase
import java.util.concurrent.ConcurrentHashMap

/**
 * Hardcoded & Dynamic Browser View-ID Resolver with In-Memory Working ID Caching.
 */
object BrowserViewIdResolver {

    const val APP_TYPE_SOCIAL_MEDIA = 1
    const val APP_TYPE_BROWSER = 2
    const val APP_TYPE_AI = 3

    private val workingViewIdCache = ConcurrentHashMap<String, String>()
    private val dbViewIdCache = ConcurrentHashMap<String, List<String>>()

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
        "com.sec.android.app.sbrowser"
    )

    private val SUPPORTED_SOCIAL_MEDIA_PACKAGES = setOf(
        "com.instagram.android",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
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

    private val BROWSER_VIEW_ID_RULES: List<Pair<String, List<String>>> = listOf(
        "org.mozilla.firefox" to listOf(
            "org.mozilla.firefox:id/mozac_browser_toolbar_url_view",
            "ADDRESSBAR_URL_BOX",
            "ADDRESSBAR_SEARCH_BOX"
        ),
        "org.mozilla.rocket" to listOf("org.mozilla.rocket:id/display_url"),
        "com.brave.browser" to listOf("com.brave.browser:id/url_bar"),
        "com.nationaledtech.spinbrowser" to listOf(
            "com.nationaledtech.spinbrowser:id/mozac_browser_toolbar_url_view"
        ),
        "com.opera.browser" to listOf("com.opera.browser:id/url_field"),
        "com.opera.mini.native" to listOf("com.opera.mini.native:id/url_field"),
        "org.torproject.torbrowser" to listOf(
            "org.torproject.torbrowser:id/mozac_browser_toolbar_url_view"
        ),
        "com.vivaldi.browser" to listOf("com.vivaldi.browser:id/url_bar"),
        "com.microsoft.emmx" to listOf("com.microsoft.emmx:id/url_bar"),
        "com.microsoft.bing" to listOf(
            "com.microsoft.bing:id/url_bar",
            "com.microsoft.bing:id/search_box"
        ),
        "com.google.android.apps.searchlite" to listOf(
            "com.google.android.apps.searchlite:id/webx_url_bar"
        ),
        "com.google.android.googlequicksearchbox" to listOf(
            "com.google.android.googlequicksearchbox:id/url_bar",
            "com.google.android.googlequicksearchbox:id/googleapp_search_box",
            "com.google.android.googlequicksearchbox:id/search_box"
        ),
        "com.instantbits.cast.webvideo" to listOf("com.instantbits.cast.webvideo:id/addressBar"),
        "com.hsv.freeadblockerbrowser" to listOf("com.hsv.freeadblockerbrowser:id/url_bar"),
        "com.aloha.browser" to listOf("com.aloha.browser:id/addressBarEditText"),
        "com.sec.android.app.sbrowser" to listOf(
            "com.sec.android.app.sbrowser:id/location_bar_edit_text"
        ),
        "com.duckduckgo.mobile.android" to listOf(
            "com.duckduckgo.mobile.android:id/omnibarTextInput",
            "com.duckduckgo.mobile.android:id/url_bar"
        ),
        "com.yandex.browser" to listOf(
            "com.yandex.browser:id/bro_omnibar_address_title_text",
            "com.yandex.browser:id/url_bar"
        ),
        "ru.yandex.searchplugin" to listOf(
            "ru.yandex.searchplugin:id/bro_omnibar_address_title_text",
            "ru.yandex.searchplugin:id/url_bar"
        )
    )

    fun getSupportedAppViewIdFromPackageName(packageName: String, appType: Int): ArrayList<String> {
        return when (appType) {
            APP_TYPE_BROWSER -> getBrowserViewIds(packageName)
            APP_TYPE_SOCIAL_MEDIA, APP_TYPE_AI -> ArrayList()
            else -> ArrayList()
        }
    }

    fun resolveTargetViewIds(packageName: String, context: Context? = null): ArrayList<String> {
        val result = LinkedHashSet<String>()

        workingViewIdCache[packageName]?.let { result.add(it) }
        result.addAll(getBrowserViewIds(packageName))

        try {
            val dbIds = if (context != null) {
                dbViewIdCache.getOrPut(packageName) {
                    val dbDao = AppWithUrlViewIdDatabase.getDao(context)
                    dbDao.findViewIdUsingPackageName(packageName).map { it.viewIdResName }
                }
            } else {
                val dbDao = AppWithUrlViewIdDatabase.getDao(null)
                dbDao.findViewIdUsingPackageName(packageName).map { it.viewIdResName }
            }
            result.addAll(dbIds)
        } catch (_: Exception) {
            // Non-critical fallback failure
        }

        return ArrayList(result)
    }

    fun cacheWorkingViewId(packageName: String, viewId: String) {
        workingViewIdCache[packageName] = viewId
    }

    fun getCachedWorkingViewId(packageName: String): String? = workingViewIdCache[packageName]

    fun clearCache(packageName: String? = null) {
        if (packageName != null) {
            workingViewIdCache.remove(packageName)
            dbViewIdCache.remove(packageName)
        } else {
            workingViewIdCache.clear()
            dbViewIdCache.clear()
        }
    }

    fun isSupportedBrowser(packageName: String): Boolean =
        SUPPORTED_BROWSER_PACKAGES.any { packageName.contains(it, ignoreCase = true) }

    fun isSupportedSocialMedia(packageName: String): Boolean =
        SUPPORTED_SOCIAL_MEDIA_PACKAGES.any { packageName.contains(it, ignoreCase = true) }

    fun isSupportedAiApp(packageName: String): Boolean =
        SUPPORTED_AI_PACKAGES.any { packageName.contains(it, ignoreCase = true) }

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

    fun getPreviewSheetMarkerViewIds(packageName: String): List<String> {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) return emptyList()
        return listOf(
            "$pkg:id/open_in_new_tab",
            "$pkg:id/ephemeral_tab_control_bar"
        )
    }

    private fun getBrowserViewIds(pkg: String): ArrayList<String> {
        val lowerPkg = pkg.lowercase()
        if (lowerPkg.contains("com.android.chrome") ||
            lowerPkg.contains("com.chrome.") ||
            lowerPkg.contains("org.chromium.chrome")
        ) {
            return arrayListOf("$pkg:id/url_bar", "$pkg:id/title_bar")
        }

        val matched = BROWSER_VIEW_ID_RULES.firstOrNull { (key, _) -> lowerPkg.contains(key) }
        return if (matched != null) ArrayList(matched.second) else arrayListOf()
    }
}
