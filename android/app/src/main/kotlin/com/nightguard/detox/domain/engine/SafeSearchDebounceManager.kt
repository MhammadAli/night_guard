package com.nightguard.detox.domain.engine

import java.net.URL
import java.util.Locale

/**
 * Pure Kotlin SafeSearch Fingerprinting & Debounce Engine.
 */
object SafeSearchDebounceManager {

    const val DEBOUNCE_THRESHOLD_MS: Long = 5000L

    private val IGNORED_PARAMS = setOf(
        "safe", "adlt", "vm", "family", "sca_esv", "fbs",
        "sa", "ved", "biw", "bih", "dpr", "ei", "oq",
        "gs_lcrp", "source", "client"
    )

    private var lastSafeSearchRedirectKey: String = ""
    private var lastSafeSearchRedirectTime: Long = 0L

    @Synchronized
    fun shouldLoadSafeSearchRedirect(
        rawUrl: String,
        safeSearchUrl: String,
        packageName: String,
        currentTimeMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (safeSearchUrl.isBlank()) {
            return false
        }

        val key = safeSearchRedirectKey(rawUrl, safeSearchUrl, packageName)

        if (key == lastSafeSearchRedirectKey &&
            currentTimeMs - lastSafeSearchRedirectTime < DEBOUNCE_THRESHOLD_MS
        ) {
            lastSafeSearchRedirectTime = currentTimeMs
            return false
        }

        lastSafeSearchRedirectKey = key
        lastSafeSearchRedirectTime = currentTimeMs
        return true
    }

    fun safeSearchRedirectKey(rawUrl: String, safeUrl: String, packageName: String): String {
        val validUrl = SafeSearchEngine.crateValidRawUrl(rawUrl)
        val candidate = if (validUrl.isEmpty()) safeUrl else validUrl
        return "$packageName|${safeSearchUrlFingerprint(candidate)}"
    }

    fun safeSearchUrlFingerprint(urlStr: String): String {
        return try {
            val parsedUrl = URL(urlStr)
            val host = (parsedUrl.host ?: "").lowercase(Locale.ENGLISH).removePrefix("www.")
            val path = (parsedUrl.path ?: "").lowercase(Locale.ENGLISH)
            val query = parsedUrl.query ?: ""

            val queryParam: String? = when {
                host.contains("google") && path.contains("search") -> getQueryParameter(query, "q")
                host.contains("bing.com") && path.contains("search") -> getQueryParameter(query, "q")
                host.contains("duckduckgo.com") -> getQueryParameter(query, "q")
                host.contains("yahoo.com") && path.contains("search") -> getQueryParameter(query, "p")
                host.contains("yandex") && path.contains("search") -> getQueryParameter(query, "text")
                else -> null
            }

            if (!queryParam.isNullOrEmpty()) {
                "$host|$path|$queryParam"
            } else {
                "$host|$path|${stableSafeSearchQuery(query)}"
            }
        } catch (_: Exception) {
            urlStr.lowercase(Locale.ENGLISH)
        }
    }

    fun stableSafeSearchQuery(rawQuery: String): String {
        if (rawQuery.isBlank()) return ""

        val retained = ArrayList<String>()
        for (pair in rawQuery.split("&")) {
            val key = pair.substringBefore("=").lowercase(Locale.ENGLISH)
            if (key.isNotEmpty() && !IGNORED_PARAMS.contains(key)) {
                retained.add(pair)
            }
        }
        return retained.sorted().joinToString("&").lowercase(Locale.ENGLISH)
    }

    fun getQueryParameter(query: String, targetKey: String): String? {
        if (query.isBlank()) return null
        for (pair in query.split("&")) {
            val key = pair.substringBefore("=")
            if (key.equals(targetKey, ignoreCase = true)) {
                return pair.substringAfter("=")
            }
        }
        return null
    }

    @Synchronized
    fun resetDebounceState() {
        lastSafeSearchRedirectKey = ""
        lastSafeSearchRedirectTime = 0L
    }

    @Synchronized
    fun getLastRedirectKey(): String = lastSafeSearchRedirectKey

    @Synchronized
    fun getLastRedirectTime(): Long = lastSafeSearchRedirectTime
}
