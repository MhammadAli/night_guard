package com.nightguard.detox

import java.net.URL
import java.util.Locale

/**
 * Pure Kotlin SafeSearch Normalization & URL Rewriter Engine.
 *
 * Responsibilities:
 * 1. Sanitizes raw browser address bar input into canonical URL format.
 * 2. Identifies 5 major search engines: Google, DuckDuckGo, Bing, Yahoo, and Yandex.
 * 3. Rewrites non-safe search queries into their strictly enforced SafeSearch equivalents.
 * 4. Verifies whether an incoming URL already has strict SafeSearch flags enforced.
 */
object SafeSearchEngine {

    /**
     * Cleans raw address bar text and delegates to search engine rewriter.
     * Returns the transformed SafeSearch URL, or empty string if not a search query.
     */
    fun preparedSafeSearchUrl(rawUrl: String): String {
        val validRawUrl = crateValidRawUrl(rawUrl)
        if (validRawUrl.isEmpty()) return ""
        return getVaildRawUrlToSafeSeachUrl(validRawUrl)
    }

    private val PRESERVED_SUBDOMAIN_PREFIXES = listOf(
        "www.", "search.", "safe.", "images.", "video.", "videos.", "m.", "translate.", "r."
    )

    /**
     * Strips leading protocol, spaces, and ensures well-formed URL structure.
     * E.g. "google.com/search?q=test" -> "https://www.google.com/search?q=test"
     *      "search.yahoo.com/search?p=test" -> "https://search.yahoo.com/search?p=test"
     */
    fun crateValidRawUrl(inputUrl: String): String {
        if (inputUrl.isBlank()) return ""

        var cleaned = inputUrl.trim().replace(" ", "")
        cleaned = cleaned.removePrefix("https://")
        cleaned = cleaned.removePrefix("http://")

        val hostPart = cleaned.substringBefore("/").substringBefore("?").lowercase(Locale.ENGLISH)
        val hasPreservedSubdomain = PRESERVED_SUBDOMAIN_PREFIXES.any { hostPart.startsWith(it) }

        val sb = StringBuilder()
        if (!cleaned.contains("://")) {
            sb.append("https://")
        }
        if (!hasPreservedSubdomain && !cleaned.contains("://www.")) {
            sb.append("www.")
        }
        sb.append(cleaned)

        val finalUrl = sb.toString()
        if (!UrlNormalizerEngine.isValidWebUrl(finalUrl)) {
            return ""
        }
        return finalUrl
    }

    private fun appendQueryParam(urlStr: String, param: String): String {
        if (urlStr.contains("&$param") || urlStr.contains("?$param")) {
            return urlStr
        }
        val separator = if (urlStr.contains("?")) "&" else "?"
        return "$urlStr$separator$param"
    }

    /**
     * Detects search engine domain and query path, appending engine-specific SafeSearch flags.
     *
     * Rules:
     * 1. Google (google.* /search,/images,/videos) -> Appends &safe=active
     * 2. DuckDuckGo (duckduckgo.com)                -> Subdomain safe.duckduckgo.com
     * 3. Bing (bing.com /search,/images,/videos)    -> Appends &adlt=strict
     * 4. Yahoo (yahoo.com /search)                  -> Appends &vm=r
     * 5. Yandex (yandex.* /search)                  -> Appends &family=yes
     * 6. Brave Search (search.brave.com)            -> Appends &safesearch=strict
     */
    fun getVaildRawUrlToSafeSeachUrl(formattedUrl: String): String {
        if (formattedUrl.isEmpty()) return ""

        return try {
            val url = URL(formattedUrl)
            val host = (url.host ?: "").lowercase(Locale.ENGLISH)
            val path = (url.path ?: "").lowercase(Locale.ENGLISH)
            val isSearchOrMediaPath = path.contains("search") || path.contains("images") || path.contains("videos")

            // 1. Google (e.g., google.com, google.co.uk, google.de, google.com.eg)
            if (host.contains("google") && isSearchOrMediaPath) {
                return appendQueryParam(formattedUrl, "safe=active")
            }

            // 2. DuckDuckGo (duckduckgo.com -> safe.duckduckgo.com)
            if (host.contains("duckduckgo.com")) {
                var ddgUrl = formattedUrl
                if (!ddgUrl.contains("safe.duckduckgo")) {
                    ddgUrl = ddgUrl.replace("www.duckduckgo.com", "safe.duckduckgo.com")
                    ddgUrl = ddgUrl.replace("://duckduckgo.com", "://safe.duckduckgo.com")
                }
                return ddgUrl.replace("://www.", "://")
            }

            // 3. Bing (bing.com/search -> append &adlt=strict)
            if (host.contains("bing.com") && isSearchOrMediaPath) {
                return appendQueryParam(formattedUrl, "adlt=strict")
            }

            // 4. Yahoo (yahoo.com/search or search.yahoo.com/search -> append &vm=r)
            if (host.contains("yahoo.com") && path.contains("search")) {
                val cleanedYahoo = formattedUrl.replace("://www.", "://")
                return appendQueryParam(cleanedYahoo, "vm=r")
            }

            // 5. Yandex (yandex.com/search -> append &family=yes)
            if (host.contains("yandex") && path.contains("search")) {
                return appendQueryParam(formattedUrl, "family=yes")
            }

            // 6. Brave Search (search.brave.com -> append &safesearch=strict)
            if (host.contains("search.brave.com") && (path.contains("search") || path.contains("images") || path.contains("videos"))) {
                return appendQueryParam(formattedUrl, "safesearch=strict")
            }

            ""
        } catch (e: Exception) {
            ""
        }
    }

    /**
     * Checks if a URL already complies with SafeSearch parameters.
     */
    fun isUrlIsSafeUrl(url: String): Boolean {
        return UrlNormalizerEngine.isUrlIsSafeUrl(url)
    }
}
