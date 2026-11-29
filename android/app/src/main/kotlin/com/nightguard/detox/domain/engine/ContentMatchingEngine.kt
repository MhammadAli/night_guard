package com.nightguard.detox.domain.engine

import com.nightguard.detox.domain.model.BlockCategory
import com.nightguard.detox.domain.model.ContentMatchResult
import com.nightguard.detox.domain.repository.BlockedDomainRepository
import com.nightguard.detox.domain.repository.DetoxSettingsRepository
import java.util.Locale
import java.util.concurrent.CopyOnWriteArraySet

/**
 * 4-Layer Content & Domain Matching Engine.
 * Pure Kotlin/JVM implementation with zero Android framework dependencies.
 */
object ContentMatchingEngine {

    private data class CompiledKeywordPatterns(
        val wordBoundary: List<Regex>,
        val sanitized: List<Regex>
    )

    private data class CustomRuleSnapshot(
        val blockedWords: Set<String>,
        val blockedPhrases: Set<String>,
        val whitelistedWords: Set<String>,
        val whitelistedPhrases: Set<String>
    )

    private data class CompiledCustomRules(
        val snapshot: CustomRuleSnapshot,
        val blockedWordRegexes: List<Regex>,
        val blockedPhraseRegexes: List<Regex>,
        val whitelistedWordRegexes: List<Regex>,
        val whitelistedPhraseRegexes: List<Regex>
    )

    private val defaultAdultPatterns: CompiledKeywordPatterns =
        compilePatterns(DomainBlocklistCatalog.DEFAULT_RESTRICTED_KEYWORDS)

    @Volatile
    private var customKeywordPatterns: CompiledKeywordPatterns = CompiledKeywordPatterns(emptyList(), emptyList())

    @Volatile
    private var cachedCustomRules: CompiledCustomRules? = null

    @Volatile
    var blockedDomainRepository: BlockedDomainRepository? = null

    val customSafeDomains = CopyOnWriteArraySet<String>()
    val customUserWhitelist = CopyOnWriteArraySet<String>()
    val customUserWhitelistWithoutExtension = CopyOnWriteArraySet<String>()
    val customUserBlockedWebsites = CopyOnWriteArraySet<String>()
    val customUserBlockedKeywords = CopyOnWriteArraySet<String>()
    val customUserBlockedPhrases = CopyOnWriteArraySet<String>()
    val customUserWhitelistedKeywords = CopyOnWriteArraySet<String>()
    val customUserWhitelistedPhrases = CopyOnWriteArraySet<String>()

    @Volatile var overrideShoppingBlocking: Boolean? = null
    @Volatile var overrideDatingBlocking: Boolean? = null
    @Volatile var overrideGamingBlocking: Boolean? = null
    @Volatile var overrideAiBlocking: Boolean? = null
    @Volatile var overrideAdultBlocking: Boolean? = null
    @Volatile var overrideDrugsBlocking: Boolean? = null
    @Volatile var overrideGamblingBlocking: Boolean? = null
    @Volatile var overrideWhiteSpaceAllow: Boolean? = null

    init {
        recompileKeywords()
    }

    fun recompileKeywords() {
        customKeywordPatterns = compilePatterns(customUserBlockedKeywords)
        cachedCustomRules = null
    }

    fun findBannedDomainCategory(rawDomain: String): BlockCategory? {
        val repo = blockedDomainRepository ?: return null
        val normalized = UrlNormalizerEngine.normalizeWebsiteDomain(rawDomain) ?: return null
        val candidates = UrlNormalizerEngine.extractCandidateStrippedHierarchy(normalized)
        if (candidates.isEmpty()) return null
        val mask = repo.findMatchingCategoryMask(candidates, BlockCategory.ALL_MASK)
        return BlockCategory.firstMatching(mask)
    }

