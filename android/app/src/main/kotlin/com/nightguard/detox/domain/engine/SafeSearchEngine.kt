package com.nightguard.detox.domain.engine

import java.net.URL
import java.util.Locale

/**
 * Pure Kotlin SafeSearch Normalization & URL Rewriter Engine.
 */
object SafeSearchEngine {

    private val PRESERVED_SUBDOMAIN_PREFIXES = listOf(
        "www.", "search.", "safe.", "images.", "video.", "videos.", "m.", "translate.", "r."
    )

    fun preparedSafeSearchUrl(rawUrl: String): String {
        val validRawUrl = crateValidRawUrl(rawUrl)
        if (validRawUrl.isEmpty()) return ""
        return getVaildRawUrlToSafeSeachUrl(validRawUrl)
    }

    fun crateValidRawUrl(inputUrl: String): String {
        if (inputUrl.isBlank()) return ""

        var cleaned = inputUrl.trim().replace(" ", "")
        cleaned = cleaned.removePrefix("https://").removePrefix("http://")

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
        return if (UrlNormalizerEngine.isValidWebUrl(finalUrl)) finalUrl else ""
    }

    private fun appendQueryParam(urlStr: String, param: String): String {
        if (urlStr.contains("&$param") || urlStr.contains("?$param")) {
            return urlStr
        }
        val separator = if (urlStr.contains("?")) "&" else "?"
        return "$urlStr$separator$param"
    }

    fun getVaildRawUrlToSafeSeachUrl(formattedUrl: String): String {
        if (formattedUrl.isEmpty()) return ""

        return try {
            val url = URL(formattedUrl)
            val host = (url.host ?: "").lowercase(Locale.ENGLISH)
            val path = (url.path ?: "").lowercase(Locale.ENGLISH)
            val isSearchOrMediaPath = path.contains("search") || path.contains("images") || path.contains("videos")

            if (host.contains("google") && isSearchOrMediaPath) {
                return appendQueryParam(formattedUrl, "safe=active")
            }

            if (host.contains("duckduckgo.com")) {
                var ddgUrl = formattedUrl
                if (!ddgUrl.contains("safe.duckduckgo")) {
                    ddgUrl = ddgUrl.replace("www.duckduckgo.com", "safe.duckduckgo.com")
                    ddgUrl = ddgUrl.replace("://duckduckgo.com", "://safe.duckduckgo.com")
                }
                return ddgUrl.replace("://www.", "://")
            }

            if (host.contains("bing.com") && isSearchOrMediaPath) {
                return appendQueryParam(formattedUrl, "adlt=strict")
            }

            if (host.contains("yahoo.com") && path.contains("search")) {
                val cleanedYahoo = formattedUrl.replace("://www.", "://")
                return appendQueryParam(cleanedYahoo, "vm=r")
            }

            if (host.contains("yandex") && path.contains("search")) {
                return appendQueryParam(formattedUrl, "family=yes")
            }

            if (host.contains("search.brave.com") && isSearchOrMediaPath) {
                return appendQueryParam(formattedUrl, "safesearch=strict")
            }

            ""
        } catch (_: Exception) {
            ""
        }
    }

    fun isUrlIsSafeUrl(url: String): Boolean = UrlNormalizerEngine.isUrlIsSafeUrl(url)
}
