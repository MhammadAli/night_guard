package com.nightguard.detox.domain.engine

import com.nightguard.detox.domain.model.ContentMatchResult
import com.nightguard.detox.domain.repository.DetoxSettingsRepository
import java.util.Locale
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 4-Layer Content & Domain Matching Engine.
 * Pure Kotlin/JVM implementation with zero Android framework dependencies.
 */
object ContentMatchingEngine {

    @Volatile
    private var precompiledWordBoundaryPatterns: List<Regex> = emptyList()

    @Volatile
    private var precompiledSanitizedPatterns: List<Regex> = emptyList()

    private val isInitialized = AtomicBoolean(false)

    val customSafeDomains = CopyOnWriteArraySet<String>()
    val customUserWhitelist = CopyOnWriteArraySet<String>()
    val customUserWhitelistWithoutExtension = CopyOnWriteArraySet<String>()
    val customUserBlockedWebsites = CopyOnWriteArraySet<String>()
    val customUserBlockedKeywords = CopyOnWriteArraySet<String>()

    @Volatile var overrideShoppingBlocking: Boolean? = null
    @Volatile var overrideDatingBlocking: Boolean? = null
    @Volatile var overrideGamingBlocking: Boolean? = null
    @Volatile var overrideAiBlocking: Boolean? = null
    @Volatile var overrideWhiteSpaceAllow: Boolean? = null

    init {
        recompileKeywords()
    }

    fun recompileKeywords() {
        val merged = LinkedHashSet<String>()
        merged.addAll(DomainBlocklistCatalog.DEFAULT_RESTRICTED_KEYWORDS)
        merged.addAll(customUserBlockedKeywords)

        val cleanKeywords = merged
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }

