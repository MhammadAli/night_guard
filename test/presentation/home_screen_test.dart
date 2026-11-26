import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:night_guard2/core/theme/night_guard_theme.dart';
import 'package:night_guard2/domain/entities/day_time.dart';
import 'package:night_guard2/domain/entities/detox_permission.dart';
import 'package:night_guard2/domain/entities/detox_schedule.dart';
import 'package:night_guard2/domain/entities/detox_status.dart';
import 'package:night_guard2/domain/repositories/detox_repository.dart';
import 'package:night_guard2/domain/usecases/cancel_detox_schedule.dart';
import 'package:night_guard2/domain/usecases/get_detox_status.dart';
import 'package:night_guard2/domain/usecases/request_detox_permission.dart';
import 'package:night_guard2/domain/usecases/save_detox_schedule.dart';
import 'package:night_guard2/domain/usecases/watch_detox_events.dart';
import 'package:night_guard2/presentation/cubit/detox_cubit.dart';
import 'package:night_guard2/presentation/screens/home/home_screen.dart';

class _StubDetoxRepository implements DetoxRepository {
  final DetoxStatus initialStatus;

  const _StubDetoxRepository(this.initialStatus);

  @override
  Future<void> cancelSchedule() async {}

  @override
  Future<DetoxStatus> getStatus() async => initialStatus;

  @override
  Future<void> requestPermission(DetoxPermission permission) async {}

  @override
  Future<void> saveSchedule({
    required DayTime startTime,
    required DayTime endTime,
  }) async {}

  @override
  Stream<DetoxSessionEvent> watchSessionEvents() => const Stream.empty();
}

void main() {
  testWidgets(
    'HomeScreen renders dashboard without Flutter lockdown overlay when active',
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

      final cubit = DetoxCubit(
        getDetoxStatus: GetDetoxStatus(repo),
        saveDetoxSchedule: SaveDetoxSchedule(repo),
        cancelDetoxSchedule: CancelDetoxSchedule(repo),
        requestDetoxPermission: RequestDetoxPermission(repo),
        watchDetoxEvents: WatchDetoxEvents(repo),
      );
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
    },
  );
}
