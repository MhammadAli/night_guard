package com.nightguard.detox.domain.repository

import com.nightguard.detox.domain.model.DetoxScheduleConfig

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

    fun getScheduleConfig(): DetoxScheduleConfig

    fun saveSchedule(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int)

    fun clearSchedule()
}
