import '../entities/screen_guard_status.dart';
import '../repositories/screen_guard_repository.dart';

/// Fetches the current AI Screen Guard runtime status and telemetry snapshot.
class GetScreenGuardStatus {
  final ScreenGuardRepository _repository;

  const GetScreenGuardStatus(this._repository);

  Future<ScreenGuardStatus> call() => _repository.getStatus();
}
