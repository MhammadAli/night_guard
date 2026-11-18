package com.nightguard.detox

import android.content.Context
import java.util.Locale
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Result of evaluating raw screen/URL content against the 4-layer matching engine.
 */
data class ContentMatchResult(
    val shouldBlock: Boolean,
    val title: String = "",
    val message: String = "",
    val category: String = "",
    val matchedTerm: String = ""
)

/**
 * 4-Layer Content & Domain Matching Engine.
 *
 * Layers:
 * - LAYER 1: Whitelist Verification & SafeSearch Bypass (Bypass Engine)
 * - LAYER 2: Category-Based Blocklists (Shopping, Dating, Gaming, AI, Custom, Million-Domain Matcher)
 * - LAYER 3: Regex & Keyword Token Engine (Anti-Obfuscation with Pre-Compiled Batched Regexes)
 * - LAYER 4: Enforcement Metadata (Back action + Fullscreen Overlay Dialog)
 */
object ContentMatchingEngine {

    // ========================================================================
    // LAYER 1: SYSTEM SAFE DOMAINS (BUILT-IN WHITELIST)
    // ========================================================================
    private val DEFAULT_SYSTEM_SAFE_DOMAINS = hashSetOf(
        "google.com", "google.co", "google.org",
        "duckduckgo.com", "bing.com", "yahoo.com", "yandex.com", "yandex.ru",
        "wikipedia.org", "wikimedia.org", "wiktionary.org",
        "github.com", "github.io", "gitlab.com", "bitbucket.org",
        "stackoverflow.com", "stackexchange.com",
        "android.com", "flutter.dev", "dart.dev", "kotlinlang.org",
        "microsoft.com", "apple.com", "support.google.com",
        "nightguard.app"
    )

    // ========================================================================
    // LAYER 2: BUILT-IN CATEGORY BLOCKLISTS
    // ========================================================================
    private val SHOPPING_DOMAINS = hashSetOf(
        "amazon.com", "amazon.co.uk", "amazon.de", "amazon.fr", "amazon.eg", "amazon.sa",
        "ebay.com", "ebay.co.uk", "aliexpress.com", "alibaba.com", "walmart.com",
        "target.com", "shein.com", "temu.com", "etsy.com", "bestbuy.com",
        "shopify.com", "wish.com", "flipkart.com", "taobao.com", "jd.com",
        "newegg.com", "wayfair.com", "asos.com", "rakuten.com"
    )

    private val DATING_DOMAINS = hashSetOf(
        "tinder.com", "bumble.com", "badoo.com", "hinge.co", "match.com",
        "okcupid.com", "pof.com", "ashleymadison.com", "adultfriendfinder.com",
        "zoosk.com", "grindr.com", "eharmony.com", "feeld.co", "pure.app",
        "happn.com", "seeking.com", "elitesingles.com"
    )

    private val GAMING_DOMAINS = hashSetOf(
        "roblox.com", "steampowered.com", "steamcommunity.com", "epicgames.com",
        "twitch.tv", "ea.com", "ubisoft.com", "blizzard.com", "battle.net",
        "riotgames.com", "leagueoflegends.com", "ign.com", "crazygames.com",
        "poki.com", "minecraft.net", "playstation.com", "xbox.com", "nintendo.com"
    )

    private val AI_TOOL_DOMAINS = hashSetOf(
        "chatgpt.com", "chat.openai.com", "claude.ai", "perplexity.ai",
        "midjourney.com", "character.ai", "poe.com", "deepseek.com",
        "cohere.com", "mistral.ai", "huggingface.co", "civitai.com"
    )

    // ========================================================================
    // LAYER 3: BUILT-IN RESTRICTED KEYWORDS
    // ========================================================================
    private val DEFAULT_RESTRICTED_KEYWORDS = listOf(
        "porn", "xxx", "sex", "hentai", "nsfw", "nude", "naked",
        "erotic", "fetish", "webcam", "strip", "masturbat", "boobs",
        "escort", "incest", "playboy", "onlyfans", "xhamster", "redtube",
        "youporn", "brazzers", "chaturbate", "livejasmin", "cam4"
    )

    // Pre-compiled regex cache (Optimization #2)
    // Batched in chunks of 100 to avoid Java Pattern compilation stack overflow
    @Volatile
    private var precompiledWordBoundaryPatterns: List<Regex> = emptyList()