    fun isBuiltInRestrictedKeyword(rawInput: String): Boolean {
        val entry = KeywordRuleNormalizer.normalizeInput(rawInput) ?: return false
        val rawLower = rawInput.trim().lowercase(Locale.ROOT)
        return DomainBlocklistCatalog.DEFAULT_RESTRICTED_KEYWORDS.any { builtin ->
            val bEntry = KeywordRuleNormalizer.normalizeInput(builtin) ?: return@any false
            bEntry.value == entry.value || builtin.equals(rawLower, ignoreCase = true)
        }
    }

    private fun getOrCompileCustomRules(settings: DetoxSettingsRepository?): CompiledCustomRules {
        val blockedWords = HashSet<String>(customUserBlockedKeywords).apply {
            settings?.customBlockedKeywords?.let { addAll(it) }
        }
        val blockedPhrases = HashSet<String>(customUserBlockedPhrases).apply {
            settings?.customBlockedPhrases?.let { addAll(it) }
        }
        val whitelistedWords = HashSet<String>(customUserWhitelistedKeywords).apply {
            settings?.userWhitelistedKeywords?.let { addAll(it) }
        }
        val whitelistedPhrases = HashSet<String>(customUserWhitelistedPhrases).apply {
            settings?.userWhitelistedPhrases?.let { addAll(it) }
        }

        val snapshot = CustomRuleSnapshot(
            blockedWords = blockedWords,
            blockedPhrases = blockedPhrases,
            whitelistedWords = whitelistedWords,
            whitelistedPhrases = whitelistedPhrases
        )
        cachedCustomRules?.let { if (it.snapshot == snapshot) return it }

        val compiled = CompiledCustomRules(
            snapshot = snapshot,
            blockedWordRegexes = KeywordRuleNormalizer.buildExactWordRegex(blockedWords),
            blockedPhraseRegexes = KeywordRuleNormalizer.buildPhraseRegex(blockedPhrases),
            whitelistedWordRegexes = KeywordRuleNormalizer.buildExactWordRegex(whitelistedWords),
            whitelistedPhraseRegexes = KeywordRuleNormalizer.buildPhraseRegex(whitelistedPhrases)
        )
        cachedCustomRules = compiled
        return compiled
    }

    private fun compilePatterns(keywords: Collection<String>): CompiledKeywordPatterns {
        val cleanKeywords = keywords
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .distinct()

        if (cleanKeywords.isEmpty()) {
            return CompiledKeywordPatterns(emptyList(), emptyList())
        }

        val boundaryRegexes = mutableListOf<Regex>()
        cleanKeywords.chunked(100).forEach { chunk ->
            val alternation = chunk.joinToString("|") { Regex.escape(it) }
            boundaryRegexes.add(Regex("\\b($alternation)\\b", RegexOption.IGNORE_CASE))
        }

        val sanitizedKeywords = cleanKeywords
            .map { UrlNormalizerEngine.stripNonAlphanumeric(it) }
            .filter { it.isNotEmpty() }
            .distinct()
        val sanitizedRegexes = mutableListOf<Regex>()
        sanitizedKeywords.chunked(100).forEach { chunk ->
            val alternation = chunk.joinToString("|") { Regex.escape(it) }
            sanitizedRegexes.add(Regex("($alternation)", RegexOption.IGNORE_CASE))
        }
        return CompiledKeywordPatterns(boundaryRegexes, sanitizedRegexes)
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
        activeCategoryMask: Long,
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

        val repo = blockedDomainRepository
        if (repo != null && activeCategoryMask != 0L) {
            val candidates = UrlNormalizerEngine.extractCandidateStrippedHierarchy(domain)
            if (candidates.isNotEmpty()) {
                val matchedMask = repo.findMatchingCategoryMask(candidates, activeCategoryMask)
                val matchedCategory = BlockCategory.firstMatching(matchedMask and activeCategoryMask)
                if (matchedCategory != null) {
                    return ContentMatchResult(
                        shouldBlock = true,
                        title = matchedCategory.blockTitle,
                        message = matchedCategory.formatMessage(domain),
                        category = matchedCategory.categoryCode,
                        matchedTerm = domain
                    )
                }
            }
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
        val isAdultEnabled = overrideAdultBlocking ?: (settings?.isAdultBlockingEnabled ?: true)
        val isDrugsEnabled = overrideDrugsBlocking ?: (settings?.isDrugsBlockingEnabled ?: true)
        val isGamblingEnabled = overrideGamblingBlocking ?: (settings?.isGamblingBlockingEnabled ?: true)
        val isWhiteSpaceAllow = overrideWhiteSpaceAllow ?: (settings?.isWhiteSpaceAllow ?: true)

        val activeCategoryMask = BlockCategory.buildMask(
            adultEnabled = isAdultEnabled,
            drugsEnabled = isDrugsEnabled,
            gamblingEnabled = isGamblingEnabled
        )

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

        // Layer 2: Category & SQLite domain blocklist matching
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
                activeCategoryMask = activeCategoryMask,
                userBlockedList = userBlockedList
            )?.let { return it }
        }

