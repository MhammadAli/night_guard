import 'package:flutter/services.dart';
import '../../domain/entities/content_category.dart';
import '../../domain/entities/detox_permission.dart';

/// Platform abstraction for communicating with native Android detox services.
abstract interface class DetoxPlatformDataSource {
  Stream<String> watchRawEvents();

  Future<Map<Object?, Object?>?> getRawState();

  Future<bool> scheduleDetox({
    required int startHour,
    required int startMinute,
    required int endHour,
    required int endMinute,
  });

  Future<bool> cancelDetox();

  Future<void> requestPermission(DetoxPermission permission);

  Future<bool> setCategoryBlocking({
    required ContentCategory category,
    required bool enabled,
  });
}

/// MethodChannel / EventChannel implementation of [DetoxPlatformDataSource].
class MethodChannelDetoxDataSource implements DetoxPlatformDataSource {
  static const MethodChannel _defaultMethodChannel = MethodChannel(
    'com.nightguard.detox/detox_methods',
  );
  static const EventChannel _defaultEventChannel = EventChannel(
    'com.nightguard.detox/detox_events',
  );

  final MethodChannel _methodChannel;
  final EventChannel _eventChannel;

  const MethodChannelDetoxDataSource({
    MethodChannel? methodChannel,
    EventChannel? eventChannel,
  }) : _methodChannel = methodChannel ?? _defaultMethodChannel,
       _eventChannel = eventChannel ?? _defaultEventChannel;

  @override
  Stream<String> watchRawEvents() {
    return _eventChannel.receiveBroadcastStream().map(
      (event) => event.toString(),
    );
  }

  @override
  Future<Map<Object?, Object?>?> getRawState() {
    return _methodChannel.invokeMethod<Map<Object?, Object?>>('getDetoxState');
  }

  @override
  Future<bool> scheduleDetox({
    required int startHour,
    required int startMinute,
    required int endHour,
    required int endMinute,
  }) async {
    final result = await _methodChannel.invokeMethod<bool>('scheduleDetox', {
      'startHour': startHour,
      'startMinute': startMinute,
      'endHour': endHour,
      'endMinute': endMinute,
    });
    return result ?? false;
  }

  @override
  Future<bool> cancelDetox() async {
    final result = await _methodChannel.invokeMethod<bool>('cancelDetox');
    return result ?? false;
  }

  @override
  Future<void> requestPermission(DetoxPermission permission) {
    final method = switch (permission) {
      DetoxPermission.overlay => 'requestOverlayPermission',
      DetoxPermission.accessibility => 'requestAccessibilityPermission',
      DetoxPermission.usageStats => 'requestUsageStatsPermission',
      DetoxPermission.exactAlarm => 'requestExactAlarmPermission',
      DetoxPermission.batteryOptimization => 'requestIgnoreBatteryOptimizations',
    };
    return _methodChannel.invokeMethod<void>(method);
  }

  @override
  Future<bool> setCategoryBlocking({
    required ContentCategory category,
    required bool enabled,
  }) async {
    final result = await _methodChannel.invokeMethod<bool>(
      'setCategoryBlocking',
      {'category': category.name, 'enabled': enabled},
    );
    return result ?? false;
  }
}
