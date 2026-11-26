import 'detox_permission.dart';
import 'detox_schedule.dart';

/// Aggregate entity combining the current detox schedule and permission state.
class DetoxStatus {
  final DetoxSchedule schedule;
  final Set<DetoxPermission> grantedPermissions;

  const DetoxStatus({
    required this.schedule,
    required this.grantedPermissions,
  });

  const DetoxStatus.initial()
    : schedule = const DetoxSchedule.initial(),
      grantedPermissions = const {};

  bool isGranted(DetoxPermission permission) =>
      grantedPermissions.contains(permission);

  int get totalPermissionsCount => DetoxPermission.values.length;

  int get grantedPermissionsCount =>
      DetoxPermission.values.where(isGranted).length;

  int get missingPermissionsCount =>
      totalPermissionsCount - grantedPermissionsCount;

  bool get allPermissionsGranted => missingPermissionsCount == 0;

  @override
  bool operator ==(Object other) {
    if (identical(this, other)) return true;
    if (other is! DetoxStatus || other.schedule != schedule) return false;
    for (final permission in DetoxPermission.values) {
      if (isGranted(permission) != other.isGranted(permission)) {
        return false;
      }
    }
    return true;
  }

  @override
  int get hashCode =>
      Object.hash(schedule, Object.hashAllUnordered(grantedPermissions));
}
