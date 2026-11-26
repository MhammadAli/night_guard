import 'content_category.dart';
import 'detox_permission.dart';
import 'detox_schedule.dart';

/// Aggregate entity combining the current detox schedule, permissions, and category filters.
class DetoxStatus {
  final DetoxSchedule schedule;
  final Set<DetoxPermission> grantedPermissions;
  final Set<ContentCategory> enabledCategories;

  const DetoxStatus({
    required this.schedule,
    required this.grantedPermissions,
    this.enabledCategories = const {
      ContentCategory.adult,
      ContentCategory.drugs,
      ContentCategory.gambling,
    },
  });

  const DetoxStatus.initial()
    : schedule = const DetoxSchedule.initial(),
      grantedPermissions = const {},
      enabledCategories = const {
        ContentCategory.adult,
        ContentCategory.drugs,
        ContentCategory.gambling,
      };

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
  }) {
    return DetoxStatus(
      schedule: schedule ?? this.schedule,
      grantedPermissions: grantedPermissions ?? this.grantedPermissions,
      enabledCategories: enabledCategories ?? this.enabledCategories,
    );
  }

  @override
  bool operator ==(Object other) {
    if (identical(this, other)) return true;
    if (other is! DetoxStatus || other.schedule != schedule) return false;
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
  );
}
