import '../entities/detox_status.dart';
import '../exceptions/detox_exception.dart';
import '../repositories/detox_repository.dart';

/// Cancels the active daily detox schedule and returns refreshed status.
class CancelDetoxSchedule {
  final DetoxRepository _repository;

  const CancelDetoxSchedule(this._repository);

  Future<DetoxStatus> call({required bool isCurrentlyActive}) async {
    if (isCurrentlyActive) {
      throw const DetoxException(
        'Cannot cancel schedule during an active session.',
      );
    }
    await _repository.cancelSchedule();
    return _repository.getStatus();
  }
}