        val boundaryRegexes = mutableListOf<Regex>()
        val sanitizedRegexes = mutableListOf<Regex>()
        cleanKeywords.chunked(100).forEach { chunk ->
            val alternation = chunk.joinToString("|") { Regex.escape(it) }
            boundaryRegexes.add(Regex("\\b($alternation)\\b", RegexOption.IGNORE_CASE))
            sanitizedRegexes.add(Regex("($alternation)", RegexOption.IGNORE_CASE))
        }
        precompiledWordBoundaryPatterns = boundaryRegexes
        precompiledSanitizedPatterns = sanitizedRegexes
        isInitialized.set(true)
    }

    private fun isDomainWhitelisted(domain: String, settings: DetoxSettingsRepository?): Boolean {
        if (DomainBlocklistCatalog.DEFAULT_SYSTEM_SAFE_DOMAINS.contains(domain) ||
            customSafeDomains.contains(domain)
        ) {
            return true
        }

        val userWhitelist = (settings?.userWebsiteWhitelist ?: emptySet()) + customUserWhitelist
        if (matchesAnyInList(domain, userWhitelist)) {
            return true
        }

        val baseName = domain.substringBeforeLast(".")
        val userWhitelistNoExt =
            (settings?.userWhitelistWithoutExtension ?: emptySet()) + customUserWhitelistWithoutExtension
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
        if (isShoppingEnabled && matchesAnyInList(domain, DomainBlocklistCatalog.SHOPPING_DOMAINS)) {
            return ContentMatchResult(
                shouldBlock = true,
                title = "Shopping Blocked",
                message = "Online shopping is currently restricted.",
                category = "SHOPPING",
                matchedTerm = domain
            )
        }

        if (isDatingEnabled && matchesAnyInList(domain, DomainBlocklistCatalog.DATING_DOMAINS)) {
            return ContentMatchResult(
                shouldBlock = true,
                title = "Dating Site Blocked",
                message = "Dating sites are currently restricted.",
                category = "DATING",
                matchedTerm = domain
            )
        }

        if (isGamingEnabled && matchesAnyInList(domain, DomainBlocklistCatalog.GAMING_DOMAINS)) {
            return ContentMatchResult(
                shouldBlock = true,
                title = "Gaming Blocked",
                message = "Gaming platforms are currently restricted.",
                category = "GAMING",
                matchedTerm = domain
            )
        }

        if (isAiEnabled && matchesAnyInList(domain, DomainBlocklistCatalog.AI_TOOL_DOMAINS)) {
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

    fun evaluateContent(
        rawContent: String,
        packageName: String,
        settings: DetoxSettingsRepository? = null
    ): ContentMatchResult {
        if (rawContent.isBlank()) {
            return ContentMatchResult(shouldBlock = false)
        }

        val decodedText = UrlNormalizerEngine.decodeUrl(rawContent)
        val normalizedDomain = UrlNormalizerEngine.normalizeWebsiteDomain(decodedText)

        val isShoppingEnabled = overrideShoppingBlocking ?: (settings?.isShoppingBlockingEnabled ?: false)
        val isDatingEnabled = overrideDatingBlocking ?: (settings?.isDatingBlockingEnabled ?: false)
        val isGamingEnabled = overrideGamingBlocking ?: (settings?.isGamingBlockingEnabled ?: false)
        val isAiEnabled = overrideAiBlocking ?: (settings?.isAiAppBlockingEnabled ?: false)
        val isWhiteSpaceAllow = overrideWhiteSpaceAllow ?: (settings?.isWhiteSpaceAllow ?: true)

        val isSearchWithPayload = normalizedDomain != null &&
            UrlNormalizerEngine.isSearchEngineHost(normalizedDomain) &&
            UrlNormalizerEngine.hasSearchOrViewerPayload(decodedText)

        // Layer 1: Whitelist verification
        if (!isSearchWithPayload && normalizedDomain != null) {
            if (isDomainWhitelisted(normalizedDomain, settings) ||
                UrlNormalizerEngine.isUrlIsSafeUrl(decodedText)
            ) {
                return ContentMatchResult(shouldBlock = false)
            }
        }

        // Layer 2: Category & million-domain blocklist matching
        val candidateDomains = LinkedHashSet<String>()
        if (normalizedDomain != null && !UrlNormalizerEngine.isSearchEngineHost(normalizedDomain)) {
            candidateDomains.add(normalizedDomain)
        }
        for (embedded in UrlNormalizerEngine.extractEmbeddedDomains(decodedText)) {
            if (!isDomainWhitelisted(embedded, settings)) {
                candidateDomains.add(embedded)
            }
        }

        val userBlockedList = (settings?.customUserBlockedWebsites ?: emptySet()) + customUserBlockedWebsites
        for (candidate in candidateDomains) {
            checkDomainBlocklists(
                domain = candidate,
                isShoppingEnabled = isShoppingEnabled,
                isDatingEnabled = isDatingEnabled,
                isGamingEnabled = isGamingEnabled,
                isAiEnabled = isAiEnabled,
                userBlockedList = userBlockedList
            )?.let { return it }
        }

        // Layer 3: Regex & keyword token engine
        val sanitizedText = sanitizeTextForMatching(decodedText, isWhiteSpaceAllow)
        findKeywordMatch(decodedText, precompiledWordBoundaryPatterns)?.let { return it }

        if (!isWhiteSpaceAllow) {
            findKeywordMatch(sanitizedText, precompiledSanitizedPatterns)?.let { return it }
        }

        for (candidate in candidateDomains) {
            findKeywordMatch(candidate, precompiledSanitizedPatterns)?.let { return it }
        }

        return ContentMatchResult(shouldBlock = false)
    }

    private fun findKeywordMatch(text: String, patterns: List<Regex>): ContentMatchResult? {
        for (pattern in patterns) {
            val match = pattern.find(text) ?: continue
            val matchedWord = match.value
            return ContentMatchResult(
                shouldBlock = true,
                title = "Inappropriate Content Blocked",
                message = "Blocked due to restricted keyword: $matchedWord",
                category = "ADULT_KEYWORD",
                matchedTerm = matchedWord
            )
        }
        return null
    }

    fun matchesAnyInList(domain: String, list: Collection<String>): Boolean {
        for (blockedSite in list) {
            val cleanBlocked = UrlNormalizerEngine.normalizeWebsiteDomain(blockedSite)
                ?: blockedSite.trim().lowercase(Locale.ENGLISH)
            if (cleanBlocked.isEmpty()) continue
            if (domain.equals(cleanBlocked, ignoreCase = true) || domain.endsWith(".$cleanBlocked")) {
                return true
            }
        }
        return false
    }

    fun sanitizeTextForMatching(text: String, isWhiteSpaceAllow: Boolean): String {
        val lowered = text.lowercase(Locale.ROOT)
        return if (isWhiteSpaceAllow) lowered else UrlNormalizerEngine.stripNonAlphanumeric(lowered)
    }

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
