import '../entities/screen_guard_status.dart';
import '../repositories/screen_guard_repository.dart';

/// Starts native AI Screen Guard capture and inference, returning updated status.
class StartScreenGuard {
  final ScreenGuardRepository _repository;

  const StartScreenGuard(this._repository);

  Future<ScreenGuardStatus> call() async {
    await _repository.startGuard();
    return _repository.getStatus();
  }
}
