package com.nightguard.detox

import com.nightguard.detox.domain.engine.NormalizedDomainFastMatcher
import com.nightguard.detox.domain.engine.UrlNormalizerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UrlNormalizerEngineTest {

    @Test
    fun testDecodeUrl() {
        assertEquals("hello world", UrlNormalizerEngine.decodeUrl("hello%20world"))
        assertEquals("https://example.com/test?q=a/b", UrlNormalizerEngine.decodeUrl("https%3A%2F%2Fexample.com%2Ftest%3Fq%3Da%2Fb"))
        assertEquals("مرحبا", UrlNormalizerEngine.decodeUrl("%D9%85%D8%B1%D8%AD%D8%A8%D8%A7"))
        // Malformed input shouldn't crash
        assertEquals("test%zz", UrlNormalizerEngine.decodeUrl("test%zz"))
    }

    @Test
    fun testNormalizeWebsiteDomain() {
        assertEquals("example.com", UrlNormalizerEngine.normalizeWebsiteDomain("https://www.example.com/path?arg=1#hash"))
        assertEquals("example.com", UrlNormalizerEngine.normalizeWebsiteDomain("http://example.com:8080/"))
        assertEquals("sub.domain.org", UrlNormalizerEngine.normalizeWebsiteDomain("SUB.DOMAIN.ORG"))
        assertEquals("github.com", UrlNormalizerEngine.normalizeWebsiteDomain("https://github.com/flutter/flutter"))
        assertEquals("example.com", UrlNormalizerEngine.normalizeWebsiteDomain("user:pass@www.example.com"))
        assertNull(UrlNormalizerEngine.normalizeWebsiteDomain(""))
        assertNull(UrlNormalizerEngine.normalizeWebsiteDomain("   "))
        assertNull(UrlNormalizerEngine.normalizeWebsiteDomain(null))
    }

    @Test
    fun testNormalizeDomainStripped() {
        assertEquals("pornhubcom", UrlNormalizerEngine.normalizeDomainStripped("https://www.pornhub.com/video/123"))
        assertEquals("0qtumblrcom", UrlNormalizerEngine.normalizeDomainStripped("http://0q.tumblr.com/post/456"))
        assertEquals("xhamstercom", UrlNormalizerEngine.normalizeDomainStripped("https://xhamster.com/"))
        assertEquals("googlecom", UrlNormalizerEngine.normalizeDomainStripped("https://www.google.com/search?q=flutter"))
    }

    @Test
    fun testSafeSearchDetection() {
        // Google SafeSearch
        assertTrue(UrlNormalizerEngine.isUrlIsSafeUrl("https://www.google.com/search?q=cars&safe=active"))
        assertTrue(UrlNormalizerEngine.isUrlIsSafeUrl("https://google.fr/search?safe=active&q=cars"))
        assertFalse(UrlNormalizerEngine.isUrlIsSafeUrl("https://www.google.com/search?q=cars"))

        // DuckDuckGo SafeSearch
        assertTrue(UrlNormalizerEngine.isUrlIsSafeUrl("https://safe.duckduckgo.com/?q=cars"))
        assertFalse(UrlNormalizerEngine.isUrlIsSafeUrl("https://duckduckgo.com/?q=cars"))

        // Bing SafeSearch
        assertTrue(UrlNormalizerEngine.isUrlIsSafeUrl("https://www.bing.com/search?q=cars&adlt=strict"))
        assertFalse(UrlNormalizerEngine.isUrlIsSafeUrl("https://www.bing.com/search?q=cars"))

        // Yahoo SafeSearch
        assertTrue(UrlNormalizerEngine.isUrlIsSafeUrl("https://search.yahoo.com/search?p=cars&vm=r"))
        assertFalse(UrlNormalizerEngine.isUrlIsSafeUrl("https://search.yahoo.com/search?p=cars"))

        // Yandex SafeSearch
        assertTrue(UrlNormalizerEngine.isUrlIsSafeUrl("https://yandex.com/search/?text=cars&family=yes"))
        assertFalse(UrlNormalizerEngine.isUrlIsSafeUrl("https://yandex.com/search/?text=cars"))

        // Brave SafeSearch
        assertTrue(UrlNormalizerEngine.isUrlIsSafeUrl("https://search.brave.com/search?q=cars&safesearch=strict"))
        assertFalse(UrlNormalizerEngine.isUrlIsSafeUrl("https://search.brave.com/search?q=cars"))
    }

    @Test
    fun testSearchEngineHostAndEmbeddedDomainExtraction() {
        assertTrue(UrlNormalizerEngine.isSearchEngineHost("google.com"))
        assertTrue(UrlNormalizerEngine.isSearchEngineHost("search.yahoo.com"))
        assertTrue(UrlNormalizerEngine.isSearchEngineHost("safe.duckduckgo.com"))
        assertTrue(UrlNormalizerEngine.isSearchEngineHost("search.brave.com"))
        assertFalse(UrlNormalizerEngine.isSearchEngineHost("hardx.com"))

        val ampDomains = UrlNormalizerEngine.extractEmbeddedDomains("https://www.google.com/amp/s/www.hardx.com/video")
        assertTrue(ampDomains.contains("hardx.com"))

        val yahooDomains = UrlNormalizerEngine.extractEmbeddedDomains("https://r.search.yahoo.com/_ylt=123/RU=https%3A%2F%2Fwww.hardx.com%2F/RK=2")
        assertTrue(yahooDomains.contains("hardx.com"))

        val queryDomains = UrlNormalizerEngine.extractEmbeddedDomains("https://www.bing.com/search?q=www.hardx.com&adlt=strict")
        assertTrue(queryDomains.contains("hardx.com"))
    }

    @Test
    fun testMillionEntryBlocklistPerformance() {
        val testFile = File("F:\\test\\normalized_domains.txt")
        if (!testFile.exists()) {
            println("Skipping testMillionEntryBlocklistPerformance: F:\\test\\normalized_domains.txt not found")
            return
        }

        println("Loading 1M entries from ${testFile.absolutePath}...")
        val (success, loadTimeMs) = NormalizedDomainFastMatcher.loadFromFile(testFile)
        assertTrue("Failed to load file", success)
        println("Successfully loaded ${NormalizedDomainFastMatcher.count()} domains in ${loadTimeMs}ms")

        // Test positive lookups (domains known to be in file)
        val testBlockedUrls = listOf(
            "https://www.pornhub.com/video/123",
            "http://0q.tumblr.com/",
            "https://xhamster.com/categories",
            "https://00adultsuperstore.com/item",
            "http://subdomain.0pornodk/page"
        )

        // Warm up JIT
        for (url in testBlockedUrls) {
            NormalizedDomainFastMatcher.isBlocked(url)
        }

        // Benchmark positive lookups
        println("--- Benchmarking Positive Lookups ---")
        for (url in testBlockedUrls) {
            val startNano = System.nanoTime()
            val blocked = NormalizedDomainFastMatcher.isBlocked(url)
            val durationNano = System.nanoTime() - startNano
            println("URL: $url -> Blocked: $blocked, Time: ${durationNano} ns (${durationNano / 1_000_000.0} ms)")
            assertTrue("Expected URL to be blocked: $url", blocked)
        }

        // Test negative lookups (clean domains not in blocklist)
        val testCleanUrls = listOf(
            "https://github.com/flutter/flutter",
            "https://en.wikipedia.org/wiki/Kotlin",
            "https://stackoverflow.com/questions",
            "https://nightguard.app/privacy"
        )

        println("--- Benchmarking Clean Lookups ---")
        for (url in testCleanUrls) {
            val startNano = System.nanoTime()
            val blocked = NormalizedDomainFastMatcher.isBlocked(url)
            val durationNano = System.nanoTime() - startNano
            println("URL: $url -> Blocked: $blocked, Time: ${durationNano} ns (${durationNano / 1_000_000.0} ms)")
            assertFalse("Expected URL to be allowed: $url", blocked)
        }
    }
}