    @Volatile
    private var precompiledSanitizedPatterns: List<Regex> = emptyList()

    private val isInitialized = AtomicBoolean(false)

    // In-memory overrides (for tests and dynamic customization)
    val customSafeDomains = CopyOnWriteArraySet<String>()
    val customUserWhitelist = CopyOnWriteArraySet<String>()
    val customUserWhitelistWithoutExtension = CopyOnWriteArraySet<String>()
    val customUserBlockedWebsites = CopyOnWriteArraySet<String>()
    val customUserBlockedKeywords = CopyOnWriteArraySet<String>()

    // Global toggle overrides (fall back to DetoxPreferences when context is supplied)
    @Volatile var overrideShoppingBlocking: Boolean? = null
    @Volatile var overrideDatingBlocking: Boolean? = null
    @Volatile var overrideGamingBlocking: Boolean? = null
    @Volatile var overrideAiBlocking: Boolean? = null
    @Volatile var overrideWhiteSpaceAllow: Boolean? = null

    init {
        recompileKeywords()
    }

    /**
     * Pre-compiles all active keywords into optimized batched Regex objects.
     * Batches into groups of 100 keywords to stay well within JVM regex compiler bounds.
     */
    fun recompileKeywords() {
        val merged = LinkedHashSet<String>()
        merged.addAll(DEFAULT_RESTRICTED_KEYWORDS)
        merged.addAll(customUserBlockedKeywords)

        val cleanKeywords = merged.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }

        // Batch 1: Standard word boundary pattern \b(word1|word2)\b
        val boundaryRegexes = mutableListOf<Regex>()
        cleanKeywords.chunked(100).forEach { chunk ->
            val alternation = chunk.joinToString("|") { Regex.escape(it) }
            boundaryRegexes.add(Regex("\\b($alternation)\\b", RegexOption.IGNORE_CASE))
        }
        precompiledWordBoundaryPatterns = boundaryRegexes

        // Batch 2: Sanitized pattern for anti-spacing evasion
        val sanitizedRegexes = mutableListOf<Regex>()
        cleanKeywords.chunked(100).forEach { chunk ->
            val alternation = chunk.joinToString("|") { Regex.escape(it) }
            sanitizedRegexes.add(Regex("($alternation)", RegexOption.IGNORE_CASE))
        }
        precompiledSanitizedPatterns = sanitizedRegexes

