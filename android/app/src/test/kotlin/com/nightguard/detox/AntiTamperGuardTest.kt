package com.nightguard.detox

import com.nightguard.detox.platform.accessibility.AntiTamperGuard
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AntiTamperGuardTest {

    private val guard = AntiTamperGuard()

    @Test
    fun `isTamperRelevantPackage skips normal browsers, social, and messaging apps`() {
        val normalPackages = listOf(
            null,
            "",
            "com.twitter.android",
            "com.brave.browser",
            "com.android.chrome",
            "com.whatsapp",
            "com.instagram.android"
        )
        for (pkg in normalPackages) {
            assertFalse("Expected $pkg to be skipped", guard.isTamperRelevantPackage(pkg))
        }
    }

    @Test
    fun `isTamperRelevantPackage matches settings, installers, systemui, OEM managers, and launchers`() {
        val sensitivePackages = listOf(
            "com.android.settings",
            "com.google.android.packageinstaller",
            "com.android.packageinstaller",
            "com.android.vending",
            "com.android.systemui",
            "com.huawei.systemmanager",
            "com.huawei.appmarket",
            "com.miui.securitycenter",
            "com.samsung.android.lool",
            "com.huawei.android.launcher",
            "com.google.android.apps.nexuslauncher"
        )
        for (pkg in sensitivePackages) {
            assertTrue("Expected $pkg to be inspected", guard.isTamperRelevantPackage(pkg))
        }
        assertTrue(
            guard.isTamperRelevantPackage(
                "com.example.custom",
                "com.android.systemui.user.ui.dialog.UserSwitchDialog"
            )
        )
    }
}
