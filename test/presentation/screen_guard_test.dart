import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:night_guard2/core/theme/night_guard_theme.dart';
import 'package:night_guard2/data/datasources/screen_guard_platform_datasource.dart';
import 'package:night_guard2/domain/entities/screen_guard_status.dart';
import 'package:night_guard2/presentation/cubit/screen_guard_cubit.dart';
import 'package:night_guard2/presentation/screens/home/widgets/screen_guard_bottom_sheet.dart';

class _FakeScreenGuardDataSource implements ScreenGuardPlatformDataSource {
  ScreenGuardStatus status;
  bool oemOpened = false;
  PlatformException? startError;

  _FakeScreenGuardDataSource(this.status);

  @override
  Future<ScreenGuardStatus> getStatus() async => status;

  @override
  Future<bool> openOemBatterySettings() async {
    oemOpened = true;
    return true;
  }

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
  Future<bool> stopGuard() async {
    status = status.copyWith(isRunning: false);
    return true;
  }
}

void main() {
  test('ScreenGuardCubit toggles guard and enforces active-session strict-mode lock', () async {
    final ds = _FakeScreenGuardDataSource(
      const ScreenGuardStatus.initial().copyWith(modelsReady: true),
    );
    final cubit = ScreenGuardCubit(dataSource: ds);
    addTearDown(cubit.close);

    await Future<void>.delayed(Duration.zero);
    expect(cubit.state.status.isRunning, isFalse);

    await cubit.toggleGuard();
    expect(cubit.state.status.isRunning, isTrue);

    await cubit.setStrictMode(true, isSessionActive: true);
    expect(cubit.state.status.isStrictMode, isFalse);
    expect(cubit.state.errorMessage, isNotNull);

    await cubit.setStrictMode(true, isSessionActive: false);
    expect(cubit.state.status.isStrictMode, isTrue);
    expect(cubit.state.errorMessage, isNull);

    await cubit.openOemBatterySettings();
    expect(ds.oemOpened, isTrue);
  });

  testWidgets('ScreenGuardBottomSheet toggles guard and opens OEM battery settings', (tester) async {
    final ds = _FakeScreenGuardDataSource(
      const ScreenGuardStatus.initial().copyWith(
        modelsReady: true,
        captureMode: 'Silent Accessibility',
        lastForegroundApp: 'com.android.chrome',
        lastTopLabel: 'FEMALE_BREAST_EXPOSED',
        lastMaxScore: 0.62,
        lastInferenceMs: 28,
        oemManufacturer: 'Xiaomi',
      ),
    );
    final cubit = ScreenGuardCubit(dataSource: ds);
    addTearDown(cubit.close);

    await tester.pumpWidget(
      BlocProvider.value(
        value: cubit,
        child: MaterialApp(
          theme: NightGuardTheme.darkTheme,
          home: const Scaffold(
            body: ScreenGuardBottomSheet(isSessionActive: false),
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('Start AI Screen Guard'), findsOneWidget);
    expect(find.text('Silent'), findsOneWidget);
    expect(find.text('Xiaomi Battery & Autostart Settings'), findsOneWidget);

    // Developer telemetry is hidden until Diagnostics is expanded
    expect(find.text('Last App: com.android.chrome'), findsNothing);
    expect(find.text('28ms'), findsNothing);

    await tester.tap(find.text('Diagnostics'));
    await tester.pumpAndSettle();

    expect(find.text('62%'), findsOneWidget);
    expect(find.text('28ms'), findsOneWidget);
    expect(find.text('Last App: com.android.chrome'), findsOneWidget);
    expect(find.text('Last Class: FEMALE_BREAST_EXPOSED'), findsOneWidget);

    await tester.tap(find.text('Start AI Screen Guard'));
    await tester.pumpAndSettle();
    expect(find.text('Stop AI Screen Guard'), findsOneWidget);

    await tester.tap(find.text('Xiaomi Battery & Autostart Settings'));
    await tester.pumpAndSettle();
    expect(ds.oemOpened, isTrue);
  });

  testWidgets('ScreenGuardBottomSheet shows one-tap permission fix when start fails for missing permission', (tester) async {
    final ds = _FakeScreenGuardDataSource(
      const ScreenGuardStatus.initial().copyWith(modelsReady: true),
    )..startError = PlatformException(
      code: 'OVERLAY_PERMISSION_REQUIRED',
      message: 'Overlay permission required',
    );
    final cubit = ScreenGuardCubit(dataSource: ds);
    addTearDown(cubit.close);

    await tester.pumpWidget(
      BlocProvider.value(
        value: cubit,
        child: MaterialApp(
          theme: NightGuardTheme.darkTheme,
          home: const Scaffold(
            body: ScreenGuardBottomSheet(
              isSessionActive: false,
              enableLivePolling: false,
            ),
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();

    await tester.tap(find.text('Start AI Screen Guard'));
    await tester.pumpAndSettle();

    expect(find.text('Overlay permission required'), findsOneWidget);
    expect(find.text('Grant Display Over Apps'), findsOneWidget);
  });

  test('ScreenGuardStatus.formattedCadence trims trailing .0 and keeps fractional seconds', () {
    const s1 = ScreenGuardStatus.initial();
    expect(s1.formattedCadence, '5s');
    expect(s1.copyWith(pollingIntervalMs: 7500).formattedCadence, '7.5s');
    expect(s1.copyWith(pollingIntervalMs: 1200).formattedCadence, '1.2s');
  });

  testWidgets(
    'ScreenGuardBottomSheet shows Huawei interruption guidance, FLAG_SECURE notice, and active-session stop lock',
    (tester) async {
      final ds = _FakeScreenGuardDataSource(
        const ScreenGuardStatus.initial().copyWith(
          isRunning: false,
          wasInterrupted: true,
          lastStopReason: 'MediaProjection was stopped by Android/EMUI.',
          lastScreenSecure: true,
          framesSkippedSecure: 4,
          pollingIntervalMs: 7500,
          modelsReady: true,
          oemManufacturer: 'HUAWEI',
        ),
      );
      final cubit = ScreenGuardCubit(dataSource: ds);
      addTearDown(cubit.close);

      await tester.pumpWidget(
        BlocProvider.value(
          value: cubit,
          child: MaterialApp(
            theme: NightGuardTheme.darkTheme,
            home: const Scaffold(
              body: ScreenGuardBottomSheet(
                isSessionActive: true,
                enableLivePolling: false,
              ),
            ),
          ),
        ),
      );
      await tester.pumpAndSettle();

      expect(find.text('Interrupted'), findsOneWidget);
      expect(find.textContaining('Recent Apps'), findsOneWidget);
      expect(find.textContaining('FLAG_SECURE'), findsOneWidget);
      expect(find.text('7.5s'), findsOneWidget);

      await tester.ensureVisible(find.text('Diagnostics'));
      await tester.tap(find.text('Diagnostics'));
      await tester.pumpAndSettle();
      expect(find.text('4'), findsOneWidget);

      await tester.tap(find.text('Start AI Screen Guard'));
      await tester.pumpAndSettle();

      final stopButton = tester.widget<FilledButton>(
        find.ancestor(
          of: find.text('Stop AI Screen Guard'),
          matching: find.byType(FilledButton),
        ),
      );
      expect(stopButton.onPressed, isNull);
    },
  );
}
