import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';

class DetoxState {
  final int startHour;
  final int startMinute;
  final int endHour;
  final int endMinute;
  final bool isScheduled;
  final bool isActive;
  final bool canScheduleExact;

  DetoxState({
    required this.startHour,
    required this.startMinute,
    required this.endHour,
    required this.endMinute,
    required this.isScheduled,
    required this.isActive,
    required this.canScheduleExact,
  });

  factory DetoxState.fromMap(Map<Object?, Object?> map) {
    return DetoxState(
      startHour: map['startHour'] as int? ?? 0,
      startMinute: map['startMinute'] as int? ?? 0,
      endHour: map['endHour'] as int? ?? 0,
      endMinute: map['endMinute'] as int? ?? 0,
      isScheduled: map['isScheduled'] as bool? ?? false,
      isActive: map['isActive'] as bool? ?? false,
      canScheduleExact: map['canScheduleExact'] as bool? ?? true,
    );
  }
}

class DetoxManager {
  static const MethodChannel _methodChannel = MethodChannel('com.example.night_guard2/detox_methods');
  static const EventChannel _eventChannel = EventChannel('com.example.night_guard2/detox_events');

  /// Stream of detox events. Emits 'SESSION_STARTED' or 'SESSION_ENDED'
  static Stream<String> get detoxEvents {
    return _eventChannel.receiveBroadcastStream().map((event) => event.toString());
  }

  /// Schedules a detox session to run daily between the specified times.
  static Future<bool> scheduleDetox({
    required int startHour,
    required int startMinute,
    required int endHour,
    required int endMinute,
  }) async {
    try {
      final result = await _methodChannel.invokeMethod<bool>('scheduleDetox', {
        'startHour': startHour,
        'startMinute': startMinute,
        'endHour': endHour,
        'endMinute': endMinute,
      });
      return result ?? false;
    } catch (e) {
      debugPrint("Error scheduling detox: $e");
      return false;
    }
  }

  /// Cancels the scheduled detox session.
  static Future<bool> cancelDetox() async {
    try {
      final result = await _methodChannel.invokeMethod<bool>('cancelDetox');
      return result ?? false;
    } catch (e) {
      debugPrint("Error canceling detox: $e");
      return false;
    }
  }

  /// Gets the current state of the detox schedule from the native side.
  static Future<DetoxState?> getDetoxState() async {
    try {
      final result = await _methodChannel.invokeMethod<Map<Object?, Object?>>('getDetoxState');
      if (result != null) {
        return DetoxState.fromMap(result);
      }
      return null;
    } catch (e) {
      debugPrint("Error getting detox state: $e");
      return null;
    }
  }

  /// Requests the exact alarm permission on Android 12+.
  static Future<void> requestExactAlarmPermission() async {
    try {
      await _methodChannel.invokeMethod('requestExactAlarmPermission');
    } catch (e) {
      debugPrint("Error requesting permission: $e");
    }
  }
}
