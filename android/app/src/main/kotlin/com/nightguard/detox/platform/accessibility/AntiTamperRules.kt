package com.nightguard.detox.platform.accessibility

internal object AntiTamperRules {

    const val PKG_SETTINGS = "com.android.settings"
    const val PKG_GOOGLE_INSTALLER = "com.google.android.packageinstaller"
    const val PKG_ANDROID_INSTALLER = "com.android.packageinstaller"

    val NIGHT_GUARD_TOKENS = listOf("night_guard", "night guard")

    val DANGEROUS_BUTTON_TOKENS = listOf(
        "deactivate",
        "uninstall",
        "force stop",
        "turn off",
        "stop"
    )

    val DEVICE_ADMIN_CLASSES = listOf(
        "DeviceAdminSettingsActivity",
        "DeviceAdminAdd",
        "DeviceAdmin",
        "SpaActivity"
    )

    val DEVICE_ADMIN_TEXTS = listOf(
        "device admin",
        "device administrator",
        "deactivate & uninstall",
        "deactivate this device admin",
        "deactivate"
    )

    val DEVICE_ADMIN_BUTTON_IDS = listOf(
        "com.android.settings:id/action_button",
        "com.android.settings:id/restricted_action",
        "android:id/button1"
    )

    val APP_DETAILS_CLASSES = listOf(
        "InstalledAppDetailsTop",
        "AppInfoDashboardFragment",
        "AppDetails",
        "InstalledAppDetails",
        "AppInfo",
        "DrawOverlayDetails",
        "OverlaySettings",
        "UsageAccessDetails",
        "HighPowerDetail",
        "WriteSettings",
        "SpaActivity",
        "SubSettings"
    )

    val APP_INFO_CONTEXT_TEXTS = listOf(
        "uninstall",
        "force stop",
        "storage & cache",
        "storage and cache",
        "clear storage",
        "clear data",
        "app info",
        "display over other apps",
        "draw over other apps",
        "appear on top",
        "usage access",
        "modify system settings",
        "battery optimization"
    )

    val APP_HEADER_VIEW_IDS = listOf(
        "com.android.settings:id/entity_header_title",
        "com.android.settings:id/app_detail_title"
    )

    val ACCESSIBILITY_TOGGLE_CLASSES = listOf(
        "ToggleAccessibilityServicePreferenceFragment",
        "AccessibilityDetailsSettingsFragment",
        "ToggleFeaturePreferenceFragment",
        "ToggleScreenMagnificationPreferenceFragment",
        "AccessibilitySettings",
        "SpaActivity",
        "SubSettings"
    )

    val ACCESSIBILITY_CONTEXT_TEXTS = listOf(
        "use night_guard",
        "use night guard",
        "shortcut",
        "accessibility",
        "downloaded apps",
        "downloaded services",
        "installed apps",
        "installed services"
    )

    val STOP_CONFIRMATION_TEXTS = listOf(
        "stop night_guard",
        "stop night guard",
        "turn off night_guard",
        "turn off night guard"
    )

    val FACTORY_RESET_TEXTS = listOf(
        "reset phone",
        "reset all your preferences",
        "erase all data",
        "factory reset"
    )

    val AOSP_LAUNCHER_REMOVE_IDS = listOf(
        "com.android.launcher:id/btn_remove",
        "com.android.launcher3:id/btn_remove",
        "com.google.android.apps.nexuslauncher:id/btn_remove"
    )
}
