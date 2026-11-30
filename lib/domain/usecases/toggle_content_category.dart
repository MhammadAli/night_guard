import '../entities/content_category.dart';
import '../entities/detox_status.dart';
import '../exceptions/detox_exception.dart';
import '../repositories/detox_repository.dart';

/// Toggles blocking for an individual content category when allowed.
class ToggleContentCategory {
  final DetoxRepository _repository;

  const ToggleContentCategory(this._repository);

  Future<DetoxStatus> call({
    required ContentCategory category,
    required bool enabled,
    required bool isCurrentlyActive,
  }) async {
    if (category.isAlwaysEnabled && !enabled) {
      throw const DetoxException('Adult Sites protection is always enabled.');
    }
    if (isCurrentlyActive && !enabled) {
      throw const DetoxException(
        'Cannot modify content filters during an active session.',
      );
    }
    await _repository.setCategoryEnabled(
      category: category,
      enabled: enabled,
    );
    return _repository.getStatus();
  }
}
