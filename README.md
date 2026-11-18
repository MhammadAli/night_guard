<p align="center">
  <img src="docs/screenshots/app_icon.png" alt="Night Guard Icon" width="120" />
</p>

<h1 align="center">Night Guard</h1>

<p align="center">
  <strong>Digital Wellbeing, Scheduled Screen Lockdown &amp; Browser Content Protection for Android</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Flutter-3.x-02569B?logo=flutter&logoColor=white" alt="Flutter" />
  <img src="https://img.shields.io/badge/Kotlin-Android%20Native-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/State-flutter__bloc-blue" alt="flutter_bloc" />
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white" alt="Android" />
</p>

---

## Overview

**Night Guard** (`com.nightguard.detox`) is a Flutter + native Kotlin Android application built to eliminate late-night phone distractions and block restricted websites across browsers and search engines. It combines an exact-alarm scheduled full-screen lockdown overlay with an ultra-fast Accessibility-based URL/content inspection engine and real-time anti-tamper protection.

---

## Screenshots

| Home Dashboard | Protection Setup Sheet | Configure Schedule |
| :---: | :---: | :---: |
| <img src="docs/screenshots/home_screen.png" alt="Home Screen" width="240" /> | <img src="docs/screenshots/permissions_sheet.png" alt="Protection Setup Sheet" width="240" /> | <img src="docs/screenshots/schedule_screen.png" alt="Schedule Screen" width="240" /> |

---

## Key Features

### 1. Scheduled Screen Lockdown
- Configure a daily **Detox Window** (supports both overnight cross-midnight schedules and same-day schedules).
- Powered by Android `AlarmManager` (`DetoxScheduler` & `DetoxAlarmReceiver`) and automatically restored across device reboots and app updates via `BootReceiver`.
- Displays a full-screen, back-button-resistant native lock overlay (`DetoxOverlayService`) with a live countdown timer until the end of the session.

### 2. Multi-Layer Website & Search Content Filtering
- **Million-Domain O(1) Fast Matcher:** Loads `normalized_domains.txt` into an in-memory `HashSet` (`NormalizedDomainFastMatcher`) on a background `Dispatchers.IO` coroutine for sub-millisecond domain lookups.
- **4-Layer Content Matching Engine (`ContentMatchingEngine`):**
  1. **Whitelist Verification:** Built-in safe domains and user custom whitelists.
  2. **Category & Blocklist Matching:** Supports custom blocklists, category filters, and the preloaded domain dataset.
  3. **Batched Keyword & Anti-Evasion Regex:** Word-boundary and spacing-evasion detection.
  4. **Instant Enforcement:** Fires `GLOBAL_ACTION_BACK` and launches the warning overlay on `Dispatchers.Main`.
- **Browser & Search Engine Coverage (`BrowserViewIdResolver` & `UrlNormalizerEngine`):**
  - Supports major Android browsers and search apps (Chrome & Chromium variants, Firefox, Brave, Edge, Opera, Opera Mini, Vivaldi, Samsung Internet, Tor, DuckDuckGo, Google App, Bing App, Yandex, Aloha, and more).
  - Enforces strict SafeSearch parameters across Google, Bing, DuckDuckGo, Yahoo, Yandex, and Brave Search (`SafeSearchEngine` + `SafeSearchActionDispatcher`).
  - Inspects embedded target domains inside search queries, Google AMP, Yandex Turbo, Google Translate, and Yahoo `RU=` redirects.
  - Prevents **Preview Page** bypasses by intercepting `"Preview page"` context-menu actions and inspecting browser preview bottom sheets across interactive windows.

### 3. Accessibility-Driven Anti-Tamper Protection
- Protects Night Guard against impulsive disabling or uninstallation while active:
  - Intercepts **App Info** (`Force Stop`, `Uninstall`, `Clear Data`), **Accessibility Settings**, **Overlay / Special Access Settings**, **Package Installer**, **Google Play / AppGallery uninstall**, **Launcher uninstall**, and **Factory Reset / Multi-User** screens inside `DetoxAccessibilityService`.
  - Uses `GLOBAL_ACTION_LOCK_SCREEN` (Android 9+ / API 28+) and a `UsageStatsManager` watchdog (`DetoxWatcherService`) without requiring Android `DeviceAdminReceiver` — preserving compatibility with banking apps that enforce DexGuard RASP checks.

