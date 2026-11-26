import 'package:flutter_test/flutter_test.dart';
import 'package:night_guard2/domain/entities/content_category.dart';
import 'package:night_guard2/domain/entities/day_time.dart';
import 'package:night_guard2/domain/entities/detox_permission.dart';
import 'package:night_guard2/domain/entities/detox_schedule.dart';
import 'package:night_guard2/domain/entities/detox_status.dart';
import 'package:night_guard2/domain/exceptions/detox_exception.dart';
import 'package:night_guard2/domain/repositories/detox_repository.dart';
import 'package:night_guard2/domain/usecases/cancel_detox_schedule.dart';
import 'package:night_guard2/domain/usecases/save_detox_schedule.dart';
import 'package:night_guard2/domain/usecases/toggle_content_category.dart';

class _FakeDetoxRepository implements DetoxRepository {
  DetoxStatus status = const DetoxStatus.initial();
  bool saveCalled = false;
  bool cancelCalled = false;
  bool categoryUpdateCalled = false;

  @override
  Future<void> cancelSchedule() async {
    cancelCalled = true;
    status = status.copyWith(
      schedule: status.schedule.copyWith(isScheduled: false, isActive: false),
    );
  }

  @override
  Future<DetoxStatus> getStatus() async => status;

  @override
  Future<void> requestPermission(DetoxPermission permission) async {}

  @override
  Future<void> saveSchedule({
    required DayTime startTime,
    required DayTime endTime,
  }) async {
    saveCalled = true;
    status = status.copyWith(
      schedule: DetoxSchedule(
        startTime: startTime,
        endTime: endTime,
        isScheduled: true,
        isActive: false,
      ),
    );
  }

  @override
  Future<void> setCategoryEnabled({
    required ContentCategory category,
    required bool enabled,
  }) async {
    categoryUpdateCalled = true;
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
}

void main() {
  group('DetoxSchedule', () {
    test('detects invalid schedule when start and end match', () {
      const same = DetoxSchedule(
        startTime: DayTime(hour: 22, minute: 0),
        endTime: DayTime(hour: 22, minute: 0),
        isScheduled: true,
        isActive: false,
      );
      expect(same.isValid, isFalse);
      expect(same.durationInMinutes, 0);
    });

    test('calculates overnight duration across midnight', () {
      const overnight = DetoxSchedule(
        startTime: DayTime(hour: 22, minute: 0),
        endTime: DayTime(hour: 7, minute: 0),
        isScheduled: true,
        isActive: false,
      );
      expect(overnight.isValid, isTrue);
      expect(overnight.crossesMidnight, isTrue);
      expect(overnight.durationInMinutes, 540);
    });

    test('calculates same-day duration without crossing midnight', () {
      const sameDay = DetoxSchedule(
        startTime: DayTime(hour: 9, minute: 0),
        endTime: DayTime(hour: 17, minute: 30),
        isScheduled: true,
        isActive: false,
      );
      expect(sameDay.isValid, isTrue);
      expect(sameDay.crossesMidnight, isFalse);
      expect(sameDay.durationInMinutes, 510);
    });
  });

  group('Schedule & Category use cases', () {
    test('SaveDetoxSchedule rejects identical start and end times', () async {
      final repo = _FakeDetoxRepository();
      final useCase = SaveDetoxSchedule(repo);

      await expectLater(
        () => useCase(
          startTime: const DayTime(hour: 10, minute: 0),
          endTime: const DayTime(hour: 10, minute: 0),
          isCurrentlyActive: false,
        ),
        throwsA(isA<DetoxException>()),
      );
      expect(repo.saveCalled, isFalse);
    });

    test('SaveDetoxSchedule rejects edits during active session', () async {
      final repo = _FakeDetoxRepository();
      final useCase = SaveDetoxSchedule(repo);

      await expectLater(
        () => useCase(
          startTime: const DayTime(hour: 22, minute: 0),
          endTime: const DayTime(hour: 7, minute: 0),
          isCurrentlyActive: true,
        ),
        throwsA(isA<DetoxException>()),
      );
      expect(repo.saveCalled, isFalse);
    });

    test('SaveDetoxSchedule saves valid schedule and returns updated status', () async {
      final repo = _FakeDetoxRepository();
      final useCase = SaveDetoxSchedule(repo);

      final result = await useCase(
        startTime: const DayTime(hour: 23, minute: 15),
        endTime: const DayTime(hour: 6, minute: 45),
        isCurrentlyActive: false,
      );

      expect(repo.saveCalled, isTrue);
      expect(result.schedule.isScheduled, isTrue);
      expect(result.schedule.startTime, const DayTime(hour: 23, minute: 15));
      expect(result.schedule.endTime, const DayTime(hour: 6, minute: 45));
    });

    test('CancelDetoxSchedule rejects cancel during active session', () async {
      final repo = _FakeDetoxRepository();
      final useCase = CancelDetoxSchedule(repo);

      await expectLater(
        () => useCase(isCurrentlyActive: true),
        throwsA(isA<DetoxException>()),
      );
      expect(repo.cancelCalled, isFalse);
    });

    test('CancelDetoxSchedule cancels schedule when inactive', () async {
      final repo = _FakeDetoxRepository();
      final useCase = CancelDetoxSchedule(repo);

      final result = await useCase(isCurrentlyActive: false);
      expect(repo.cancelCalled, isTrue);
      expect(result.schedule.isScheduled, isFalse);
    });

    test('ToggleContentCategory rejects changes during active session', () async {
      final repo = _FakeDetoxRepository();
      final useCase = ToggleContentCategory(repo);

      await expectLater(
        () => useCase(
          category: ContentCategory.drugs,
          enabled: false,
          isCurrentlyActive: true,
        ),
        throwsA(isA<DetoxException>()),
      );
      expect(repo.categoryUpdateCalled, isFalse);
    });

    test('ToggleContentCategory updates category state when inactive', () async {
      final repo = _FakeDetoxRepository();
      final useCase = ToggleContentCategory(repo);

      final result = await useCase(
        category: ContentCategory.drugs,
        enabled: false,
        isCurrentlyActive: false,
      );

      expect(repo.categoryUpdateCalled, isTrue);
      expect(result.isCategoryEnabled(ContentCategory.drugs), isFalse);
      expect(result.isCategoryEnabled(ContentCategory.adult), isTrue);
      expect(result.isCategoryEnabled(ContentCategory.gambling), isTrue);
    });
  });
}
