package com.nightguard.detox

import com.nightguard.detox.database.AppWithUrlViewIdDatabase
import com.nightguard.detox.database.AppWithUrlViewIdInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class BrowserViewIdResolverTest {

    @Before
    fun setUp() {
        BrowserViewIdResolver.clearCache()
        AppWithUrlViewIdDatabase.getDao().deleteAll()
    }

    @Test
    fun testAll14BrowsersResolveViewIds() {
        val browsers = listOf(
            "com.android.chrome" to "com.android.chrome:id/url_bar",
            "org.mozilla.firefox" to "org.mozilla.firefox:id/mozac_browser_toolbar_url_view",
            "org.mozilla.rocket" to "org.mozilla.rocket:id/display_url",
            "com.brave.browser" to "com.brave.browser:id/url_bar",
            "com.nationaledtech.spinbrowser" to "com.nationaledtech.spinbrowser:id/mozac_browser_toolbar_url_view",
            "com.opera.browser" to "com.opera.browser:id/url_field",
            "com.opera.mini.native" to "com.opera.mini.native:id/url_field",
            "org.torproject.torbrowser" to "org.torproject.torbrowser:id/mozac_browser_toolbar_url_view",
            "com.vivaldi.browser" to "com.vivaldi.browser:id/url_bar",
            "com.microsoft.emmx" to "com.microsoft.emmx:id/url_bar",
            "com.google.android.apps.searchlite" to "com.google.android.apps.searchlite:id/webx_url_bar",
            "com.instantbits.cast.webvideo" to "com.instantbits.cast.webvideo:id/addressBar",
            "com.hsv.freeadblockerbrowser" to "com.hsv.freeadblockerbrowser:id/url_bar",
            "com.aloha.browser" to "com.aloha.browser:id/addressBarEditText"
        )

        for ((pkg, expectedId) in browsers) {
            val ids = BrowserViewIdResolver.getSupportedAppViewIdFromPackageName(
                packageName = pkg,
                appType = BrowserViewIdResolver.APP_TYPE_BROWSER
            )
            assertTrue("Expected IDs for $pkg should not be empty", ids.isNotEmpty())
            assertTrue("Expected $pkg to contain $expectedId", ids.contains(expectedId))

            // Check MyAccessibilityServiceUtils compatibility wrapper
            val utilsIds = MyAccessibilityServiceUtils.getSupportedAppViewIdFromPackageName(pkg, 2)
            assertEquals("MyAccessibilityServiceUtils should return matching IDs", ids, utilsIds)
        }
    }

    @Test
    fun testAppTypeFiltering() {
        // App Type 1: Social Media -> empty list
        val socialIds = BrowserViewIdResolver.getSupportedAppViewIdFromPackageName(
            "com.instagram.android",
            BrowserViewIdResolver.APP_TYPE_SOCIAL_MEDIA
        )
        assertTrue(socialIds.isEmpty())

        // App Type 3: AI -> empty list
        val aiIds = BrowserViewIdResolver.getSupportedAppViewIdFromPackageName(
            "com.openai.chatgpt",
            BrowserViewIdResolver.APP_TYPE_AI
        )
        assertTrue(aiIds.isEmpty())
    }

    @Test
    fun testPackageClassificationHelpers() {
        assertTrue(BrowserViewIdResolver.isSupportedBrowser("com.android.chrome"))
        assertTrue(BrowserViewIdResolver.isSupportedBrowser("com.brave.browser"))
        assertFalse(BrowserViewIdResolver.isSupportedBrowser("com.unsupported.calculator"))

        assertTrue(BrowserViewIdResolver.isSupportedSocialMedia("com.instagram.android"))
        assertTrue(BrowserViewIdResolver.isSupportedSocialMedia("com.zhiliaoapp.musically"))
        assertFalse(BrowserViewIdResolver.isSupportedSocialMedia("com.android.chrome"))

        assertTrue(BrowserViewIdResolver.isSupportedAiApp("com.openai.chatgpt"))
        assertTrue(BrowserViewIdResolver.isSupportedAiApp("com.anthropic.claude"))
        assertFalse(BrowserViewIdResolver.isSupportedAiApp("com.whatsapp"))
    }

    @Test
    fun testDynamicDatabaseAndFallback() {
        val dao = AppWithUrlViewIdDatabase.getDao()
        assertEquals(0, dao.getAll().size)

        // Insert custom browser not in hardcoded list
        val customPkg = "com.duckduckgo.mobile.android"
        val customViewId = "com.duckduckgo.mobile.android:id/address_bar"
        dao.insertPackageName(AppWithUrlViewIdInfo(customPkg, customViewId))

        val entries = dao.findViewIdUsingPackageName(customPkg)
        assertEquals(1, entries.size)
        assertEquals(customViewId, entries[0].viewIdResName)

        // Verify resolver picks it up from database fallback
        val resolved = BrowserViewIdResolver.resolveTargetViewIds(customPkg)
        assertTrue(resolved.contains(customViewId))
    }

    @Test
    fun testWorkingViewIdCachingOptimization() {
        val chromePkg = "com.android.chrome"

        // Before caching: returns hardcoded list (url_bar at index 0)
        val initialIds = BrowserViewIdResolver.resolveTargetViewIds(chromePkg)
        assertEquals("com.android.chrome:id/url_bar", initialIds[0])
        assertNull(BrowserViewIdResolver.getCachedWorkingViewId(chromePkg))

        // Simulate that title_bar succeeded on this device/tab
        BrowserViewIdResolver.cacheWorkingViewId(chromePkg, "com.android.chrome:id/title_bar")
        assertEquals("com.android.chrome:id/title_bar", BrowserViewIdResolver.getCachedWorkingViewId(chromePkg))

        // After caching: title_bar MUST be at index 0 for O(1) instant match
        val optimizedIds = BrowserViewIdResolver.resolveTargetViewIds(chromePkg)
        assertEquals("com.android.chrome:id/title_bar", optimizedIds[0])

        // Clear cache resets behavior
        BrowserViewIdResolver.clearCache(chromePkg)
        assertNull(BrowserViewIdResolver.getCachedWorkingViewId(chromePkg))
    }

    @Test
    fun testPreviewViewIdsAndSearchAppSupport() {
        val previewIds = BrowserViewIdResolver.getBrowserPreviewViewIds("com.android.chrome")
        assertTrue(previewIds.contains("com.android.chrome:id/origin"))
        assertTrue(previewIds.contains("com.android.chrome:id/title"))

        val markerIds = BrowserViewIdResolver.getPreviewSheetMarkerViewIds("com.android.chrome")
        assertTrue(markerIds.contains("com.android.chrome:id/open_in_new_tab"))

        assertTrue(BrowserViewIdResolver.isSupportedBrowser("com.google.android.googlequicksearchbox"))
        assertTrue(BrowserViewIdResolver.isSupportedBrowser("com.microsoft.bing"))
        assertTrue(BrowserViewIdResolver.isSupportedBrowser("com.duckduckgo.mobile.android"))
        assertTrue(BrowserViewIdResolver.isSupportedBrowser("com.yandex.browser"))
    }
}