        // Layer 3: Regex & keyword/phrase token engine
        val customRules = getOrCompileCustomRules(settings)
        val phraseText = KeywordRuleNormalizer.stripWhitespaceForPhraseMatch(decodedText)
        val isKeywordWhitelisted =
            customRules.whitelistedWordRegexes.any { it.containsMatchIn(decodedText) } ||
                customRules.whitelistedPhraseRegexes.any { it.containsMatchIn(phraseText) }

        if (!isKeywordWhitelisted) {
            val sanitizedText = sanitizeTextForMatching(decodedText, isWhiteSpaceAllow)
            if (isAdultEnabled) {
                matchAgainstPatternSet(
                    patterns = defaultAdultPatterns,
                    decodedText = decodedText,
                    sanitizedText = sanitizedText,
                    candidateDomains = candidateDomains,
                    isWhiteSpaceAllow = isWhiteSpaceAllow
                )?.let { return it }
            }

            if (customRules.blockedWordRegexes.isNotEmpty()) {
                findKeywordMatch(decodedText, customRules.blockedWordRegexes)?.let { return it }
                for (candidate in candidateDomains) {
                    findKeywordMatch(candidate, customRules.blockedWordRegexes)?.let { return it }
                }
            }

            if (customRules.blockedPhraseRegexes.isNotEmpty()) {
                findKeywordMatch(phraseText, customRules.blockedPhraseRegexes)?.let { return it }
            }
        }

        return ContentMatchResult(shouldBlock = false)
    }

    private fun matchAgainstPatternSet(
        patterns: CompiledKeywordPatterns,
        decodedText: String,
        sanitizedText: String,
        candidateDomains: Set<String>,
        isWhiteSpaceAllow: Boolean
    ): ContentMatchResult? {
        findKeywordMatch(decodedText, patterns.wordBoundary)?.let { return it }

        if (!isWhiteSpaceAllow) {
            findKeywordMatch(sanitizedText, patterns.sanitized)?.let { return it }
        }

        for (candidate in candidateDomains) {
            findKeywordMatch(candidate, patterns.wordBoundary)?.let { return it }
        }

        return null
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
        blockedDomainRepository = null
        customSafeDomains.clear()
        customUserWhitelist.clear()
        customUserWhitelistWithoutExtension.clear()
        customUserBlockedWebsites.clear()
        customUserBlockedKeywords.clear()
        customUserBlockedPhrases.clear()
        customUserWhitelistedKeywords.clear()
        customUserWhitelistedPhrases.clear()
        overrideShoppingBlocking = null
        overrideDatingBlocking = null
        overrideGamingBlocking = null
        overrideAiBlocking = null
        overrideAdultBlocking = null
        overrideDrugsBlocking = null
        overrideGamblingBlocking = null
        overrideWhiteSpaceAllow = null
        recompileKeywords()
    }
}
