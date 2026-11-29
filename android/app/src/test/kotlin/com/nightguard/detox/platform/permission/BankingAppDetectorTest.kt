package com.nightguard.detox.platform.permission

import com.nightguard.detox.domain.model.DetoxScheduleConfig
import com.nightguard.detox.domain.repository.DetoxSettingsRepository
import com.nightguard.detox.guard.AppFilterGate
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BankingAppDetectorTest {

    @After
    fun tearDown() {
        BankingAppDetector.clearRuntimeCache()
    }

    @Test
    fun `detects InstaPay Egypt and Egyptian banking packages`() {
        val bankingPackages = listOf(
            "com.egyptianbanks.instapay",
            "com.cibeg.mobile",
            "com.nbe.mobile",
            "com.banquemisr.bmonline",
            "com.fawry.myfawry",
            "com.telda.app",
            "com.valu.app",
            "com.klivvr.app",
            "com.thndr.app"
        )
        for (pkg in bankingPackages) {
            assertTrue("Expected $pkg to be detected as banking", BankingAppDetector.isBankingApp(pkg))
            assertFalse("Expected AppFilterGate to skip $pkg", AppFilterGate.shouldScanPackage(pkg))
        }
    }

    @Test
    fun `detects cryptic packages from English and Arabic banking labels`() {
        assertTrue(BankingAppDetector.isBankingApp("com.example.app1", "InstaPay"))
        assertTrue(BankingAppDetector.isBankingApp("com.example.app2", "إنستاباي"))
        assertTrue(BankingAppDetector.isBankingApp("com.example.app3", "بنك مصر"))
        assertTrue(BankingAppDetector.isBankingApp("com.example.app4", "CIB Mobile"))
        assertTrue(BankingAppDetector.isBankingApp("com.example.app5", "Vodafone Cash"))
        assertTrue(BankingAppDetector.isBankingApp("com.example.app6", "My Fawry"))
    }

    @Test
    fun `does not flag browsers media or general utilities`() {
        assertFalse(BankingAppDetector.isBankingApp("com.android.chrome", "Chrome"))
        assertFalse(BankingAppDetector.isBankingApp("com.instagram.android", "Instagram"))
        assertFalse(BankingAppDetector.isBankingApp("org.videolan.vlc", "VLC Media Player"))
        assertFalse(BankingAppDetector.isBankingApp("com.example.display", "Display Settings"))
        assertFalse(BankingAppDetector.isBankingApp("com.reddit.frontpage", "Reddit"))
    }

    @Test
    fun `cached and persisted banking packages are avoided by AppFilterGate`() {
        val opaquePkg = "com.custom.opaque.instapaybrowser"
        assertFalse(AppFilterGate.shouldScanPackage(opaquePkg))

        val genericPkg = "com.vendor.finance.v2"
        assertTrue(AppFilterGate.shouldScanPackage("com.android.chrome"))
        BankingAppDetector.updateRuntimeCache(setOf(genericPkg))
        assertTrue(BankingAppDetector.isProtectedBankingPackage(genericPkg))
        assertFalse(AppFilterGate.shouldScanPackage(genericPkg))

        val settings = object : DetoxSettingsRepository {
            override var startHour = 22
            override var startMinute = 0
            override var endHour = 7
            override var endMinute = 0
            override var isScheduled = false
            override var isActive = false
            override var isShoppingBlockingEnabled = false
            override var isDatingBlockingEnabled = false
            override var isGamingBlockingEnabled = false
            override var isAiAppBlockingEnabled = false
            override var isAdultBlockingEnabled = true
            override var isDrugsBlockingEnabled = true
            override var isGamblingBlockingEnabled = true
            override var isWhiteSpaceAllow = true
            override var isNoVpnSafeSearchOn = true
            override var isScreenGuardEnabled = false
            override var isScreenGuardStrictMode = false
            override var userWebsiteWhitelist = emptySet<String>()
            override var userWhitelistWithoutExtension = emptySet<String>()
            override var customUserBlockedWebsites = emptySet<String>()
            override var customBlockedKeywords = emptySet<String>()
            override var autoDetectedBankingApps = setOf("com.persisted.finapp")
            override fun getScheduleConfig() = DetoxScheduleConfig(22, 0, 7, 0, false, false)
            override fun saveSchedule(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) {}
            override fun clearSchedule() {}
        }

        assertTrue(BankingAppDetector.isProtectedBankingPackage("com.persisted.finapp", settings))
    }
}
