import '../repositories/screen_guard_repository.dart';

/// Opens device OEM autostart or background battery restriction settings.
class OpenOemBatterySettings {
  final ScreenGuardRepository _repository;

  const OpenOemBatterySettings(this._repository);

  Future<bool> call() => _repository.openOemBatterySettings();
}
