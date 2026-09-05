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
