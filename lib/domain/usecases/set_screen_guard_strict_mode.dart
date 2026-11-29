import '../entities/screen_guard_status.dart';
import '../exceptions/screen_guard_exception.dart';
import '../repositories/screen_guard_repository.dart';

/// Updates AI Screen Guard strict mode when no detox session is active.
class SetScreenGuardStrictMode {
  final ScreenGuardRepository _repository;

  const SetScreenGuardStrictMode(this._repository);

  Future<ScreenGuardStatus> call({
    required bool enabled,
    required bool isSessionActive,
  }) async {
    if (isSessionActive) {
      throw const ScreenGuardException(
        'Strict mode cannot be changed during an active session.',
      );
    }
    final ok = await _repository.setStrictMode(enabled);
    if (!ok) {
      throw const ScreenGuardException(
        'Failed to update strict mode setting.',
      );
    }
    return _repository.getStatus();
  }
}
