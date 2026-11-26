package com.nightguard.detox

import com.nightguard.detox.platform.accessibility.SafeSearchActionDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeSearchActionDispatcherTest {

    @Test
    fun testIsChromeTabInjectionSupported_ChromeOnAndroid11Plus() {
        // Supported on Chrome on Android 11 (API 30), Android 12 (API 31), Android 13 (API 33), Android 14 (API 34)
        assertTrue(SafeSearchActionDispatcher.isChromeTabInjectionSupported("com.android.chrome", 30))
        assertTrue(SafeSearchActionDispatcher.isChromeTabInjectionSupported("com.android.chrome", 31))
        assertTrue(SafeSearchActionDispatcher.isChromeTabInjectionSupported("com.android.chrome", 33))
        assertTrue(SafeSearchActionDispatcher.isChromeTabInjectionSupported("com.android.chrome", 34))
    }

    @Test
    fun testIsChromeTabInjectionSupported_RejectsNonChromeOrOlderAndroid() {
        // Android 10 (API 29) or lower should return false (fall back to Intent dispatch)
        assertFalse(SafeSearchActionDispatcher.isChromeTabInjectionSupported("com.android.chrome", 29))
        assertFalse(SafeSearchActionDispatcher.isChromeTabInjectionSupported("com.android.chrome", 28))

        // Non-Chrome browsers should return false
        assertFalse(SafeSearchActionDispatcher.isChromeTabInjectionSupported("org.mozilla.firefox", 30))
        assertFalse(SafeSearchActionDispatcher.isChromeTabInjectionSupported("com.brave.browser", 30))
        assertFalse(SafeSearchActionDispatcher.isChromeTabInjectionSupported("com.opera.browser", 30))
        assertFalse(SafeSearchActionDispatcher.isChromeTabInjectionSupported("com.microsoft.emmx", 30))
    }

    @Test
    fun testLoadSafeSearchUrlInCurrentTab_NullNodeSafeHandling() {
        // Null AccessibilityNodeInfo should cleanly return false without throwing
        val handled = SafeSearchActionDispatcher.loadSafeSearchUrlInCurrentTab(
            addressBarNode = null,
            newSafeSearchUrl = "https://www.google.com/search?q=test&safe=active",
            packageName = "com.android.chrome",
            sdkInt = 30
        )
        assertFalse(handled)
    }

    @Test
    fun testLoadSafeSearchUrlInCurrentTab_UnsupportedSdkHandling() {
        val handled = SafeSearchActionDispatcher.loadSafeSearchUrlInCurrentTab(
            addressBarNode = null,
            newSafeSearchUrl = "https://www.google.com/search?q=test&safe=active",
            packageName = "com.android.chrome",
            sdkInt = 28
        )
        assertFalse(handled)
    }

    @Test
    fun testLoadSafeSearchUrlInCurrentTab_NonChromePackageHandling() {
        val handled = SafeSearchActionDispatcher.loadSafeSearchUrlInCurrentTab(
            addressBarNode = null,
            newSafeSearchUrl = "https://www.google.com/search?q=test&safe=active",
            packageName = "org.mozilla.firefox",
            sdkInt = 30
        )
        assertFalse(handled)
    }

    @Test
    fun testConstants() {
        assertEquals("com.android.chrome", SafeSearchActionDispatcher.CHROME_PACKAGE)
        assertEquals(2097152, SafeSearchActionDispatcher.ACTION_SET_TEXT_ID)
    }

    @Test
    fun testCreateSafeSearchBrowserIntent_NonNullAndConstructed() {
        val intent = SafeSearchActionDispatcher.createSafeSearchBrowserIntent(
            safeSearchUrl = "https://www.google.com/search?q=cars&safe=active",
            browserPackage = "com.android.chrome"
        )
        assertNotNull(intent)

        // URL without scheme should be prepended with https:// safely
        val intentNoScheme = SafeSearchActionDispatcher.createSafeSearchBrowserIntent(
            safeSearchUrl = "google.com/search?q=cars&safe=active",
            browserPackage = "org.mozilla.firefox"
        )
        assertNotNull(intentNoScheme)
    }
}
