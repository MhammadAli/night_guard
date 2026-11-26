import 'package:flutter/services.dart';
import '../../domain/entities/content_category.dart';
import '../../domain/entities/day_time.dart';
import '../../domain/entities/detox_permission.dart';
import '../../domain/entities/detox_status.dart';
import '../../domain/exceptions/detox_exception.dart';
import '../../domain/repositories/detox_repository.dart';
import '../datasources/detox_platform_datasource.dart';
import '../models/detox_status_model.dart';

/// Repository implementation backed by [DetoxPlatformDataSource].
class DetoxRepositoryImpl implements DetoxRepository {
  final DetoxPlatformDataSource _dataSource;

  const DetoxRepositoryImpl(this._dataSource);

  @override
  Stream<DetoxSessionEvent> watchSessionEvents() async* {
    await for (final raw in _dataSource.watchRawEvents()) {
      switch (raw) {
        case 'SESSION_STARTED':
          yield DetoxSessionEvent.started;
        case 'SESSION_ENDED':
          yield DetoxSessionEvent.ended;
      }
    }
  }

  @override
  Future<DetoxStatus> getStatus() async {
    try {
      final raw = await _dataSource.getRawState();
      if (raw == null) {
        throw const DetoxException('Failed to load state from native module.');
      }
      return DetoxStatusModel.fromMap(raw).toEntity();
    } on DetoxException {
      rethrow;
    } on PlatformException catch (e) {
      throw DetoxException(
        e.message ?? 'Failed to load state from native module.',
      );
    }
  }

  @override
  Future<void> saveSchedule({
    required DayTime startTime,
    required DayTime endTime,
  }) async {
    try {
      final saved = await _dataSource.scheduleDetox(
        startHour: startTime.hour,
        startMinute: startTime.minute,
        endHour: endTime.hour,
        endMinute: endTime.minute,
      );
      if (!saved) {
        throw const DetoxException('Failed to save schedule.');
      }
    } on DetoxException {
      rethrow;
    } on PlatformException catch (e) {
      throw DetoxException(e.message ?? 'Failed to save schedule.');
    }
  }

  @override
  Future<void> cancelSchedule() async {
    try {
      final canceled = await _dataSource.cancelDetox();
      if (!canceled) {
        throw const DetoxException('Failed to cancel schedule.');
      }
    } on DetoxException {
      rethrow;
    } on PlatformException catch (e) {
      throw DetoxException(e.message ?? 'Failed to cancel schedule.');
    }
  }

  @override
  Future<void> requestPermission(DetoxPermission permission) async {
    try {
      await _dataSource.requestPermission(permission);
    } on PlatformException catch (e) {
      throw DetoxException(e.message ?? 'Failed to open permission settings.');
    }
  }

  @override
  Future<void> setCategoryEnabled({
    required ContentCategory category,
    required bool enabled,
  }) async {
    try {
      final updated = await _dataSource.setCategoryBlocking(
        category: category,
        enabled: enabled,
      );
      if (!updated) {
        throw const DetoxException('Failed to update content filter.');
      }
    } on DetoxException {
      rethrow;
    } on PlatformException catch (e) {
      throw DetoxException(e.message ?? 'Failed to update content filter.');
    }
  }
}
