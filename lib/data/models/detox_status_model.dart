import '../../domain/entities/content_category.dart';
import '../../domain/entities/custom_lists_config.dart';
import '../../domain/entities/day_time.dart';
import '../../domain/entities/detox_permission.dart';
import '../../domain/entities/detox_schedule.dart';
import '../../domain/entities/detox_schedule_window.dart';
import '../../domain/entities/detox_status.dart';

/// Data transfer model mapping native Android state maps to [DetoxStatus].
class DetoxStatusModel {
  final int startHour;
  final int startMinute;
  final int endHour;
  final int endMinute;
  final bool isScheduled;
  final bool isActive;
  final List<DetoxScheduleWindow> scheduleWindows;
  final int? quickLockEndTimeMillis;
  final bool canScheduleExact;
  final bool hasOverlayPermission;
  final bool hasUsageStatsPermission;
  final bool isIgnoringBatteryOptimizations;
  final bool hasAccessibilityPermission;
  final bool isAdultBlockingEnabled;
  final bool isDrugsBlockingEnabled;
  final bool isGamblingBlockingEnabled;
  final bool isDatingBlockingEnabled;
  final int? drugsDisableUnlockAtMillis;
  final int? gamblingDisableUnlockAtMillis;
  final int? datingDisableUnlockAtMillis;
  final bool isPreventUninstallEnabled;
  final int? preventUninstallUnlockAtMillis;
  final bool isOnboardingCompleted;
  final int todayBlocksCount;
  final int totalBlocksCount;
  final CustomListsConfig customLists;

  const DetoxStatusModel({
    required this.startHour,
    required this.startMinute,
    required this.endHour,
    required this.endMinute,
    required this.isScheduled,
    required this.isActive,
    this.scheduleWindows = const [],
    this.quickLockEndTimeMillis,
    required this.canScheduleExact,
    required this.hasOverlayPermission,
    required this.hasUsageStatsPermission,
    required this.isIgnoringBatteryOptimizations,
    required this.hasAccessibilityPermission,
    this.isAdultBlockingEnabled = true,
    this.isDrugsBlockingEnabled = false,
    this.isGamblingBlockingEnabled = false,
    this.isDatingBlockingEnabled = false,
    this.drugsDisableUnlockAtMillis,
    this.gamblingDisableUnlockAtMillis,
    this.datingDisableUnlockAtMillis,
    this.isPreventUninstallEnabled = false,
    this.preventUninstallUnlockAtMillis,
    this.isOnboardingCompleted = true,
    this.todayBlocksCount = 0,
    this.totalBlocksCount = 0,
    this.customLists = const CustomListsConfig.empty(),
  });

  static List<String> _stringList(Object? raw) {
    if (raw is! List) return const [];
    return List<String>.unmodifiable(raw.whereType<String>());
  }

  static Map<String, int> _millisMap(Object? raw) {
    if (raw is! Map) return const {};
    final out = <String, int>{};
    for (final entry in raw.entries) {
      final key = entry.key;
      final value = (entry.value as num?)?.toInt();
      if (key is String && value != null && value > 0) {
        out[key] = value;
      }
    }
    return Map<String, int>.unmodifiable(out);
  }

  static int? _positiveMillisOrNull(Object? raw) {
    final value = (raw as num?)?.toInt();
    return (value != null && value > 0) ? value : null;
  }

