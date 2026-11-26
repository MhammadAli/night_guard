import '../entities/content_category.dart';
import '../entities/day_time.dart';
import '../entities/detox_permission.dart';
import '../entities/detox_status.dart';

/// Session lifecycle events emitted from the native detox scheduler.
enum DetoxSessionEvent { started, ended }

/// Contract for reading and mutating detox schedules and system permissions.
abstract interface class DetoxRepository {
  Stream<DetoxSessionEvent> watchSessionEvents();

  Future<DetoxStatus> getStatus();

  Future<void> saveSchedule({
    required DayTime startTime,
    required DayTime endTime,
  });

  Future<void> cancelSchedule();

  Future<void> requestPermission(DetoxPermission permission);

  Future<void> setCategoryEnabled({
    required ContentCategory category,
    required bool enabled,
  });
}
