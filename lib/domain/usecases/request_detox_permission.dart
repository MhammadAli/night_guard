import '../entities/detox_permission.dart';
import '../repositories/detox_repository.dart';

/// Opens the system settings screen for a specific protection permission.
class RequestDetoxPermission {
  final DetoxRepository _repository;

  const RequestDetoxPermission(this._repository);

  Future<void> call(DetoxPermission permission) =>
      _repository.requestPermission(permission);
}
