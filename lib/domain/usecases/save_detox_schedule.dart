import '../entities/day_time.dart';
import '../entities/detox_status.dart';
import '../exceptions/detox_exception.dart';
import '../repositories/detox_repository.dart';

/// Validates and persists a daily detox schedule, returning refreshed status.
class SaveDetoxSchedule {
  final DetoxRepository _repository;

  const SaveDetoxSchedule(this._repository);

  Future<DetoxStatus> call({
    required DayTime startTime,
    required DayTime endTime,
    required bool isCurrentlyActive,
  }) async {
    if (startTime == endTime) {
      throw const DetoxException(
        'Start time and end time cannot be identical.',
      );
    }
    if (isCurrentlyActive) {
      throw const DetoxException(
        'Cannot edit schedule during an active session.',
      );
    }
    await _repository.saveSchedule(startTime: startTime, endTime: endTime);
    return _repository.getStatus();
  }
}
