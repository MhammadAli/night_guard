import '../entities/detox_status.dart';
import '../repositories/detox_repository.dart';

/// Fetches the current detox schedule and permission status.
class GetDetoxStatus {
  final DetoxRepository _repository;

  const GetDetoxStatus(this._repository);

  Future<DetoxStatus> call() => _repository.getStatus();
}
