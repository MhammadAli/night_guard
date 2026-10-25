package com.example.night_guard2

import android.content.Context
import android.content.SharedPreferences

class DetoxPreferences(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREF_NAME = "detox_prefs"
        private const val KEY_START_HOUR = "start_hour"
        private const val KEY_START_MINUTE = "start_minute"
        private const val KEY_END_HOUR = "end_hour"
        private const val KEY_END_MINUTE = "end_minute"
        private const val KEY_IS_SCHEDULED = "is_scheduled"
        private const val KEY_IS_ACTIVE = "is_active"
        private const val KEY_BIND_ADMIN = "bind_admin"
        private const val KEY_ONE_DAY_BIND_ADMIN = "one_day_bind_admin"
        private const val KEY_IS_DOING_SETUP = "is_doing_setup"
        private const val KEY_SHOPPING_BLOCKING = "shopping_blocking_enabled"
        private const val KEY_DATING_BLOCKING = "dating_blocking_enabled"
        private const val KEY_GAMING_BLOCKING = "gaming_blocking_enabled"
        private const val KEY_AI_BLOCKING = "ai_blocking_enabled"
        private const val KEY_WHITE_SPACE_ALLOW = "white_space_allow"
        private const val KEY_USER_WHITELIST = "user_website_whitelist"
        private const val KEY_USER_WHITELIST_NO_EXT = "user_whitelist_no_ext"
        private const val KEY_USER_BLOCKED_WEBSITES = "user_blocked_websites"
        private const val KEY_USER_BLOCKED_KEYWORDS = "user_blocked_keywords"
        private const val KEY_NO_VPN_SAFE_SEARCH = "no_vpn_safe_search"
    }

    var startHour: Int
        get() = prefs.getInt(KEY_START_HOUR, 0)
        set(value) = prefs.edit().putInt(KEY_START_HOUR, value).apply()

    var startMinute: Int
        get() = prefs.getInt(KEY_START_MINUTE, 0)
        set(value) = prefs.edit().putInt(KEY_START_MINUTE, value).apply()

    var endHour: Int
        get() = prefs.getInt(KEY_END_HOUR, 0)
        set(value) = prefs.edit().putInt(KEY_END_HOUR, value).apply()

    var endMinute: Int
        get() = prefs.getInt(KEY_END_MINUTE, 0)
        set(value) = prefs.edit().putInt(KEY_END_MINUTE, value).apply()

    var isScheduled: Boolean
        get() = prefs.getBoolean(KEY_IS_SCHEDULED, false)
        set(value) = prefs.edit().putBoolean(KEY_IS_SCHEDULED, value).apply()

    var isActive: Boolean
        get() = prefs.getBoolean(KEY_IS_ACTIVE, false)
        set(value) = prefs.edit().putBoolean(KEY_IS_ACTIVE, value).apply()

    var bindAdmin: Boolean
        get() = prefs.getBoolean(KEY_BIND_ADMIN, false)
        set(value) = prefs.edit().putBoolean(KEY_BIND_ADMIN, value).apply()

    var oneDayBindAdmin: Boolean
        get() = prefs.getBoolean(KEY_ONE_DAY_BIND_ADMIN, false)
        set(value) = prefs.edit().putBoolean(KEY_ONE_DAY_BIND_ADMIN, value).apply()

    var isDoingSetup: Boolean
        get() = prefs.getBoolean(KEY_IS_DOING_SETUP, false)
        set(value) = prefs.edit().putBoolean(KEY_IS_DOING_SETUP, value).apply()

    var isShoppingBlockingEnabled: Boolean
        get() = prefs.getBoolean(KEY_SHOPPING_BLOCKING, false)
        set(value) = prefs.edit().putBoolean(KEY_SHOPPING_BLOCKING, value).apply()

    var isDatingBlockingEnabled: Boolean
        get() = prefs.getBoolean(KEY_DATING_BLOCKING, false)
        set(value) = prefs.edit().putBoolean(KEY_DATING_BLOCKING, value).apply()

    var isGamingBlockingEnabled: Boolean
        get() = prefs.getBoolean(KEY_GAMING_BLOCKING, false)
        set(value) = prefs.edit().putBoolean(KEY_GAMING_BLOCKING, value).apply()

    var isAiAppBlockingEnabled: Boolean
        get() = prefs.getBoolean(KEY_AI_BLOCKING, false)
        set(value) = prefs.edit().putBoolean(KEY_AI_BLOCKING, value).apply()

    var isWhiteSpaceAllow: Boolean
        get() = prefs.getBoolean(KEY_WHITE_SPACE_ALLOW, true)
        set(value) = prefs.edit().putBoolean(KEY_WHITE_SPACE_ALLOW, value).apply()

    var userWebsiteWhitelist: Set<String>
        get() = prefs.getStringSet(KEY_USER_WHITELIST, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_USER_WHITELIST, value).apply()

    var userWhitelistWithoutExtension: Set<String>
        get() = prefs.getStringSet(KEY_USER_WHITELIST_NO_EXT, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_USER_WHITELIST_NO_EXT, value).apply()

    var customUserBlockedWebsites: Set<String>
        get() = prefs.getStringSet(KEY_USER_BLOCKED_WEBSITES, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_USER_BLOCKED_WEBSITES, value).apply()

    var customBlockedKeywords: Set<String>
        get() = prefs.getStringSet(KEY_USER_BLOCKED_KEYWORDS, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_USER_BLOCKED_KEYWORDS, value).apply()

    var isNoVpnSafeSearchOn: Boolean
        get() = prefs.getBoolean(KEY_NO_VPN_SAFE_SEARCH, true)
        set(value) = prefs.edit().putBoolean(KEY_NO_VPN_SAFE_SEARCH, value).apply()

    fun clearSchedule() {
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
