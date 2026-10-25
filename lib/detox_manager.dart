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
  final bool hasOverlayPermission;
  final bool hasAdminPermission;
  final bool hasUsageStatsPermission;
  final bool isIgnoringBatteryOptimizations;
  final bool hasAccessibilityPermission;
  final bool isNoVpnSafeSearchOn;

  DetoxState({
    required this.startHour,
    required this.startMinute,
    required this.endHour,
    required this.endMinute,
    required this.isScheduled,
    required this.isActive,
    required this.canScheduleExact,
    required this.hasOverlayPermission,
    required this.hasAdminPermission,
    required this.hasUsageStatsPermission,
    required this.isIgnoringBatteryOptimizations,
    required this.hasAccessibilityPermission,
    this.isNoVpnSafeSearchOn = true,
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
      hasOverlayPermission: map['hasOverlayPermission'] as bool? ?? false,
      hasAdminPermission: map['hasAdminPermission'] as bool? ?? false,
      hasUsageStatsPermission: map['hasUsageStatsPermission'] as bool? ?? false,
      isIgnoringBatteryOptimizations: map['isIgnoringBatteryOptimizations'] as bool? ?? false,
      hasAccessibilityPermission: map['hasAccessibilityPermission'] as bool? ?? false,
      isNoVpnSafeSearchOn: map['isNoVpnSafeSearchOn'] as bool? ?? true,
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

  /// Sets No-VPN SafeSearch enforcement state.
  static Future<bool> setNoVpnSafeSearch(bool enabled) async {
    try {
      final result = await _methodChannel.invokeMethod<bool>('setNoVpnSafeSearch', {
        'enabled': enabled,
      });
      return result ?? false;
    } catch (e) {
      debugPrint("Error setting SafeSearch state: $e");
      return false;
    }
  }

  /// Requests the exact alarm permission on Android 12+.
  static Future<void> requestExactAlarmPermission() async {
    try {
      await _methodChannel.invokeMethod('requestExactAlarmPermission');
    } catch (e) {
      debugPrint("Error requesting exact alarm permission: $e");
    }
  }

  /// Requests the SYSTEM_ALERT_WINDOW (overlay) permission.
  static Future<void> requestOverlayPermission() async {
    try {
      await _methodChannel.invokeMethod('requestOverlayPermission');
    } catch (e) {
      debugPrint("Error requesting overlay permission: $e");
    }
  }

  /// Requests the Device Administrator permission to prevent uninstallation.
  static Future<void> requestAdminPermission() async {
    try {
      await _methodChannel.invokeMethod('requestAdminPermission');
    } catch (e) {
      debugPrint("Error requesting admin permission: $e");
    }
  }

  /// Requests the Usage Stats permission to monitor for uninstallation.
  static Future<void> requestUsageStatsPermission() async {
    try {
      await _methodChannel.invokeMethod('requestUsageStatsPermission');
    } catch (e) {
      debugPrint("Error requesting usage stats permission: $e");
    }
  }

  /// Requests to ignore battery optimizations to keep the app running in background.
  static Future<void> requestIgnoreBatteryOptimizations() async {
    try {
      await _methodChannel.invokeMethod('requestIgnoreBatteryOptimizations');
    } catch (e) {
      debugPrint("Error requesting ignore battery optimizations: $e");
    }
  }

  /// Requests the Accessibility Service permission.
  static Future<void> requestAccessibilityPermission() async {
    try {
      await _methodChannel.invokeMethod('requestAccessibilityPermission');
    } catch (e) {
      debugPrint("Error requesting accessibility permission: $e");
    }
  }
}
