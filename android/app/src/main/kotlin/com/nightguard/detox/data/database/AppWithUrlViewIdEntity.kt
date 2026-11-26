package com.nightguard.detox.data.database

/**
 * Entity representing an address-bar view ID mapping for an application package.
 */
data class AppWithUrlViewIdInfo(
    val appPackageName: String,
    val viewIdResName: String
)