  factory DetoxStatusModel.fromMap(Map<Object?, Object?> map) {
    final rawWindows = map['scheduleWindows'] as List<Object?>?;
    final windows =
        rawWindows
            ?.whereType<Map<Object?, Object?>>()
            .map(DetoxScheduleWindow.fromMap)
            .toList() ??
        const <DetoxScheduleWindow>[];

    return DetoxStatusModel(
      startHour: map['startHour'] as int? ?? 0,
      startMinute: map['startMinute'] as int? ?? 0,
      endHour: map['endHour'] as int? ?? 0,
      endMinute: map['endMinute'] as int? ?? 0,
      isScheduled: map['isScheduled'] as bool? ?? false,
      isActive: map['isActive'] as bool? ?? false,
      scheduleWindows: List<DetoxScheduleWindow>.unmodifiable(windows),
      quickLockEndTimeMillis: _positiveMillisOrNull(
        map['quickLockEndTimeMillis'],
      ),
      canScheduleExact: map['canScheduleExact'] as bool? ?? true,
      hasOverlayPermission: map['hasOverlayPermission'] as bool? ?? false,
      hasUsageStatsPermission: map['hasUsageStatsPermission'] as bool? ?? false,
      isIgnoringBatteryOptimizations:
          map['isIgnoringBatteryOptimizations'] as bool? ?? false,
      hasAccessibilityPermission:
          map['hasAccessibilityPermission'] as bool? ?? false,
      isAdultBlockingEnabled: true,
      isDrugsBlockingEnabled: map['isDrugsBlockingEnabled'] as bool? ?? false,
      isGamblingBlockingEnabled:
          map['isGamblingBlockingEnabled'] as bool? ?? false,
      isDatingBlockingEnabled: map['isDatingBlockingEnabled'] as bool? ?? false,
      drugsDisableUnlockAtMillis: _positiveMillisOrNull(
        map['drugsDisableUnlockAtMillis'],
      ),
      gamblingDisableUnlockAtMillis: _positiveMillisOrNull(
        map['gamblingDisableUnlockAtMillis'],
      ),
      datingDisableUnlockAtMillis: _positiveMillisOrNull(
        map['datingDisableUnlockAtMillis'],
      ),
      isPreventUninstallEnabled:
          map['isPreventUninstallEnabled'] as bool? ?? false,
      preventUninstallUnlockAtMillis: _positiveMillisOrNull(
        map['preventUninstallUnlockAtMillis'],
      ),
      isOnboardingCompleted: map['isOnboardingCompleted'] as bool? ?? true,
      todayBlocksCount: (map['todayBlocksCount'] as num?)?.toInt() ?? 0,
      totalBlocksCount: (map['totalBlocksCount'] as num?)?.toInt() ?? 0,
      customLists: CustomListsConfig(
        blockedApps: _stringList(map['userBlockedApps']),
        whitelistedApps: _stringList(map['userWhitelistedApps']),
        blockedDomains: _stringList(map['customUserBlockedWebsites']),
        whitelistedDomains: _stringList(map['userWebsiteWhitelist']),
        blockedWords: _stringList(map['customBlockedKeywords']),
        blockedPhrases: _stringList(map['customBlockedPhrases']),
        whitelistedWords: _stringList(map['userWhitelistedKeywords']),
        whitelistedPhrases: _stringList(map['userWhitelistedPhrases']),
        pendingBlockedAppsUnlockAtMillis: _millisMap(
          map['pendingBlockedAppsUnlockAtMillis'],
        ),
        pendingBlockedDomainsUnlockAtMillis: _millisMap(
          map['pendingBlockedDomainsUnlockAtMillis'],
        ),
        pendingBlockedWordsUnlockAtMillis: _millisMap(
          map['pendingBlockedWordsUnlockAtMillis'],
        ),
        pendingBlockedPhrasesUnlockAtMillis: _millisMap(
          map['pendingBlockedPhrasesUnlockAtMillis'],
        ),
      ),
    );
  }

  DetoxStatus toEntity() {
    final isUnconfiguredDefault =
        !isScheduled &&
        startHour == 0 &&
        startMinute == 0 &&
        endHour == 0 &&
        endMinute == 0;

    final startTime = isUnconfiguredDefault
        ? const DayTime(hour: 22, minute: 0)
        : DayTime(hour: startHour, minute: startMinute);
    final endTime = isUnconfiguredDefault
        ? const DayTime(hour: 7, minute: 0)
        : DayTime(hour: endHour, minute: endMinute);

    final permissions = <DetoxPermission>{
      if (hasOverlayPermission) DetoxPermission.overlay,
      if (hasAccessibilityPermission) DetoxPermission.accessibility,
      if (hasUsageStatsPermission) DetoxPermission.usageStats,
      if (canScheduleExact) DetoxPermission.exactAlarm,
      if (isIgnoringBatteryOptimizations) DetoxPermission.batteryOptimization,
    };

    final categories = <ContentCategory>{
      ContentCategory.adult,
      if (isDrugsBlockingEnabled) ContentCategory.drugs,
      if (isGamblingBlockingEnabled) ContentCategory.gambling,
      if (isDatingBlockingEnabled) ContentCategory.dating,
    };

    final categoryCooldowns = <ContentCategory, int>{
      if (isDrugsBlockingEnabled && drugsDisableUnlockAtMillis != null)
        ContentCategory.drugs: drugsDisableUnlockAtMillis!,
      if (isGamblingBlockingEnabled && gamblingDisableUnlockAtMillis != null)
        ContentCategory.gambling: gamblingDisableUnlockAtMillis!,
      if (isDatingBlockingEnabled && datingDisableUnlockAtMillis != null)
        ContentCategory.dating: datingDisableUnlockAtMillis!,
    };

    return DetoxStatus(
      schedule: DetoxSchedule(
        startTime: startTime,
        endTime: endTime,
        isScheduled: isScheduled,
        isActive: isActive,
      ),
      grantedPermissions: Set<DetoxPermission>.unmodifiable(permissions),
      enabledCategories: Set<ContentCategory>.unmodifiable(categories),
      categoryDisableUnlockAtMillis: Map<ContentCategory, int>.unmodifiable(
        categoryCooldowns,
      ),
      isPreventUninstallEnabled: isPreventUninstallEnabled,
      preventUninstallUnlockAtMillis: isPreventUninstallEnabled
          ? preventUninstallUnlockAtMillis
          : null,
      scheduleWindows: scheduleWindows,
      quickLockEndTimeMillis: quickLockEndTimeMillis,
      isOnboardingCompleted: isOnboardingCompleted,
      todayBlocksCount: todayBlocksCount,
      totalBlocksCount: totalBlocksCount,
      customLists: customLists,
    );
  }
}
