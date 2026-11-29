import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:night_guard2/data/datasources/screen_guard_platform_datasource.dart';
import 'package:night_guard2/data/repositories/screen_guard_repository_impl.dart';
import 'package:night_guard2/domain/entities/screen_guard_status.dart';
import 'package:night_guard2/domain/exceptions/screen_guard_exception.dart';
import 'package:night_guard2/domain/repositories/screen_guard_repository.dart';
import 'package:night_guard2/domain/usecases/set_screen_guard_strict_mode.dart';
import 'package:night_guard2/domain/usecases/stop_screen_guard.dart';

class _StubDataSource implements ScreenGuardPlatformDataSource {
  ScreenGuardStatus status = const ScreenGuardStatus.initial();
  PlatformException? startError;

  @override
  Future<ScreenGuardStatus> getStatus() async => status;

  @override
  Future<bool> openOemBatterySettings() async => true;

  @override
  Future<bool> setStrictMode(bool enabled) async {
    status = status.copyWith(isStrictMode: enabled);
    return true;
  }

  @override
  Future<bool> startGuard() async {
    if (startError != null) throw startError!;
    status = status.copyWith(isRunning: true);
    return true;
  }

  @override
  Future<bool> stopGuard() async => false;
}

class _RejectStopRepo implements ScreenGuardRepository {
  @override
  Future<ScreenGuardStatus> getStatus() async => const ScreenGuardStatus.initial();

  @override
  Future<bool> openOemBatterySettings() async => true;

  @override
  Future<bool> setStrictMode(bool enabled) async => true;

  @override
  Future<bool> startGuard() async => true;

  @override
  Future<bool> stopGuard() async => false;
}

void main() {
  test('ScreenGuardRepositoryImpl maps PlatformException to ScreenGuardException with code', () async {
    final ds = _StubDataSource()
      ..startError = PlatformException(
        code: 'OVERLAY_PERMISSION_REQUIRED',
        message: 'Overlay permission required',
      );
    final repo = ScreenGuardRepositoryImpl(ds);

    await expectLater(
      repo.startGuard(),
      throwsA(
        isA<ScreenGuardException>()
            .having((e) => e.code, 'code', 'OVERLAY_PERMISSION_REQUIRED')
            .having((e) => e.message, 'message', 'Overlay permission required'),
      ),
    );
  });

  test('SetScreenGuardStrictMode blocks changes during active session', () async {
    final useCase = SetScreenGuardStrictMode(_RejectStopRepo());

    await expectLater(
      useCase(enabled: true, isSessionActive: true),
      throwsA(isA<ScreenGuardException>()),
    );
  });

  test('StopScreenGuard throws ScreenGuardException when active session locks stop', () async {
    final useCase = StopScreenGuard(_RejectStopRepo());

    await expectLater(
      useCase(),
      throwsA(isA<ScreenGuardException>()),
    );
  });
}
