package com.example.night_guard2

import java.net.URL
import java.util.Locale

/**
 * Pure Kotlin SafeSearch Fingerprinting & Debounce Engine.
 *
 * Responsibilities:
 * 1. Generates invariant fingerprints for search engine URLs by extracting the core search query
 *    or filtering volatile tracking parameters (e.g. ved, biw, bih, gs_lcrp, sca_esv).
 * 2. Manages 5000ms debounce state per package + URL fingerprint to eliminate redirect loops
 *    in browser accessibility events.
 */
object SafeSearchDebounceManager {

    const val DEBOUNCE_THRESHOLD_MS: Long = 5000L

    // Ephemeral tracking and safe-search flags stripped during stable query generation
    private val IGNORED_PARAMS = setOf(
        "safe", "adlt", "vm", "family", "sca_esv", "fbs",
        "sa", "ved", "biw", "bih", "dpr", "ei", "oq",
        "gs_lcrp", "source", "client"
    )

    private var lastSafeSearchRedirectKey: String = ""
    private var lastSafeSearchRedirectTime: Long = 0L

    /**
     * Determines whether a SafeSearch redirect should proceed.
     * Prevents infinite reload loops by enforcing a 5000ms debounce window for identical fingerprints.
     */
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

        if (key == lastSafeSearchRedirectKey) {
            if (currentTimeMs - lastSafeSearchRedirectTime < DEBOUNCE_THRESHOLD_MS) {
                lastSafeSearchRedirectTime = currentTimeMs
                return false
            }
        }

        lastSafeSearchRedirectKey = key
        lastSafeSearchRedirectTime = currentTimeMs
        return true
    }

    /**
     * Generates a composite key: "$packageName|${safeSearchUrlFingerprint(candidate)}"
     */
    fun safeSearchRedirectKey(rawUrl: String, safeUrl: String, packageName: String): String {
        val validUrl = SafeSearchEngine.crateValidRawUrl(rawUrl)
        val candidate = if (validUrl.isEmpty()) safeUrl else validUrl
        return "$packageName|${safeSearchUrlFingerprint(candidate)}"
    }

    /**
     * Generates an invariant fingerprint for a search engine URL.
     * Extracts query parameter ('q', 'p', 'text') based on host, or falls back to stable query normalization.
     */
    fun safeSearchUrlFingerprint(urlStr: String): String {
        return try {
            val parsedUrl = URL(urlStr)
            val host = (parsedUrl.host ?: "").lowercase(Locale.ENGLISH).removePrefix("www.")
            val path = (parsedUrl.path ?: "").lowercase(Locale.ENGLISH)
            val query = parsedUrl.query ?: ""

            var queryParam: String? = null
            if (host.contains("google") && path.contains("search")) {
                queryParam = getQueryParameter(query, "q")
            } else if (host.contains("bing.com") && path.contains("search")) {
                queryParam = getQueryParameter(query, "q")
            } else if (host.contains("duckduckgo.com")) {
                queryParam = getQueryParameter(query, "q")
            } else if (host.contains("yahoo.com") && path.contains("search")) {
                queryParam = getQueryParameter(query, "p")
            } else if (host.contains("yandex") && path.contains("search")) {
                queryParam = getQueryParameter(query, "text")
            }

            if (!queryParam.isNullOrEmpty()) {
                "$host|$path|$queryParam"
            } else {
                "$host|$path|${stableSafeSearchQuery(query)}"
            }
        } catch (e: Exception) {
            urlStr.lowercase(Locale.ENGLISH)
        }
    }

    /**
     * Strips volatile tracking tokens and alphabetizes remaining parameters to ensure invariant output.
     */
    fun stableSafeSearchQuery(rawQuery: String): String {
        if (rawQuery.isBlank()) return ""

        val pairs = rawQuery.split("&")
        val retained = ArrayList<String>()

        for (pair in pairs) {
            val key = pair.substringBefore("=").lowercase(Locale.ENGLISH)
            if (key.isNotEmpty() && !IGNORED_PARAMS.contains(key)) {
                retained.add(pair)
            }
        }

        return retained.sorted().joinToString("&").lowercase(Locale.ENGLISH)
    }

    /**
     * Extracts parameter value for the specified key from a URL query string.
     */
    fun getQueryParameter(query: String, targetKey: String): String? {
        if (query.isBlank()) return null
        val pairs = query.split("&")
        for (pair in pairs) {
            val key = pair.substringBefore("=")
            if (key.equals(targetKey, ignoreCase = true)) {
                return pair.substringAfter("=")
            }
        }
        return null
    }

    /**
     * Resets internal debounce state (primarily used in unit testing).
     */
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
