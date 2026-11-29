package com.nightguard.detox.domain.repository

import com.nightguard.detox.domain.model.DetoxScheduleConfig
import com.nightguard.detox.domain.model.DetoxScheduleWindow

interface DetoxSettingsRepository {
    var startHour: Int
    var startMinute: Int
    var endHour: Int
    var endMinute: Int
    var isScheduled: Boolean
    var isActive: Boolean
    var isShoppingBlockingEnabled: Boolean
    var isDatingBlockingEnabled: Boolean
    var isGamingBlockingEnabled: Boolean
    var isAiAppBlockingEnabled: Boolean
    var isAdultBlockingEnabled: Boolean
    var isDrugsBlockingEnabled: Boolean
    var isGamblingBlockingEnabled: Boolean
    var isWhiteSpaceAllow: Boolean
    var isNoVpnSafeSearchOn: Boolean
    var isScreenGuardEnabled: Boolean
    var isScreenGuardStrictMode: Boolean
    var userWebsiteWhitelist: Set<String>
    var userWhitelistWithoutExtension: Set<String>
    var customUserBlockedWebsites: Set<String>
    var customBlockedKeywords: Set<String>

    var isOnboardingCompleted: Boolean
        get() = true
        set(_) {}

    var protectionStartTimeMs: Long
        get() = 0L
        set(_) {}

    var totalBlocksCount: Int
        get() = 0
        set(_) {}

    var todayBlocksCount: Int
        get() = 0
        set(_) {}

    var quickLockEndTimeMillis: Long
        get() = 0L
        set(_) {}

    var userBlockedApps: Set<String>
        get() = emptySet()
        set(_) {}

    var userWhitelistedApps: Set<String>
        get() = emptySet()
        set(_) {}

    var autoDetectedBankingApps: Set<String>
        get() = emptySet()
        set(_) {}

    var customBlockedPhrases: Set<String>
        get() = emptySet()
        set(_) {}

    var userWhitelistedKeywords: Set<String>
        get() = emptySet()
        set(_) {}

    var userWhitelistedPhrases: Set<String>
        get() = emptySet()
        set(_) {}

    fun getScheduleConfig(): DetoxScheduleConfig

    fun saveSchedule(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int)

    fun clearSchedule()

    fun getScheduleWindows(): List<DetoxScheduleWindow> = emptyList()

    fun saveScheduleWindows(windows: List<DetoxScheduleWindow>) {}

    fun ensureProtectionStarted(nowMs: Long = System.currentTimeMillis()) {}

    fun recordBlockEvent(nowMs: Long = System.currentTimeMillis()) {}

    fun computeCleanStreakDays(nowMs: Long = System.currentTimeMillis()): Int = 0
}