        isInitialized.set(true)
    }

    private fun isDomainWhitelisted(domain: String, prefs: DetoxPreferences?): Boolean {
        if (DEFAULT_SYSTEM_SAFE_DOMAINS.contains(domain) || customSafeDomains.contains(domain)) {
            return true
        }

        val userWhitelist = (prefs?.userWebsiteWhitelist ?: emptySet()) + customUserWhitelist
        for (allowedSite in userWhitelist) {
            val cleanAllowed = UrlNormalizerEngine.normalizeWebsiteDomain(allowedSite)
                ?: allowedSite.trim().lowercase(Locale.ENGLISH)
            if (cleanAllowed.isNotEmpty() &&
                (domain.equals(cleanAllowed, ignoreCase = true) || domain.endsWith(".$cleanAllowed"))
            ) {
                return true
            }
        }

        val baseName = domain.substringBeforeLast(".")
        val userWhitelistNoExt = (prefs?.userWhitelistWithoutExtension ?: emptySet()) + customUserWhitelistWithoutExtension
        for (allowedBase in userWhitelistNoExt) {
            val cleanBase = allowedBase.trim().lowercase(Locale.ENGLISH)
            if (cleanBase.isNotEmpty() && baseName.equals(cleanBase, ignoreCase = true)) {
                return true
            }
        }

        return false
    }

    private fun checkDomainBlocklists(
        domain: String,
        isShoppingEnabled: Boolean,
        isDatingEnabled: Boolean,
        isGamingEnabled: Boolean,
        isAiEnabled: Boolean,
        userBlockedList: Set<String>
    ): ContentMatchResult? {
        if (isShoppingEnabled && matchesAnyInList(domain, SHOPPING_DOMAINS)) {
            return ContentMatchResult(
                shouldBlock = true,
                title = "Shopping Blocked",
                message = "Online shopping is currently restricted.",
                category = "SHOPPING",
                matchedTerm = domain
            )
        }

        if (isDatingEnabled && matchesAnyInList(domain, DATING_DOMAINS)) {
            return ContentMatchResult(
                shouldBlock = true,
                title = "Dating Site Blocked",
                message = "Dating sites are currently restricted.",
                category = "DATING",
                matchedTerm = domain
            )
        }

        if (isGamingEnabled && matchesAnyInList(domain, GAMING_DOMAINS)) {
            return ContentMatchResult(
                shouldBlock = true,
                title = "Gaming Blocked",
                message = "Gaming platforms are currently restricted.",
                category = "GAMING",
                matchedTerm = domain
            )
        }

        if (isAiEnabled && matchesAnyInList(domain, AI_TOOL_DOMAINS)) {
            return ContentMatchResult(
                shouldBlock = true,
                title = "AI App Blocked",
                message = "AI tool access is restricted.",
                category = "AI_TOOL",
                matchedTerm = domain
            )
        }

        if (userBlockedList.isNotEmpty() && matchesAnyInList(domain, userBlockedList)) {
            return ContentMatchResult(
                shouldBlock = true,
                title = "Website Blocked",
                message = "This website is on your personal blocklist.",
                category = "CUSTOM_WEBSITE",
                matchedTerm = domain
            )
        }

        if (NormalizedDomainFastMatcher.isReady() && NormalizedDomainFastMatcher.isBlocked(domain)) {
            return ContentMatchResult(
                shouldBlock = true,
                title = "Website Restricted",
                message = "Access to this website ($domain) is restricted by Night Guard.",
                category = "RESTRICTED_DOMAIN",
                matchedTerm = domain
            )
        }

        return null
    }

    /**
     * Evaluates raw content extracted from an address bar or on-screen text node.
     * Thread-safe; executed on Dispatchers.Default off the main UI thread.
     */
    fun evaluateContent(
        rawContent: String,
        packageName: String,
        context: Context? = null
    ): ContentMatchResult {
        if (rawContent.isBlank()) {
            return ContentMatchResult(shouldBlock = false)
        }

        // Step 1: URL Percent-Decoding
        val decodedText = UrlNormalizerEngine.decodeUrl(rawContent)

        // Step 2: Strict Website Domain Normalization
        val normalizedDomain = UrlNormalizerEngine.normalizeWebsiteDomain(decodedText)

        // Read active preference flags
        val prefs = context?.let { DetoxPreferences(it) }
        val isShoppingEnabled = overrideShoppingBlocking ?: (prefs?.isShoppingBlockingEnabled ?: false)
        val isDatingEnabled = overrideDatingBlocking ?: (prefs?.isDatingBlockingEnabled ?: false)
        val isGamingEnabled = overrideGamingBlocking ?: (prefs?.isGamingBlockingEnabled ?: false)
        val isAiEnabled = overrideAiBlocking ?: (prefs?.isAiAppBlockingEnabled ?: false)
        val isWhiteSpaceAllow = overrideWhiteSpaceAllow ?: (prefs?.isWhiteSpaceAllow ?: true)

        val isSearchWithPayload = normalizedDomain != null &&
            UrlNormalizerEngine.isSearchEngineHost(normalizedDomain) &&
            UrlNormalizerEngine.hasSearchOrViewerPayload(decodedText)

        // ====================================================================
        // LAYER 1: WHITELIST VERIFICATION (Bypass Engine)
        // ====================================================================
        // Note: Search engine URLs with queries/AMP/Turbo/redirect payloads must still
        // pass through Layer 2 (embedded domains) and Layer 3 (restricted keywords).
        if (!isSearchWithPayload && normalizedDomain != null) {
            if (isDomainWhitelisted(normalizedDomain, prefs)) {
                return ContentMatchResult(shouldBlock = false)
            }

            if (UrlNormalizerEngine.isUrlIsSafeUrl(decodedText)) {
                return ContentMatchResult(shouldBlock = false)
            }
        }

        // ====================================================================
        // LAYER 2: CATEGORY-BASED BLOCKLIST COMPARISON
        // ====================================================================
        val candidateDomains = LinkedHashSet<String>()
        if (normalizedDomain != null && !UrlNormalizerEngine.isSearchEngineHost(normalizedDomain)) {
            candidateDomains.add(normalizedDomain)
        }
        for (embedded in UrlNormalizerEngine.extractEmbeddedDomains(decodedText)) {
            if (!isDomainWhitelisted(embedded, prefs)) {
                candidateDomains.add(embedded)
            }
        }

        val userBlockedList = (prefs?.customUserBlockedWebsites ?: emptySet()) + customUserBlockedWebsites
        for (candidate in candidateDomains) {
            val blockMatch = checkDomainBlocklists(
                domain = candidate,
                isShoppingEnabled = isShoppingEnabled,
                isDatingEnabled = isDatingEnabled,
                isGamingEnabled = isGamingEnabled,
                isAiEnabled = isAiEnabled,
                userBlockedList = userBlockedList
            )
            if (blockMatch != null) {
                return blockMatch
            }
        }

        // ====================================================================
        // LAYER 3: REGEX & KEYWORD TOKEN ENGINE
        // ====================================================================
        // Clean special characters & anti-evasion spacing
        val sanitizedText = sanitizeTextForMatching(decodedText, isWhiteSpaceAllow)

        // 1. Check against pre-compiled boundary patterns (\bkeyword\b)
        for (pattern in precompiledWordBoundaryPatterns) {
            val match = pattern.find(decodedText)
            if (match != null) {
                val matchedWord = match.value
                return ContentMatchResult(
                    shouldBlock = true,
                    title = "Inappropriate Content Blocked",
                    message = "Blocked due to restricted keyword: $matchedWord",
                    category = "ADULT_KEYWORD",
                    matchedTerm = matchedWord
                )
            }
        }

        // 2. Anti-spacing evasion (e.g. user typed "p o r n" or "p.o.r.n" when isWhiteSpaceAllow = false)
        if (!isWhiteSpaceAllow) {
            for (pattern in precompiledSanitizedPatterns) {
                val match = pattern.find(sanitizedText)
                if (match != null) {
                    val matchedWord = match.value
                    return ContentMatchResult(
                        shouldBlock = true,
                        title = "Inappropriate Content Blocked",
                        message = "Blocked due to restricted keyword: $matchedWord",
                        category = "ADULT_KEYWORD",
                        matchedTerm = matchedWord
                    )
                }
            }
        }

        // 3. Also check if any candidate domain matches restricted keywords
        for (candidate in candidateDomains) {
            for (pattern in precompiledSanitizedPatterns) {
                val match = pattern.find(candidate)
                if (match != null) {
                    val matchedWord = match.value
                    return ContentMatchResult(
                        shouldBlock = true,
                        title = "Inappropriate Content Blocked",
                        message = "Blocked due to restricted keyword: $matchedWord",
                        category = "ADULT_KEYWORD",
                        matchedTerm = matchedWord
                    )
                }
            }
        }

        // ALLOW: No rules violated
        return ContentMatchResult(shouldBlock = false)
    }

    /**
     * Checks exact domain or subdomain match (e.g. sub.example.com matches example.com).
     */
    fun matchesAnyInList(domain: String, list: Collection<String>): Boolean {
        for (blockedSite in list) {
            val cleanBlocked = UrlNormalizerEngine.normalizeWebsiteDomain(blockedSite) ?: blockedSite.trim().lowercase(Locale.ENGLISH)
            if (cleanBlocked.isEmpty()) continue
            if (domain.equals(cleanBlocked, ignoreCase = true) || domain.endsWith(".$cleanBlocked")) {
                return true
            }
        }
        return false
    }

    /**
     * Sanitizes text to defeat evasion/spacing techniques.
     */
    fun sanitizeTextForMatching(text: String, isWhiteSpaceAllow: Boolean): String {
        var result = text.lowercase(Locale.ROOT)
        if (!isWhiteSpaceAllow) {
            // Strip all non-alphanumeric characters (including spaces, dots, underscores)
            result = result.replace(Regex("[^a-zA-Z0-9]"), "")
        }
        return result
    }

    /**
     * Resets all custom testing overrides.
     */
    fun resetOverrides() {
        customSafeDomains.clear()
        customUserWhitelist.clear()
        customUserWhitelistWithoutExtension.clear()
        customUserBlockedWebsites.clear()
        customUserBlockedKeywords.clear()
        overrideShoppingBlocking = null
        overrideDatingBlocking = null
        overrideGamingBlocking = null
        overrideAiBlocking = null
        overrideWhiteSpaceAllow = null
        recompileKeywords()
    }
}
