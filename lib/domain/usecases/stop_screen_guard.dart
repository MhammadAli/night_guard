import '../entities/screen_guard_status.dart';
import '../exceptions/screen_guard_exception.dart';
import '../repositories/screen_guard_repository.dart';

/// Stops native AI Screen Guard unless locked by an active detox session.
class StopScreenGuard {
  final ScreenGuardRepository _repository;

  const StopScreenGuard(this._repository);

  Future<ScreenGuardStatus> call() async {
    final stopped = await _repository.stopGuard();
    if (!stopped) {
      throw const ScreenGuardException(
        'AI Screen Guard cannot be stopped during an active detox session.',
      );
    }
    return _repository.getStatus();
  }
}