---

## Architecture

```text
lib/
├── main.dart                     # Midnight Navy & Gold Material 3 dark theme & lifecycle observer
├── detox_manager.dart              # MethodChannel & EventChannel bridge to native Android
├── cubit/
│   ├── detox_cubit.dart          # State management via flutter_bloc
│   └── detox_state.dart          # Immutable UI & permission state
├── screens/
│   ├── home_screen.dart          # Dashboard, active countdown, and Protection Setup bottom sheet
│   └── schedule_screen.dart      # Daily Detox Window start/end selector & duration preview
├── theme/
│   └── night_guard_theme.dart    # Shared NightGuardColors & NightGuardTheme tokens
└── utils/
    └── time_utils.dart           # Cross-midnight session & duration formatting helpers

android/app/src/main/kotlin/com/nightguard/detox/
├── MainActivity.kt               # MethodChannel/EventChannel host & permission state checks
├── DetoxAccessibilityService.kt  # Real-time browser URL/preview inspection & anti-tamper guard
├── DetoxOverlayService.kt        # Full-screen lockdown & penalty overlay service
├── DetoxWatcherService.kt        # UsageStats watchdog fallback service
├── DetoxScheduler.kt             # Exact AlarmManager scheduling
├── DetoxAlarmReceiver.kt         # Session start/end broadcast receiver
├── BootReceiver.kt               # Reboot & package-replace schedule/service restoration
├── DetoxPreferences.kt           # SharedPreferences persistence
├── BrowserViewIdResolver.kt      # Cached address-bar & preview-sheet View ID resolver
├── ContentMatchingEngine.kt      # 4-layer domain & keyword evaluation engine
├── NormalizedDomainFastMatcher.kt# In-memory blocklist asset loader & O(1) matcher
├── SafeSearchEngine.kt           # Search engine URL parser & SafeSearch rewriter
├── SafeSearchActionDispatcher.kt # Chrome in-tab injection & intent fallback
├── SafeSearchDebounceManager.kt  # Anti-loop SafeSearch redirect debouncer
├── UrlNormalizerEngine.kt        # URL decoding, domain extraction & embedded-URL parser
└── database/                     # SQLite fallback store for dynamic browser View IDs
```

---

## Required Android Permissions

Night Guard guides the user through granting 5 Android permissions via the **Protection Setup** sheet:

| Permission | Purpose |
| :--- | :--- |
| **Display Over Other Apps** (`SYSTEM_ALERT_WINDOW`) | Renders the full-screen detox and content-block overlay. |
| **Accessibility Service** (`BIND_ACCESSIBILITY_SERVICE`) | Reads browser address bars/previews and blocks Settings tampering. |
| **Usage Access** (`PACKAGE_USAGE_STATS`) | Powers the background watchdog fallback (`DetoxWatcherService`). |
| **Exact Alarms** (`SCHEDULE_EXACT_ALARM`) | Triggers scheduled bedtime lockouts at the exact configured minute. |
| **Ignore Battery Optimizations** | Prevents Android OEMs from killing background protection overnight. |

---

## Getting Started

### Prerequisites
- Flutter SDK (`^3.12.1` Dart constraint in `pubspec.yaml`)
- Android SDK & JDK 17

### Install Dependencies & Run Checks

```powershell
# Install Flutter dependencies
flutter pub get

# Static analysis
flutter analyze

# Native Kotlin compilation & unit tests
cd android
.\gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest
cd ..
```

### Build & Install Release APK

For testing alongside banking apps that check installer attribution and debuggable flags, build a release APK and specify a store installer via ADB:

```powershell
flutter build apk --release
adb install -i com.android.vending build\app\outputs\flutter-apk\app-release.apk
```
