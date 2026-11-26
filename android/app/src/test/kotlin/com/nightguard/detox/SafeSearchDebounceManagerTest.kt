package com.nightguard.detox

import com.nightguard.detox.domain.engine.SafeSearchDebounceManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SafeSearchDebounceManagerTest {

    @Before
    fun setUp() {
        SafeSearchDebounceManager.resetDebounceState()
    }

    @Test
    fun testSafeSearchUrlFingerprint_Google() {
        val googleUrl = "https://www.google.com/search?q=kotlin+android&ved=2ahUKEwi&biw=1920&safe=active"
        val fingerprint = SafeSearchDebounceManager.safeSearchUrlFingerprint(googleUrl)
        assertEquals("google.com|/search|kotlin+android", fingerprint)
    }

    @Test
    fun testSafeSearchUrlFingerprint_DuckDuckGo() {
        val ddgUrl = "https://duckduckgo.com/?q=privacy+search"
        val fingerprint = SafeSearchDebounceManager.safeSearchUrlFingerprint(ddgUrl)
        assertEquals("duckduckgo.com|/|privacy+search", fingerprint)
    }

    @Test
    fun testSafeSearchUrlFingerprint_Bing() {
        val bingUrl = "https://www.bing.com/search?q=microsoft&adlt=strict"
        val fingerprint = SafeSearchDebounceManager.safeSearchUrlFingerprint(bingUrl)
        assertEquals("bing.com|/search|microsoft", fingerprint)
    }

    @Test
    fun testSafeSearchUrlFingerprint_Yahoo() {
        val yahooUrl = "https://search.yahoo.com/search?p=yahoo+finance&vm=r"
        val fingerprint = SafeSearchDebounceManager.safeSearchUrlFingerprint(yahooUrl)
        assertEquals("search.yahoo.com|/search|yahoo+finance", fingerprint)
    }

    @Test
    fun testSafeSearchUrlFingerprint_Yandex() {
        val yandexUrl = "https://yandex.com/search/?text=yandex+weather&family=yes"
        val fingerprint = SafeSearchDebounceManager.safeSearchUrlFingerprint(yandexUrl)
        assertEquals("yandex.com|/search/|yandex+weather", fingerprint)
    }

    @Test
    fun testSafeSearchUrlFingerprint_RawAndSafeMatch() {
        val raw = "https://www.google.com/search?q=nightguard"
        val safe = "https://www.google.com/search?q=nightguard&safe=active"

        val fpRaw = SafeSearchDebounceManager.safeSearchUrlFingerprint(raw)
        val fpSafe = SafeSearchDebounceManager.safeSearchUrlFingerprint(safe)

        assertEquals("google.com|/search|nightguard", fpRaw)
        assertEquals(fpRaw, fpSafe)
    }

    @Test
    fun testStableSafeSearchQuery_StripsTrackingTokensAndSortsAlphabetically() {
        val rawQuery = "ved=abc&sort=desc&safe=active&filter=video&biw=1080&oq=orig&client=chrome"
        val stable = SafeSearchDebounceManager.stableSafeSearchQuery(rawQuery)
        // Discarded: ved, safe, biw, oq, client
        // Retained: sort=desc, filter=video -> sorted: filter=video&sort=desc
        assertEquals("filter=video&sort=desc", stable)
    }

    @Test
    fun testFingerprintFallback_WhenNoStandardQueryParam() {
        val customUrl = "https://www.google.com/custom?filter=image&ved=123&author=admin"
        val fingerprint = SafeSearchDebounceManager.safeSearchUrlFingerprint(customUrl)
        // No 'q' param, falls back to host|path|stableSafeSearchQuery
        assertEquals("google.com|/custom|author=admin&filter=image", fingerprint)
    }

    @Test
    fun testSafeSearchRedirectKey() {
        val key = SafeSearchDebounceManager.safeSearchRedirectKey(
            rawUrl = "google.com/search?q=test",
            safeUrl = "https://www.google.com/search?q=test&safe=active",
            packageName = "com.android.chrome"
        )
        assertEquals("com.android.chrome|google.com|/search|test", key)
    }

    @Test
    fun testShouldLoadSafeSearchRedirect_DebounceWithin5000ms() {
        val rawUrl = "google.com/search?q=test"
        val safeUrl = "https://www.google.com/search?q=test&safe=active"
        val pkg = "com.android.chrome"

        // First attempt at t = 10000ms: should allow redirect
        val allowedFirst = SafeSearchDebounceManager.shouldLoadSafeSearchRedirect(
            rawUrl, safeUrl, pkg, currentTimeMs = 10000L
        )
        assertTrue(allowedFirst)

        // Second attempt at t = 12000ms (+2000ms, within 5000ms window): should debounce (block)
        val allowedSecond = SafeSearchDebounceManager.shouldLoadSafeSearchRedirect(
            rawUrl, safeUrl, pkg, currentTimeMs = 12000L
        )
        assertFalse(allowedSecond)

        // Third attempt at t = 14999ms (+2999ms since last redirect time): should debounce (block)
        val allowedThird = SafeSearchDebounceManager.shouldLoadSafeSearchRedirect(
            rawUrl, safeUrl, pkg, currentTimeMs = 14999L
        )
        assertFalse(allowedThird)

        // Fourth attempt at t = 21000ms (> 5000ms since third attempt at 14999ms): should allow
        val allowedFourth = SafeSearchDebounceManager.shouldLoadSafeSearchRedirect(
            rawUrl, safeUrl, pkg, currentTimeMs = 21000L
        )
        assertTrue(allowedFourth)
    }

    @Test
    fun testShouldLoadSafeSearchRedirect_DifferentQueriesAllowedImmediately() {
        val pkg = "com.android.chrome"

        val first = SafeSearchDebounceManager.shouldLoadSafeSearchRedirect(
            rawUrl = "google.com/search?q=first",
            safeSearchUrl = "https://www.google.com/search?q=first&safe=active",
            packageName = pkg,
            currentTimeMs = 10000L
        )
        assertTrue(first)

        // Different search query immediately after (+100ms): should allow redirect
        val second = SafeSearchDebounceManager.shouldLoadSafeSearchRedirect(
            rawUrl = "google.com/search?q=second",
            safeSearchUrl = "https://www.google.com/search?q=second&safe=active",
            packageName = pkg,
            currentTimeMs = 10100L
        )
        assertTrue(second)
    }

    @Test
    fun testShouldLoadSafeSearchRedirect_BlankSafeUrlRejected() {
        val allowed = SafeSearchDebounceManager.shouldLoadSafeSearchRedirect(
            rawUrl = "google.com/search?q=test",
            safeSearchUrl = "",
            packageName = "com.android.chrome"
        )
        assertFalse(allowed)
    }
}
