import '../../domain/entities/content_category.dart';
import '../../domain/entities/day_time.dart';
import '../../domain/entities/detox_permission.dart';
import '../../domain/entities/detox_schedule.dart';
import '../../domain/entities/detox_status.dart';

/// Data transfer model mapping native Android state maps to [DetoxStatus].
class DetoxStatusModel {
  final int startHour;
  final int startMinute;
  final int endHour;
  final int endMinute;
  final bool isScheduled;
  final bool isActive;
  final bool canScheduleExact;
  final bool hasOverlayPermission;
  final bool hasUsageStatsPermission;
  final bool isIgnoringBatteryOptimizations;
  final bool hasAccessibilityPermission;
  final bool isAdultBlockingEnabled;
  final bool isDrugsBlockingEnabled;
  final bool isGamblingBlockingEnabled;

  const DetoxStatusModel({
    required this.startHour,
    required this.startMinute,
    required this.endHour,
    required this.endMinute,
    required this.isScheduled,
    required this.isActive,
    required this.canScheduleExact,
    required this.hasOverlayPermission,
    required this.hasUsageStatsPermission,
    required this.isIgnoringBatteryOptimizations,
    required this.hasAccessibilityPermission,
    this.isAdultBlockingEnabled = true,
    this.isDrugsBlockingEnabled = true,
    this.isGamblingBlockingEnabled = true,
  });

  factory DetoxStatusModel.fromMap(Map<Object?, Object?> map) {
    return DetoxStatusModel(
      startHour: map['startHour'] as int? ?? 0,
      startMinute: map['startMinute'] as int? ?? 0,
      endHour: map['endHour'] as int? ?? 0,
      endMinute: map['endMinute'] as int? ?? 0,
      isScheduled: map['isScheduled'] as bool? ?? false,
      isActive: map['isActive'] as bool? ?? false,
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
    );
  }
}
