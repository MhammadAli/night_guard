package com.example.night_guard2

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

    /**
     * Strips leading protocol, spaces, and ensures well-formed URL structure.
     * E.g. "google.com/search?q=test" -> "https://www.google.com/search?q=test"
     */
    fun crateValidRawUrl(inputUrl: String): String {
        if (inputUrl.isBlank()) return ""

        var cleaned = inputUrl.trim().replace(" ", "")
        cleaned = cleaned.removePrefix("https://")
        cleaned = cleaned.removePrefix("http://")

        val sb = StringBuilder()
        if (!cleaned.contains("://")) {
            sb.append("https://")
        }
        if (!cleaned.startsWith("www.") && !cleaned.contains("://www.")) {
            sb.append("www.")
        }
        sb.append(cleaned)

        val finalUrl = sb.toString()
        if (!UrlNormalizerEngine.isValidWebUrl(finalUrl)) {
            return ""
        }
        return finalUrl
    }

    /**
     * Detects search engine domain and query path, appending engine-specific SafeSearch flags.
     *
     * Rules:
     * 1. Google (google.com/search)      -> Appends &safe=active
     * 2. DuckDuckGo (duckduckgo.com)     -> Subdomain safe.duckduckgo.com
     * 3. Bing (bing.com/search)          -> Appends &adlt=strict
     * 4. Yahoo (yahoo.com/search)        -> Appends &vm=r
     * 5. Yandex (yandex.com/search)      -> Appends &family=yes
     */
    fun getVaildRawUrlToSafeSeachUrl(formattedUrl: String): String {
        if (formattedUrl.isEmpty()) return ""

        return try {
            val url = URL(formattedUrl)
            val host = (url.host ?: "").lowercase(Locale.ENGLISH)
            val path = (url.path ?: "").lowercase(Locale.ENGLISH)
            val sb = StringBuilder()

            // 1. Google (e.g., google.com, google.co.uk, google.de, google.com.eg)
            if (host.contains("google") && path.contains("search")) {
                sb.append(formattedUrl)
                if (!formattedUrl.contains("&safe=active") && !formattedUrl.contains("?safe=active")) {
                    if (formattedUrl.contains("?")) {
                        sb.append("&safe=active")
                    } else {
                        sb.append("?safe=active")
                    }
                }
                return sb.toString()
            }

            // 2. DuckDuckGo (duckduckgo.com -> safe.duckduckgo.com)
            if (host.contains("duckduckgo.com")) {
                var ddgUrl = formattedUrl
                if (!ddgUrl.contains("safe.duckduckgo")) {
                    ddgUrl = ddgUrl.replace("www.duckduckgo.com", "safe.duckduckgo.com")
                    ddgUrl = ddgUrl.replace("://duckduckgo.com", "://safe.duckduckgo.com")
                }
                sb.append(ddgUrl.replace("www.", ""))
                return sb.toString()
            }

            // 3. Bing (bing.com/search -> append &adlt=strict)
            if (host.contains("bing.com") && path.contains("search")) {
                sb.append(formattedUrl)
                if (!formattedUrl.contains("&adlt=strict") && !formattedUrl.contains("?adlt=strict")) {
                    if (formattedUrl.contains("?")) {
                        sb.append("&adlt=strict")
                    } else {
                        sb.append("?adlt=strict")
                    }
                }
                return sb.toString()
            }

            // 4. Yahoo (yahoo.com/search -> append &vm=r)
            if (host.contains("yahoo.com") && path.contains("search")) {
                val cleanedYahoo = formattedUrl.replace("www.", "")
                sb.append(cleanedYahoo)
                if (!cleanedYahoo.contains("&vm=r") && !cleanedYahoo.contains("?vm=r")) {
                    if (cleanedYahoo.contains("?")) {
                        sb.append("&vm=r")
                    } else {
                        sb.append("?vm=r")
                    }
                }
                return sb.toString()
            }

            // 5. Yandex (yandex.com/search -> append &family=yes)
            if (host.contains("yandex") && path.contains("search")) {
                sb.append(formattedUrl)
                if (!formattedUrl.contains("&family=yes") && !formattedUrl.contains("?family=yes")) {
                    if (formattedUrl.contains("?")) {
                        sb.append("&family=yes")
                    } else {
                        sb.append("?family=yes")
                    }
                }
                return sb.toString()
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
        val lower = url.lowercase(Locale.ENGLISH)

        // Google: contains "google" + "search" + ("&safe=active" OR "?safe=active")
        if (lower.contains("google") && lower.contains("search") &&
            (lower.contains("&safe=active") || lower.contains("?safe=active"))) {
            return true
        }

        // DuckDuckGo: uses safe.duckduckgo.com subdomain
        if (lower.contains("safe.duckduckgo.com")) {
            return true
        }

        // Bing: contains "bing.com" + "search" + ("&adlt=strict" OR "?adlt=strict")
        if (lower.contains("bing.com") && lower.contains("search") &&
            (lower.contains("&adlt=strict") || lower.contains("?adlt=strict"))) {
            return true
        }

        // Yahoo: contains "yahoo.com" + "search" + ("&vm=r" OR "?vm=r")
        if (lower.contains("yahoo.com") && lower.contains("search") &&
            (lower.contains("&vm=r") || lower.contains("?vm=r"))) {
            return true
        }

        // Yandex: contains "yandex" + "search" + ("&family=yes" OR "?family=yes")
        if (lower.contains("yandex") && lower.contains("search") &&
            (lower.contains("&family=yes") || lower.contains("?family=yes"))) {
            return true
        }

        return false
    }
}
