import 'content_category.dart';
import 'custom_lists_config.dart';
import 'detox_permission.dart';
import 'detox_schedule.dart';
import 'detox_schedule_window.dart';

/// Aggregate entity combining the current detox schedule, permissions, category filters, and insights.
class DetoxStatus {
  final DetoxSchedule schedule;
  final Set<DetoxPermission> grantedPermissions;
  final Set<ContentCategory> enabledCategories;
  final List<DetoxScheduleWindow> scheduleWindows;
  final int? quickLockEndTimeMillis;
  final bool isOnboardingCompleted;
  final int streakDays;
  final int todayBlocksCount;
  final int totalBlocksCount;
  final CustomListsConfig customLists;

  const DetoxStatus({
    required this.schedule,
    required this.grantedPermissions,
    this.enabledCategories = const {
      ContentCategory.adult,
      ContentCategory.drugs,
      ContentCategory.gambling,
    },
    this.scheduleWindows = const [],
    this.quickLockEndTimeMillis,
    this.isOnboardingCompleted = true,
    this.streakDays = 0,
    this.todayBlocksCount = 0,
    this.totalBlocksCount = 0,
    this.customLists = const CustomListsConfig.empty(),
  });

  const DetoxStatus.initial()
    : schedule = const DetoxSchedule.initial(),
      grantedPermissions = const {},
      enabledCategories = const {
        ContentCategory.adult,
        ContentCategory.drugs,
        ContentCategory.gambling,
      },
      scheduleWindows = const [],
      quickLockEndTimeMillis = null,
      isOnboardingCompleted = true,
      streakDays = 0,
      todayBlocksCount = 0,
      totalBlocksCount = 0,
      customLists = const CustomListsConfig.empty();

  bool isGranted(DetoxPermission permission) =>
      grantedPermissions.contains(permission);

  bool isCategoryEnabled(ContentCategory category) =>
      enabledCategories.contains(category);

  int get totalPermissionsCount => DetoxPermission.values.length;

  int get grantedPermissionsCount =>
      DetoxPermission.values.where(isGranted).length;

  int get missingPermissionsCount =>
      totalPermissionsCount - grantedPermissionsCount;

  bool get allPermissionsGranted => missingPermissionsCount == 0;

  DetoxStatus copyWith({
    DetoxSchedule? schedule,
    Set<DetoxPermission>? grantedPermissions,
    Set<ContentCategory>? enabledCategories,
    List<DetoxScheduleWindow>? scheduleWindows,
    int? quickLockEndTimeMillis,
    bool? isOnboardingCompleted,
    int? streakDays,
    int? todayBlocksCount,
    int? totalBlocksCount,
    CustomListsConfig? customLists,
  }) {
    return DetoxStatus(
      schedule: schedule ?? this.schedule,
      grantedPermissions: grantedPermissions ?? this.grantedPermissions,
      enabledCategories: enabledCategories ?? this.enabledCategories,
      scheduleWindows: scheduleWindows ?? this.scheduleWindows,
      quickLockEndTimeMillis:
          quickLockEndTimeMillis ?? this.quickLockEndTimeMillis,
      isOnboardingCompleted:
          isOnboardingCompleted ?? this.isOnboardingCompleted,
      streakDays: streakDays ?? this.streakDays,
      todayBlocksCount: todayBlocksCount ?? this.todayBlocksCount,
      totalBlocksCount: totalBlocksCount ?? this.totalBlocksCount,
      customLists: customLists ?? this.customLists,
    );
  }

  static bool _windowsEqual(
    List<DetoxScheduleWindow> a,
    List<DetoxScheduleWindow> b,
  ) {
    if (identical(a, b)) return true;
    if (a.length != b.length) return false;
    for (var i = 0; i < a.length; i++) {
      if (a[i] != b[i]) return false;
    }
    return true;
  }

  @override
  bool operator ==(Object other) {
    if (identical(this, other)) return true;
    if (other is! DetoxStatus ||
        other.schedule != schedule ||
        !_windowsEqual(other.scheduleWindows, scheduleWindows) ||
        other.quickLockEndTimeMillis != quickLockEndTimeMillis ||
        other.isOnboardingCompleted != isOnboardingCompleted ||
        other.streakDays != streakDays ||
        other.todayBlocksCount != todayBlocksCount ||
        other.totalBlocksCount != totalBlocksCount ||
        other.customLists != customLists) {
      return false;
    }
    for (final permission in DetoxPermission.values) {
      if (isGranted(permission) != other.isGranted(permission)) {
        return false;
      }
    }
    for (final category in ContentCategory.values) {
      if (isCategoryEnabled(category) != other.isCategoryEnabled(category)) {
        return false;
      }
    }
    return true;
  }

  @override
  int get hashCode => Object.hash(
    schedule,
    Object.hashAllUnordered(grantedPermissions),
    Object.hashAllUnordered(enabledCategories),
    Object.hashAll(scheduleWindows),
    quickLockEndTimeMillis,
    isOnboardingCompleted,
    streakDays,
    todayBlocksCount,
    totalBlocksCount,
    customLists,
  );
}
