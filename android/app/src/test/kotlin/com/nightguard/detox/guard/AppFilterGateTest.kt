package com.nightguard.detox.guard

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppFilterGateTest {

    @Test
    fun `scans browsers, social media, messaging, and video players`() {
        val highRiskPackages = listOf(
            "com.android.chrome",
            "org.mozilla.firefox",
            "com.instagram.android",
            "com.zhiliaoapp.musically",
            "com.reddit.frontpage",
            "org.telegram.messenger",
            "com.discord",
            "com.google.android.youtube",
            "org.videolan.vlc",
            "com.google.android.apps.nbu.files",
            "com.google.android.documentsui"
        )
        for (pkg in highRiskPackages) {
            assertTrue("Expected $pkg to be scanned", AppFilterGate.shouldScanPackage(pkg))
        }
    }

    @Test
    fun `skips system settings, launchers, utilities, Night Guard, and banking apps`() {
        val safePackages = listOf(
            null,
            "",
            "com.nightguard.detox",
            "com.android.settings",
            "com.android.systemui",
            "com.google.android.apps.nexuslauncher",
            "com.miui.home",
            "com.google.android.dialer",
            "com.google.android.calculator",
            "com.google.android.apps.walletnfcrel",
            "com.chase.sig.android.bank",
            "com.revolut.revolut",
            "com.google.android.inputmethod.latin",
            "com.samsung.android.honeyboard"
        )
        for (pkg in safePackages) {
            assertFalse("Expected $pkg to be skipped", AppFilterGate.shouldScanPackage(pkg))
        }
    }
}
