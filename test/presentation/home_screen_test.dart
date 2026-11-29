import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:night_guard2/core/theme/night_guard_theme.dart';
import 'package:night_guard2/domain/entities/content_category.dart';
import 'package:night_guard2/domain/entities/day_time.dart';
import 'package:night_guard2/domain/entities/detox_permission.dart';
import 'package:night_guard2/domain/entities/detox_schedule.dart';
import 'package:night_guard2/domain/entities/detox_schedule_window.dart';
import 'package:night_guard2/domain/entities/detox_status.dart';
import 'package:night_guard2/domain/entities/installed_app.dart';
import 'package:night_guard2/domain/repositories/detox_repository.dart';
import 'package:night_guard2/domain/usecases/cancel_detox_schedule.dart';
import 'package:night_guard2/domain/usecases/get_detox_status.dart';
import 'package:night_guard2/domain/usecases/request_detox_permission.dart';
import 'package:night_guard2/domain/usecases/save_detox_schedule.dart';
import 'package:night_guard2/domain/usecases/toggle_content_category.dart';
import 'package:night_guard2/domain/usecases/watch_detox_events.dart';
import 'package:night_guard2/presentation/cubit/detox_cubit.dart';
import 'package:night_guard2/presentation/screens/home/home_screen.dart';

class _StubDetoxRepository implements DetoxRepository {
  DetoxStatus status;

  _StubDetoxRepository(this.status);

  @override
  Future<void> cancelSchedule() async {}

  @override
  Future<DetoxStatus> getStatus() async => status;

  @override
  Future<void> requestPermission(DetoxPermission permission) async {}

  @override
  Future<void> saveSchedule({
    required DayTime startTime,
    required DayTime endTime,
  }) async {}

  @override
  Future<void> setCategoryEnabled({
    required ContentCategory category,
    required bool enabled,
  }) async {
    final updated = Set<ContentCategory>.from(status.enabledCategories);
    if (enabled) {
      updated.add(category);
    } else {
      updated.remove(category);
    }
    status = status.copyWith(enabledCategories: updated);
  }

  @override
  Stream<DetoxSessionEvent> watchSessionEvents() => const Stream.empty();

  @override
  Future<void> addCustomDomain({required String listType, required String domain}) async {}

  @override
  Future<WordRuleSaveResult> addCustomWord({required String listType, required String input}) async =>
      WordRuleSaveResult(normalized: input, isPhrase: false);

  @override
  Future<void> completeOnboarding() async {}

  @override
  Future<List<InstalledApp>> getInstalledApps() async => const [];

  @override
  Future<void> removeCustomDomain({required String listType, required String domain}) async {}

  @override
  Future<void> removeCustomWord({required String listType, required String value, required bool isPhrase}) async {}

  @override
  Future<void> saveScheduleWindows(List<DetoxScheduleWindow> windows) async {}

  @override
  Future<void> setAppRule({required String listType, required String packageName, required bool add}) async {}

  @override
  Future<void> setExtraCategoryEnabled({required String category, required bool enabled}) async {}

  @override
  Future<void> setNoVpnSafeSearch(bool enabled) async {}

  @override
  Future<void> startQuickFocus(int durationMinutes) async {}
}

DetoxCubit _buildCubit(_StubDetoxRepository repo) {
  return DetoxCubit(
    getDetoxStatus: GetDetoxStatus(repo),
    saveDetoxSchedule: SaveDetoxSchedule(repo),
    cancelDetoxSchedule: CancelDetoxSchedule(repo),
    requestDetoxPermission: RequestDetoxPermission(repo),
    toggleContentCategory: ToggleContentCategory(repo),
    watchDetoxEvents: WatchDetoxEvents(repo),
  );
}

void main() {
  testWidgets(
    'HomeScreen locks category switches and hides overlay/edit controls when active',
    (tester) async {
      final repo = _StubDetoxRepository(
        DetoxStatus(
          schedule: const DetoxSchedule(
            startTime: DayTime(hour: 22, minute: 0),
            endTime: DayTime(hour: 7, minute: 0),
            isScheduled: true,
            isActive: true,
          ),
          grantedPermissions: DetoxPermission.values.toSet(),
        ),
      );

      final cubit = _buildCubit(repo);
      addTearDown(cubit.close);

      await tester.pumpWidget(
        BlocProvider.value(
          value: cubit,
          child: MaterialApp(
            theme: NightGuardTheme.darkTheme,
            home: const HomeScreen(),
          ),
        ),
      );
      await tester.pumpAndSettle();

      expect(find.text('Detox Active'), findsOneWidget);
      expect(find.text('Active Detox Window'), findsOneWidget);
      expect(find.text('DETOX LOCKDOWN ACTIVE'), findsNothing);
      expect(find.text('Schedule'), findsNothing);
      expect(find.text('Edit Daily Window'), findsNothing);

      expect(find.text('Adult Sites'), findsOneWidget);
      expect(find.text('Drugs Sites'), findsOneWidget);
      expect(find.text('Gambling Sites'), findsOneWidget);

      final switches = tester.widgetList<Switch>(find.byType(Switch)).toList();
      expect(switches.length, 3);
      for (final sw in switches) {
        expect(sw.onChanged, isNull);
      }
    },
  );

  testWidgets(
    'HomeScreen enables category switches when inactive and toggles category state',
    (tester) async {
      final repo = _StubDetoxRepository(
        DetoxStatus(
          schedule: const DetoxSchedule(
            startTime: DayTime(hour: 22, minute: 0),
            endTime: DayTime(hour: 7, minute: 0),
            isScheduled: false,
            isActive: false,
          ),
          grantedPermissions: DetoxPermission.values.toSet(),
        ),
      );

      final cubit = _buildCubit(repo);
      addTearDown(cubit.close);

      await tester.pumpWidget(
        BlocProvider.value(
          value: cubit,
          child: MaterialApp(
            theme: NightGuardTheme.darkTheme,
            home: const HomeScreen(),
          ),
        ),
      );
      await tester.pumpAndSettle();

      final switchesBefore = tester
          .widgetList<Switch>(find.byType(Switch))
          .toList();
      expect(switchesBefore.length, 3);
      expect(switchesBefore[1].value, isTrue);
      expect(switchesBefore[1].onChanged, isNotNull);

      await tester.ensureVisible(find.byType(Switch).at(1));
      await tester.tap(find.byType(Switch).at(1));
      await tester.pumpAndSettle();

      expect(
        cubit.state.status.isCategoryEnabled(ContentCategory.drugs),
        isFalse,
      );
      expect(
        cubit.state.status.isCategoryEnabled(ContentCategory.adult),
        isTrue,
      );
      expect(
        cubit.state.status.isCategoryEnabled(ContentCategory.gambling),
        isTrue,
      );
    },
  );
}
