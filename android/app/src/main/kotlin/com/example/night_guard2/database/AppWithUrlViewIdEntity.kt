package com.example.night_guard2.database

/**
 * Entity representing an address-bar view ID mapping for an application package.
 * Allows dynamic runtime updates if browsers change their internal View IDs.
 */
data class AppWithUrlViewIdInfo(
    val appPackageName: String, // e.g., "com.android.chrome"
    val viewIdResName: String   // e.g., "com.android.chrome:id/url_bar"
)
