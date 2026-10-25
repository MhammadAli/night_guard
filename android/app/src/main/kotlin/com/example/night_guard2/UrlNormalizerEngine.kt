package com.example.night_guard2

import android.util.Patterns
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * High-performance URL and Domain Normalization Engine.
 *
 * Responsibilities:
 * 1. Safe percent-decoding of query strings and encoded characters.
 * 2. Strict domain extraction (strips protocol, credentials, path, query, hash, port, www).
 * 3. Dot-stripped alphanumeric domain extraction for ultra-fast million-entry blocklist lookups.
 * 4. SafeSearch parameter verification across major search engines (Google, Bing, Yahoo, Yandex, DuckDuckGo).
 * 5. Web URL format validation.
 */
object UrlNormalizerEngine {

    // Fallback regex pattern for URL validation when Android Patterns is unavailable (e.g. unit test JVM)
    private val FALLBACK_WEB_URL_REGEX = Regex(
        "^(https?://)?([a-zA-Z0-9]([a-zA-Z0-9-]*[a-zA-Z0-9])?\\.)+[a-zA-Z]{2,}(:\\d+)?(/.*)?$",
        RegexOption.IGNORE_CASE
    )

    /**
     * Step 1: URL Percent-Decoding
     * Safely decodes %20, %2F, and UTF-8 characters without throwing exceptions.
     */
    fun decodeUrl(rawInput: String): String {
        return try {
            URLDecoder.decode(rawInput, StandardCharsets.UTF_8.name())
        } catch (e: Exception) {
            rawInput
        }
    }

    /**
     * Step 2: Strict Website Domain Normalizer
     * Transforms raw inputs like:
     *   "https://www.Example.com:8080/path/to/page?query=1#fragment" -> "example.com"
     *   "http://sub.domain.co.uk/" -> "sub.domain.co.uk"
     * Returns null if the domain is empty or invalid.
     */
    fun normalizeWebsiteDomain(rawInput: CharSequence?): String? {
        if (rawInput == null) return null

        // 1. Trim whitespace
        var domain = rawInput.toString().trim()
        if (domain.isEmpty()) return null

        // 2. Convert to lowercase (English locale)
        domain = domain.lowercase(Locale.ENGLISH)

        // 3. Strip scheme prefixes ("http://" and "https://")
        if (domain.startsWith("http://")) {
            domain = domain.removePrefix("http://")
        }
        if (domain.startsWith("https://")) {
            domain = domain.removePrefix("https://")
        }

        // 4. Strip user info if present (e.g. "user:pass@example.com")
        if (domain.contains("@")) {
            domain = domain.substringAfterLast("@")
        }

        // 5. Strip path (everything starting from the first "/")
        if (domain.contains("/")) {
            domain = domain.substringBefore("/")
        }

        // 6. Strip query parameters (everything starting from "?")
        if (domain.contains("?")) {
            domain = domain.substringBefore("?")
        }

        // 7. Strip fragment/hash (everything starting from "#")
        if (domain.contains("#")) {
            domain = domain.substringBefore("#")
        }

        // 8. Strip port numbers if present (e.g., "example.com:8080" -> "example.com")
        if (domain.contains(":")) {
            domain = domain.substringBefore(":")
        }

        // 9. Strip "www." subdomain
        if (domain.startsWith("www.")) {
            domain = domain.removePrefix("www.")
        }

        return if (domain.isNotEmpty()) domain else null
    }

    /**
     * Step 2b: Alphanumeric Dot-Stripped Normalized Domain.
     * Transforms raw inputs like:
     *   "https://www.pornhub.com/video" -> "pornhubcom"
     *   "http://0q.tumblr.com/" -> "0qtumblrcom"
     *
     * This matches the exact format used in large pre-processed blocklists (e.g. normalized_domains.txt)
     * enabling sub-microsecond O(1) hash lookups without regex overhead.
     */
    fun normalizeDomainStripped(rawInput: CharSequence?): String? {
        val domain = normalizeWebsiteDomain(rawInput) ?: return null
        val stripped = domain.replace(Regex("[^a-zA-Z0-9]"), "")
        return if (stripped.isNotEmpty()) stripped else null
    }

    /**
     * Step 3: Validate if string is a legitimate web URL.
     * Uses android.util.Patterns.WEB_URL on Android, with a regex fallback on JVM unit tests.
     */
    fun isValidWebUrl(candidate: String?): Boolean {
        if (candidate.isNullOrBlank()) return false
        return try {
            Patterns.WEB_URL.matcher(candidate).matches()
        } catch (e: Throwable) {
            FALLBACK_WEB_URL_REGEX.matches(candidate)
        }
    }

    /**
     * Step 4: Search Engine SafeSearch Normalization & Bypass.
     * Detects when a search engine query is protected by strict SafeSearch enforcement.
     */
    fun isUrlIsSafeUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.ENGLISH)

        // Google: active SafeSearch flag
        if (lower.contains("google.") && lower.contains("search") &&
            (lower.contains("&safe=active") || lower.contains("?safe=active"))) {
            return true
        }

        // DuckDuckGo: official SafeSearch host
        if (lower.contains("safe.duckduckgo.com")) {
            return true
        }

        // Bing: strict adult filter flag
        if (lower.contains("bing.com") && lower.contains("search") && lower.contains("&adlt=strict")) {
            return true
        }

        // Yahoo: restricted safe search flag
        if (lower.contains("yahoo.com") && lower.contains("search") &&
            (lower.contains("&vm=r") || lower.contains("?vm=r"))) {
            return true
        }

        // Yandex: family safe search flag
        if (lower.contains("yandex.") && lower.contains("search") &&
            (lower.contains("&family=yes") || lower.contains("?family=yes"))) {
            return true
        }

        return false
    }
}
