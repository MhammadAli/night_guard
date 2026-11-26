package com.nightguard.detox

import com.nightguard.detox.domain.engine.ContentMatchingEngine
import com.nightguard.detox.domain.model.BlockCategory
import com.nightguard.detox.domain.repository.BlockedDomainRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ContentMatchingEngineTest {

    @Before
    fun setUp() {
        ContentMatchingEngine.resetOverrides()
    }

    @After
    fun tearDown() {
        ContentMatchingEngine.resetOverrides()
    }

    // ========================================================================
    // LAYER 1: WHITELIST VERIFICATION TESTS
    // ========================================================================

    @Test
    fun testBlankContentAllowed() {
        val result = ContentMatchingEngine.evaluateContent("", "com.android.chrome")
        assertFalse(result.shouldBlock)
    }

    @Test
    fun testSafeSearchBypass() {
        val safeGoogle = "https://www.google.com/search?q=test&safe=active"
        val result = ContentMatchingEngine.evaluateContent(safeGoogle, "com.android.chrome")
        assertFalse("SafeSearch URL should not be blocked", result.shouldBlock)
    }

    @Test
    fun testSystemSafeDomainsBypass() {
        // Built-in system domains like wikipedia.org or github.com bypass even if query contains keywords
        val wikiUrl = "https://en.wikipedia.org/wiki/Reproductive_biology"
        val result = ContentMatchingEngine.evaluateContent(wikiUrl, "com.android.chrome")
        assertFalse("System safe domain should be allowed", result.shouldBlock)
    }

    @Test
    fun testUserCustomWhitelistBypass() {
        val targetUrl = "https://my-allowed-site.com/page"

        // Before whitelist: will pass if not in lists
        ContentMatchingEngine.customUserBlockedWebsites.add("my-allowed-site.com")
        var result = ContentMatchingEngine.evaluateContent(targetUrl, "com.android.chrome")
        assertTrue("Should be blocked when on blocklist", result.shouldBlock)

        // Add to User Whitelist -> must bypass blocklist!
        ContentMatchingEngine.customUserWhitelist.add("my-allowed-site.com")
        result = ContentMatchingEngine.evaluateContent(targetUrl, "com.android.chrome")
        assertFalse("User whitelisted domain must be allowed", result.shouldBlock)
    }

    @Test
    fun testUserExtensionlessWhitelist() {
        // User whitelists "github" (without .com or .io)
        ContentMatchingEngine.customUserWhitelistWithoutExtension.add("github")

        val githubUrl = "https://github.com/torvalds/linux"
        val result = ContentMatchingEngine.evaluateContent(githubUrl, "com.android.chrome")
        assertFalse("Extensionless whitelist must allow github.com", result.shouldBlock)
    }

    // ========================================================================
    // LAYER 2: CATEGORY BLOCKLIST TESTS
    // ========================================================================

    @Test
    fun testShoppingCategoryBlocking() {
        val amazonUrl = "https://www.amazon.com/dp/B08N5WRWNW"

        // Disabled by default
        ContentMatchingEngine.overrideShoppingBlocking = false
        var result = ContentMatchingEngine.evaluateContent(amazonUrl, "com.android.chrome")
        assertFalse("Shopping should be allowed when toggle is off", result.shouldBlock)

        // Enable Shopping
        ContentMatchingEngine.overrideShoppingBlocking = true
        result = ContentMatchingEngine.evaluateContent(amazonUrl, "com.android.chrome")
        assertTrue("Shopping should be blocked when toggle is on", result.shouldBlock)
        assertEquals("SHOPPING", result.category)
        assertEquals("Shopping Blocked", result.title)
    }

    @Test
    fun testDatingCategoryBlocking() {
        val tinderUrl = "https://tinder.com/app/recs"

        ContentMatchingEngine.overrideDatingBlocking = true
        val result = ContentMatchingEngine.evaluateContent(tinderUrl, "com.android.chrome")
        assertTrue("Dating should be blocked", result.shouldBlock)
        assertEquals("DATING", result.category)
        assertEquals("Dating Site Blocked", result.title)
    }

    @Test
    fun testGamingCategoryBlocking() {
        val steamUrl = "https://store.steampowered.com/app/730"

        ContentMatchingEngine.overrideGamingBlocking = true
        val result = ContentMatchingEngine.evaluateContent(steamUrl, "com.android.chrome")
        assertTrue("Gaming should be blocked", result.shouldBlock)
        assertEquals("GAMING", result.category)
        assertEquals("Gaming Blocked", result.title)
    }

    @Test
    fun testAiToolsCategoryBlocking() {
        val chatGptUrl = "https://chatgpt.com/c/123"

        ContentMatchingEngine.overrideAiBlocking = true
        val result = ContentMatchingEngine.evaluateContent(chatGptUrl, "com.android.chrome")
        assertTrue("AI App should be blocked", result.shouldBlock)
        assertEquals("AI_TOOL", result.category)
        assertEquals("AI App Blocked", result.title)
    }

    @Test
    fun testCustomUserBlockedWebsites() {
        val customUrl = "https://distracting-site.org/feed"
        ContentMatchingEngine.customUserBlockedWebsites.add("distracting-site.org")

        val result = ContentMatchingEngine.evaluateContent(customUrl, "com.android.chrome")
        assertTrue("Custom blocked website should be intercepted", result.shouldBlock)
        assertEquals("CUSTOM_WEBSITE", result.category)
        assertEquals("Website Blocked", result.title)
    }

    @Test
    fun testSubdomainHierarchyMatching() {
        ContentMatchingEngine.overrideShoppingBlocking = true
        // sub.deals.amazon.com should match amazon.com
        val subUrl = "https://sub.deals.amazon.com/product/123"
        val result = ContentMatchingEngine.evaluateContent(subUrl, "com.android.chrome")
        assertTrue("Subdomain must match parent domain in blocklist", result.shouldBlock)
    }

    // ========================================================================
    // LAYER 3: REGEX & KEYWORD TOKEN ENGINE TESTS
    // ========================================================================

    @Test
    fun testRestrictedKeywordMatching() {
        val badUrl = "https://random-forum.org/threads/adult-porn-collection"
        val result = ContentMatchingEngine.evaluateContent(badUrl, "com.android.chrome")
        assertTrue("URL with adult keyword must be blocked", result.shouldBlock)
        assertEquals("ADULT_KEYWORD", result.category)
    }

    @Test
    fun testFalsePositivePreventionWithWordBoundaries() {
        // Words like "assistant" or "classic" shouldn't trigger "ass"
        val benignUrl1 = "https://assistant.google.com/"
        val result1 = ContentMatchingEngine.evaluateContent(benignUrl1, "com.android.chrome")
        assertFalse("Word boundary must prevent matching 'ass' inside 'assistant'", result1.shouldBlock)

        val benignUrl2 = "https://classiccars.com/listing"
        val result2 = ContentMatchingEngine.evaluateContent(benignUrl2, "com.android.chrome")
        assertFalse("Word boundary must prevent false positives", result2.shouldBlock)
    }

    @Test
    fun testAmbiguousWordsAndBenignDomainsAreNotFalselyBlocked() {
        val benignUrls = listOf(
            "https://stripe.com/docs",
            "https://www.sussex.ac.uk/",
            "https://unisex.com/",
            "https://example.com/form?sex=male",
            "https://www.google.com/search?q=python+strip+whitespace&safe=active",
            "https://www.google.com/search?q=logitech+webcam&safe=active"
        )
        for (url in benignUrls) {
            val result = ContentMatchingEngine.evaluateContent(url, "com.android.chrome")
            assertFalse("Benign URL must not be falsely blocked: $url", result.shouldBlock)
        }

        val blockedUrls = listOf(
            "https://www.google.com/search?q=brazzers+videos&safe=active",
            "https://www.google.com/search?q=sex+video&safe=active",
            "https://brazzers-mirror.xyz/"
        )
        for (url in blockedUrls) {
            val result = ContentMatchingEngine.evaluateContent(url, "com.android.chrome")
            assertTrue("Explicit search/mirror URL must be blocked: $url", result.shouldBlock)
        }
    }

    @Test
    fun testAntiEvasionSpacingWhenWhiteSpaceDisallowed() {
        ContentMatchingEngine.overrideWhiteSpaceAllow = false

        // Spaced out evasion: "p o r n"
        val evasiveQuery = "search?q=p%20o%20r%20n%20video"
        val result = ContentMatchingEngine.evaluateContent(evasiveQuery, "com.android.chrome")
        assertTrue("Spaced out query must be blocked when whitespace is disallowed", result.shouldBlock)
        assertEquals("ADULT_KEYWORD", result.category)
    }

    @Test
    fun testDynamicUserCustomKeyword() {
        ContentMatchingEngine.customUserBlockedKeywords.add("distractionapp")
        ContentMatchingEngine.recompileKeywords()

        val customKeywordUrl = "https://example.com/distractionapp/home"
        val result = ContentMatchingEngine.evaluateContent(customKeywordUrl, "com.android.chrome")
        assertTrue("Custom keyword must be blocked", result.shouldBlock)
        assertEquals("ADULT_KEYWORD", result.category)
    }

    // ========================================================================
    // CATEGORY BITMASK SQLITE REPOSITORY TESTS
    // ========================================================================

    @Test
    fun testCategoryBitmaskMatchingRespectsIndividualCategoryToggles() {
        val domainMap = mapOf(
            "adultexamplecom" to BlockCategory.ADULT.bitFlag,
            "medstoreexamplecom" to BlockCategory.DRUGS.bitFlag,
            "0betcom" to BlockCategory.GAMBLING.bitFlag
        )
        ContentMatchingEngine.blockedDomainRepository = object : BlockedDomainRepository {
            override fun findMatchingCategoryMask(
                candidateStrippedDomains: List<String>,
                activeCategoryMask: Long
            ): Long {
                for (candidate in candidateStrippedDomains) {
                    val mask = domainMap[candidate] ?: continue
                    if ((mask and activeCategoryMask) != 0L) {
                        return mask
                    }
                }
                return 0L
            }
        }

        // All enabled: all 3 block with their respective category codes
        val adultRes = ContentMatchingEngine.evaluateContent("https://adultexample.com/v", "com.android.chrome")
        assertTrue(adultRes.shouldBlock)
        assertEquals("ADULT", adultRes.category)

        val drugsRes = ContentMatchingEngine.evaluateContent("https://medstore-example.com", "com.android.chrome")
        assertTrue(drugsRes.shouldBlock)
        assertEquals("DRUGS", drugsRes.category)

        val gamblingRes = ContentMatchingEngine.evaluateContent("https://m.0bet.com/live", "com.android.chrome")
        assertTrue(gamblingRes.shouldBlock)
        assertEquals("GAMBLING", gamblingRes.category)

        // Disable Drugs only: drugs domain allowed, adult & gambling remain blocked
        ContentMatchingEngine.overrideDrugsBlocking = false
        assertFalse(ContentMatchingEngine.evaluateContent("https://medstore-example.com", "com.android.chrome").shouldBlock)
        assertTrue(ContentMatchingEngine.evaluateContent("https://adultexample.com/v", "com.android.chrome").shouldBlock)
        assertTrue(ContentMatchingEngine.evaluateContent("https://m.0bet.com/live", "com.android.chrome").shouldBlock)

        // Disable Adult only: adult domain & built-in adult keywords are disabled
        ContentMatchingEngine.overrideAdultBlocking = false
        assertFalse(ContentMatchingEngine.evaluateContent("https://adultexample.com/v", "com.android.chrome").shouldBlock)
        assertFalse(ContentMatchingEngine.evaluateContent("https://random-forum.org/porn", "com.android.chrome").shouldBlock)
        assertTrue(ContentMatchingEngine.evaluateContent("https://m.0bet.com/live", "com.android.chrome").shouldBlock)
    }

    // ========================================================================
    // SEARCH ENGINE QUERIES, PROXIES & PREVIEW PAGE TESTS
    // ========================================================================

    @Test
    fun testRestrictedSearchQueriesBlockedAcrossAllSearchEngines() {
        ContentMatchingEngine.customUserBlockedWebsites.add("hardx.com")

        val blockedSearchUrls = listOf(
            "https://www.google.com/search?q=porn&safe=active",
            "https://www.bing.com/search?q=porn&adlt=strict",
            "https://safe.duckduckgo.com/?q=porn",
            "https://search.yahoo.com/search?p=porn&vm=r",
            "https://yandex.com/search/?text=porn&family=yes",
            "https://search.brave.com/search?q=porn&safesearch=strict",
            "https://www.google.com/search?q=hardx.com&safe=active",
            "https://www.bing.com/search?q=www.hardx.com&adlt=strict",
            "https://search.yahoo.com/search?p=hardx.com&vm=r"
        )

        for (url in blockedSearchUrls) {
            val result = ContentMatchingEngine.evaluateContent(url, "com.android.chrome")
            assertTrue("Expected restricted search URL to be blocked: $url", result.shouldBlock)
        }

        val safeSearchUrls = listOf(
            "https://www.google.com/search?q=flutter+tutorial&safe=active",
            "https://www.bing.com/search?q=kotlin+coroutines&adlt=strict",
            "https://safe.duckduckgo.com/?q=weather",
            "https://search.yahoo.com/search?p=stocks&vm=r",
            "https://yandex.com/search/?text=books&family=yes",
            "https://search.brave.com/search?q=android+accessibility&safesearch=strict"
        )

        for (url in safeSearchUrls) {
            val result = ContentMatchingEngine.evaluateContent(url, "com.android.chrome")
            assertFalse("Expected clean search URL to be allowed: $url", result.shouldBlock)
        }
    }

    @Test
    fun testSearchEngineProxyAndRedirectBypassBlocked() {
        ContentMatchingEngine.customUserBlockedWebsites.add("hardx.com")

        val proxyUrls = listOf(
            "https://www.google.com/amp/s/www.hardx.com/videos",
            "https://translate.google.com/translate?u=https://www.hardx.com/",
            "https://yandex.com/turbo/s/hardx.com/page",
            "https://r.search.yahoo.com/_ylt=Awr/RU=https%3A%2F%2Fwww.hardx.com%2F/RK=2"
        )

        for (url in proxyUrls) {
            val result = ContentMatchingEngine.evaluateContent(url, "com.android.chrome")
            assertTrue("Expected search proxy/redirect URL to be blocked: $url", result.shouldBlock)
        }
    }

    @Test
    fun testPreviewPageOriginAndTitleDetection() {
        ContentMatchingEngine.customUserBlockedWebsites.add("hardx.com")

        // Preview sheet :id/origin text
        val originResult = ContentMatchingEngine.evaluateContent("www.hardx.com", "com.android.chrome")
        assertTrue("Preview sheet origin domain must be blocked", originResult.shouldBlock)

        // Preview sheet :id/title text
        val titleResult = ContentMatchingEngine.evaluateContent(
            "Watch All Alyx Star Porn Videos | H...",
            "com.android.chrome"
        )
        assertTrue("Preview sheet restricted title must be blocked", titleResult.shouldBlock)
    }
}
