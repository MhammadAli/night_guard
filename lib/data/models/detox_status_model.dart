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
  final bool isOnboardingCompleted;
  final int streakDays;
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
    this.isDrugsBlockingEnabled = true,
    this.isGamblingBlockingEnabled = true,
    this.isOnboardingCompleted = true,
    this.streakDays = 0,
    this.todayBlocksCount = 0,
    this.totalBlocksCount = 0,
    this.customLists = const CustomListsConfig.empty(),
  });

  static List<String> _stringList(Object? raw) {
    if (raw is! List) return const [];
    return List<String>.unmodifiable(raw.whereType<String>());
  }

  factory DetoxStatusModel.fromMap(Map<Object?, Object?> map) {
    final rawWindows = map['scheduleWindows'] as List<Object?>?;
    final windows =
        rawWindows
            ?.whereType<Map<Object?, Object?>>()
            .map(DetoxScheduleWindow.fromMap)
            .toList() ??
        const <DetoxScheduleWindow>[];
    final quickLockRaw = (map['quickLockEndTimeMillis'] as num?)?.toInt();

    return DetoxStatusModel(
      startHour: map['startHour'] as int? ?? 0,
      startMinute: map['startMinute'] as int? ?? 0,
      endHour: map['endHour'] as int? ?? 0,
      endMinute: map['endMinute'] as int? ?? 0,
      isScheduled: map['isScheduled'] as bool? ?? false,
      isActive: map['isActive'] as bool? ?? false,
      scheduleWindows: List<DetoxScheduleWindow>.unmodifiable(windows),
      quickLockEndTimeMillis: (quickLockRaw != null && quickLockRaw > 0)
          ? quickLockRaw
          : null,
      canScheduleExact: map['canScheduleExact'] as bool? ?? true,
      hasOverlayPermission: map['hasOverlayPermission'] as bool? ?? false,
      hasUsageStatsPermission: map['hasUsageStatsPermission'] as bool? ?? false,
      isIgnoringBatteryOptimizations:
          map['isIgnoringBatteryOptimizations'] as bool? ?? false,
      hasAccessibilityPermission:
          map['hasAccessibilityPermission'] as bool? ?? false,
      isAdultBlockingEnabled: map['isAdultBlockingEnabled'] as bool? ?? true,
      isDrugsBlockingEnabled: map['isDrugsBlockingEnabled'] as bool? ?? true,
      isGamblingBlockingEnabled:
          map['isGamblingBlockingEnabled'] as bool? ?? true,
      isOnboardingCompleted: map['isOnboardingCompleted'] as bool? ?? true,
      streakDays: (map['streakDays'] as num?)?.toInt() ?? 0,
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
        safeSearchEnabled: map['isNoVpnSafeSearchOn'] as bool? ?? true,
        shoppingBlocked: map['isShoppingBlockingEnabled'] as bool? ?? false,
        datingBlocked: map['isDatingBlockingEnabled'] as bool? ?? false,
        gamingBlocked: map['isGamingBlockingEnabled'] as bool? ?? false,
        aiBlocked: map['isAiAppBlockingEnabled'] as bool? ?? false,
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
      if (isAdultBlockingEnabled) ContentCategory.adult,
      if (isDrugsBlockingEnabled) ContentCategory.drugs,
      if (isGamblingBlockingEnabled) ContentCategory.gambling,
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
      scheduleWindows: scheduleWindows,
      quickLockEndTimeMillis: quickLockEndTimeMillis,
      isOnboardingCompleted: isOnboardingCompleted,
      streakDays: streakDays,
      todayBlocksCount: todayBlocksCount,
      totalBlocksCount: totalBlocksCount,
      customLists: customLists,
    );
  }
}
