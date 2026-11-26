package com.nightguard.detox

import com.nightguard.detox.domain.engine.SafeSearchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeSearchEngineTest {

    @Test
    fun testCrateValidRawUrl() {
        assertEquals(
            "https://www.google.com/search?q=test",
            SafeSearchEngine.crateValidRawUrl("google.com/search?q=test")
        )
        assertEquals(
            "https://www.bing.com/search?q=cars",
            SafeSearchEngine.crateValidRawUrl("http://bing.com/search?q=cars")
        )
        assertEquals(
            "https://www.yahoo.com/search?p=news",
            SafeSearchEngine.crateValidRawUrl("https://www.yahoo.com/search?p=news")
        )
        assertEquals("", SafeSearchEngine.crateValidRawUrl(""))
        assertEquals("", SafeSearchEngine.crateValidRawUrl("   "))
    }

    @Test
    fun testGoogleSafeSearchRewriting() {
        val regular = "https://www.google.com/search?q=vacation"
        val transformed = SafeSearchEngine.preparedSafeSearchUrl(regular)
        assertEquals("https://www.google.com/search?q=vacation&safe=active", transformed)
        assertTrue(SafeSearchEngine.isUrlIsSafeUrl(transformed))

        // Regional Google (e.g. google.co.uk)
        val regional = "google.co.uk/search?q=london"
        val regionalTransformed = SafeSearchEngine.preparedSafeSearchUrl(regional)
        assertEquals("https://www.google.co.uk/search?q=london&safe=active", regionalTransformed)
        assertTrue(SafeSearchEngine.isUrlIsSafeUrl(regionalTransformed))
    }

    @Test
    fun testDuckDuckGoSafeSearchRewriting() {
        val ddg = "https://www.duckduckgo.com/?q=privacy"
        val transformed = SafeSearchEngine.preparedSafeSearchUrl(ddg)
        assertEquals("https://safe.duckduckgo.com/?q=privacy", transformed)
        assertTrue(SafeSearchEngine.isUrlIsSafeUrl(transformed))
    }

    @Test
    fun testBingSafeSearchRewriting() {
        val bing = "https://www.bing.com/search?q=laptops"
        val transformed = SafeSearchEngine.preparedSafeSearchUrl(bing)
        assertEquals("https://www.bing.com/search?q=laptops&adlt=strict", transformed)
        assertTrue(SafeSearchEngine.isUrlIsSafeUrl(transformed))
    }

    @Test
    fun testYahooSafeSearchRewriting() {
        val yahoo = "https://www.yahoo.com/search?p=stocks"
        val transformed = SafeSearchEngine.preparedSafeSearchUrl(yahoo)
        assertEquals("https://yahoo.com/search?p=stocks&vm=r", transformed)
        assertTrue(SafeSearchEngine.isUrlIsSafeUrl(transformed))
    }

    @Test
    fun testYandexSafeSearchRewriting() {
        val yandex = "https://www.yandex.com/search?text=books"
        val transformed = SafeSearchEngine.preparedSafeSearchUrl(yandex)
        assertEquals("https://www.yandex.com/search?text=books&family=yes", transformed)
        assertTrue(SafeSearchEngine.isUrlIsSafeUrl(transformed))
    }

    @Test
    fun testNonSearchUrlReturnsEmpty() {
        val nonSearch = "https://github.com/flutter/flutter"
        val transformed = SafeSearchEngine.preparedSafeSearchUrl(nonSearch)
        assertEquals("", transformed)
        assertFalse(SafeSearchEngine.isUrlIsSafeUrl(nonSearch))
    }

    @Test
    fun testAlreadySafeUrlsDetected() {
        assertTrue(SafeSearchEngine.isUrlIsSafeUrl("https://www.google.com/search?q=flutter&safe=active"))
        assertTrue(SafeSearchEngine.isUrlIsSafeUrl("https://safe.duckduckgo.com/?q=flutter"))
        assertTrue(SafeSearchEngine.isUrlIsSafeUrl("https://www.bing.com/search?q=flutter&adlt=strict"))
        assertTrue(SafeSearchEngine.isUrlIsSafeUrl("https://yahoo.com/search?p=flutter&vm=r"))
        assertTrue(SafeSearchEngine.isUrlIsSafeUrl("https://yandex.com/search?text=flutter&family=yes"))

        // Unsafe URLs
        assertFalse(SafeSearchEngine.isUrlIsSafeUrl("https://www.google.com/search?q=flutter"))
        assertFalse(SafeSearchEngine.isUrlIsSafeUrl("https://duckduckgo.com/?q=flutter"))
        assertFalse(SafeSearchEngine.isUrlIsSafeUrl("https://www.bing.com/search?q=flutter"))
        assertFalse(SafeSearchEngine.isUrlIsSafeUrl("https://yahoo.com/search?p=flutter"))
        assertFalse(SafeSearchEngine.isUrlIsSafeUrl("https://yandex.com/search?text=flutter"))
        assertFalse(SafeSearchEngine.isUrlIsSafeUrl("https://search.brave.com/search?q=flutter"))
    }

    @Test
    fun testSubdomainAndBraveSearchRewriting() {
        val searchYahoo = SafeSearchEngine.preparedSafeSearchUrl("search.yahoo.com/search?p=news")
        assertEquals("https://search.yahoo.com/search?p=news&vm=r", searchYahoo)
        assertTrue(SafeSearchEngine.isUrlIsSafeUrl(searchYahoo))

        val brave = SafeSearchEngine.preparedSafeSearchUrl("https://search.brave.com/search?q=kotlin")
        assertEquals("https://search.brave.com/search?q=kotlin&safesearch=strict", brave)
        assertTrue(SafeSearchEngine.isUrlIsSafeUrl(brave))
    }
}
