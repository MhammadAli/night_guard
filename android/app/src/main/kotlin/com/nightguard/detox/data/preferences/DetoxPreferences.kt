package com.nightguard.detox.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.nightguard.detox.domain.model.DetoxScheduleConfig
import com.nightguard.detox.domain.repository.DetoxSettingsRepository

class DetoxPreferences(context: Context) : DetoxSettingsRepository {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREF_NAME = "detox_prefs"
        private const val KEY_START_HOUR = "start_hour"
        private const val KEY_START_MINUTE = "start_minute"
        private const val KEY_END_HOUR = "end_hour"
        private const val KEY_END_MINUTE = "end_minute"
        private const val KEY_IS_SCHEDULED = "is_scheduled"
        private const val KEY_IS_ACTIVE = "is_active"
        private const val KEY_SHOPPING_BLOCKING = "shopping_blocking_enabled"
        private const val KEY_DATING_BLOCKING = "dating_blocking_enabled"
        private const val KEY_GAMING_BLOCKING = "gaming_blocking_enabled"
        private const val KEY_AI_BLOCKING = "ai_blocking_enabled"
        private const val KEY_ADULT_BLOCKING = "adult_blocking_enabled"
        private const val KEY_DRUGS_BLOCKING = "drugs_blocking_enabled"
        private const val KEY_GAMBLING_BLOCKING = "gambling_blocking_enabled"
        private const val KEY_WHITE_SPACE_ALLOW = "white_space_allow"
        private const val KEY_USER_WHITELIST = "user_website_whitelist"
        private const val KEY_USER_WHITELIST_NO_EXT = "user_whitelist_no_ext"
        private const val KEY_USER_BLOCKED_WEBSITES = "user_blocked_websites"
        private const val KEY_USER_BLOCKED_KEYWORDS = "user_blocked_keywords"
        private const val KEY_NO_VPN_SAFE_SEARCH = "no_vpn_safe_search"
        private const val KEY_SCREEN_GUARD_ENABLED = "screen_guard_enabled"
        private const val KEY_SCREEN_GUARD_STRICT_MODE = "screen_guard_strict_mode"
    }

    override var startHour: Int
        get() = prefs.getInt(KEY_START_HOUR, 0)
        set(value) = prefs.edit().putInt(KEY_START_HOUR, value).apply()

    override var startMinute: Int
        get() = prefs.getInt(KEY_START_MINUTE, 0)
        set(value) = prefs.edit().putInt(KEY_START_MINUTE, value).apply()

    override var endHour: Int
        get() = prefs.getInt(KEY_END_HOUR, 0)
        set(value) = prefs.edit().putInt(KEY_END_HOUR, value).apply()

    override var endMinute: Int
        get() = prefs.getInt(KEY_END_MINUTE, 0)
        set(value) = prefs.edit().putInt(KEY_END_MINUTE, value).apply()

    override var isScheduled: Boolean
        get() = prefs.getBoolean(KEY_IS_SCHEDULED, false)
        set(value) = prefs.edit().putBoolean(KEY_IS_SCHEDULED, value).apply()

    override var isActive: Boolean
        get() = prefs.getBoolean(KEY_IS_ACTIVE, false)
        set(value) = prefs.edit().putBoolean(KEY_IS_ACTIVE, value).apply()

    override var isShoppingBlockingEnabled: Boolean
        get() = prefs.getBoolean(KEY_SHOPPING_BLOCKING, false)
        set(value) = prefs.edit().putBoolean(KEY_SHOPPING_BLOCKING, value).apply()

    override var isDatingBlockingEnabled: Boolean
        get() = prefs.getBoolean(KEY_DATING_BLOCKING, false)
        set(value) = prefs.edit().putBoolean(KEY_DATING_BLOCKING, value).apply()

    override var isGamingBlockingEnabled: Boolean
        get() = prefs.getBoolean(KEY_GAMING_BLOCKING, false)
        set(value) = prefs.edit().putBoolean(KEY_GAMING_BLOCKING, value).apply()

    override var isAiAppBlockingEnabled: Boolean
        get() = prefs.getBoolean(KEY_AI_BLOCKING, false)
        set(value) = prefs.edit().putBoolean(KEY_AI_BLOCKING, value).apply()

    override var isAdultBlockingEnabled: Boolean
        get() = prefs.getBoolean(KEY_ADULT_BLOCKING, true)
        set(value) = prefs.edit().putBoolean(KEY_ADULT_BLOCKING, value).apply()

    override var isDrugsBlockingEnabled: Boolean
        get() = prefs.getBoolean(KEY_DRUGS_BLOCKING, true)
        set(value) = prefs.edit().putBoolean(KEY_DRUGS_BLOCKING, value).apply()

    override var isGamblingBlockingEnabled: Boolean
        get() = prefs.getBoolean(KEY_GAMBLING_BLOCKING, true)
        set(value) = prefs.edit().putBoolean(KEY_GAMBLING_BLOCKING, value).apply()

    override var isWhiteSpaceAllow: Boolean
        get() = prefs.getBoolean(KEY_WHITE_SPACE_ALLOW, true)
        set(value) = prefs.edit().putBoolean(KEY_WHITE_SPACE_ALLOW, value).apply()

    override var userWebsiteWhitelist: Set<String>
        get() = prefs.getStringSet(KEY_USER_WHITELIST, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_USER_WHITELIST, value).apply()

    override var userWhitelistWithoutExtension: Set<String>
        get() = prefs.getStringSet(KEY_USER_WHITELIST_NO_EXT, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_USER_WHITELIST_NO_EXT, value).apply()

    override var customUserBlockedWebsites: Set<String>
        get() = prefs.getStringSet(KEY_USER_BLOCKED_WEBSITES, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_USER_BLOCKED_WEBSITES, value).apply()

    override var customBlockedKeywords: Set<String>
        get() = prefs.getStringSet(KEY_USER_BLOCKED_KEYWORDS, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_USER_BLOCKED_KEYWORDS, value).apply()

    override var isNoVpnSafeSearchOn: Boolean
        get() = prefs.getBoolean(KEY_NO_VPN_SAFE_SEARCH, true)
        set(value) = prefs.edit().putBoolean(KEY_NO_VPN_SAFE_SEARCH, value).apply()

    override var isScreenGuardEnabled: Boolean
        get() = prefs.getBoolean(KEY_SCREEN_GUARD_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_SCREEN_GUARD_ENABLED, value).apply()

    override var isScreenGuardStrictMode: Boolean
        get() = prefs.getBoolean(KEY_SCREEN_GUARD_STRICT_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_SCREEN_GUARD_STRICT_MODE, value).apply()

    override fun getScheduleConfig(): DetoxScheduleConfig {
        return DetoxScheduleConfig(
            startHour = startHour,
            startMinute = startMinute,
            endHour = endHour,
            endMinute = endMinute,
            isScheduled = isScheduled,
            isActive = isActive
        )
    }

    override fun saveSchedule(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) {
        prefs.edit()
            .putInt(KEY_START_HOUR, startHour)
            .putInt(KEY_START_MINUTE, startMinute)
            .putInt(KEY_END_HOUR, endHour)
            .putInt(KEY_END_MINUTE, endMinute)
            .putBoolean(KEY_IS_SCHEDULED, true)
            .apply()
    }

    override fun clearSchedule() {
        prefs.edit()
            .remove(KEY_START_HOUR)
            .remove(KEY_START_MINUTE)
            .remove(KEY_END_HOUR)
            .remove(KEY_END_MINUTE)
            .putBoolean(KEY_IS_SCHEDULED, false)
            .putBoolean(KEY_IS_ACTIVE, false)
            .apply()
    }
}
