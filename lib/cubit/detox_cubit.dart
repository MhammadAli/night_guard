import 'dart:async';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:flutter/material.dart';
import 'detox_state.dart';
import '../detox_manager.dart';

class DetoxCubit extends Cubit<DetoxCubitState> {
  StreamSubscription? _eventSub;

  DetoxCubit() : super(const DetoxCubitState()) {
    _init();
  }

  void _init() {
    loadState();
    _eventSub = DetoxManager.detoxEvents.listen((event) {
      _handleNativeEvent(event);
    });
  }

  @override
  Future<void> close() {
    _eventSub?.cancel();
    return super.close();
  }

  /// Loads the current state from the native DetoxManager
  Future<void> loadState() async {
    emit(state.copyWith(isLoading: true));
    try {
      final nativeState = await DetoxManager.getDetoxState();
      if (nativeState != null) {
        emit(state.clearError().copyWith(
          isScheduled: nativeState.isScheduled,
          isActive: nativeState.isActive,
          startTime: TimeOfDay(hour: nativeState.startHour, minute: nativeState.startMinute),
          endTime: TimeOfDay(hour: nativeState.endHour, minute: nativeState.endMinute),
          hasOverlayPermission: nativeState.hasOverlayPermission,
          hasAdminPermission: nativeState.hasAdminPermission,
          hasUsageStatsPermission: nativeState.hasUsageStatsPermission,
          isIgnoringBatteryOptimizations: nativeState.isIgnoringBatteryOptimizations,
          hasAccessibilityPermission: nativeState.hasAccessibilityPermission,
          canScheduleExact: nativeState.canScheduleExact,
          isLoading: false,
        ));
      } else {
        emit(state.copyWith(
          isLoading: false,
          error: "Failed to load state from native module",
        ));
      }
    } catch (e) {
      emit(state.copyWith(
        isLoading: false,
        error: "Error loading state: $e",
      ));
    }
  }

  /// Refreshes the state (useful when returning from settings)
  Future<void> refresh() async {
    await loadState();
  }

  /// Saves a new schedule to the native layer
  Future<void> saveSchedule(TimeOfDay start, TimeOfDay end) async {
    if (state.isActive) {
      emit(state.copyWith(error: "Cannot edit schedule during an active session."));
      return;
    }
    emit(state.copyWith(isLoading: true));
    try {
      final success = await DetoxManager.scheduleDetox(
        startHour: start.hour,
        startMinute: start.minute,
        endHour: end.hour,
        endMinute: end.minute,
      );
      
      if (success) {
        await loadState(); // Reload to confirm state
      } else {
        emit(state.copyWith(
          isLoading: false,
          error: "Failed to save schedule",
        ));
      }
    } catch (e) {
      emit(state.copyWith(
        isLoading: false,
        error: "Error saving schedule: $e",
      ));
    }
  }

  /// Cancels the current schedule
  Future<void> cancelSchedule() async {
    if (state.isActive) {
      emit(state.copyWith(error: "Cannot cancel schedule during an active session."));
      return;
    }
    emit(state.copyWith(isLoading: true));
    try {
      final success = await DetoxManager.cancelDetox();
      if (success) {
        await loadState();
      } else {
        emit(state.copyWith(
          isLoading: false,
          error: "Failed to cancel schedule",
        ));
      }
    } catch (e) {
      emit(state.copyWith(
        isLoading: false,
        error: "Error canceling schedule: $e",
      ));
    }
  }

  /// Requests the overlay permission
  Future<void> requestOverlayPermission() async {
    await DetoxManager.requestOverlayPermission();
    // We don't refresh immediately because they leave the app to grant it.
    // The AppLifecycleListener will trigger refresh() when they return.
  }

  /// Requests exact alarm permission
  Future<void> requestExactAlarmPermission() async {
    await DetoxManager.requestExactAlarmPermission();
  }

  /// Requests device admin permission
  Future<void> requestAdminPermission() async {
    await DetoxManager.requestAdminPermission();
  }

  /// Requests usage stats permission
  Future<void> requestUsageStatsPermission() async {
    await DetoxManager.requestUsageStatsPermission();
  }

  /// Requests to ignore battery optimizations
  Future<void> requestIgnoreBatteryOptimizations() async {
    await DetoxManager.requestIgnoreBatteryOptimizations();
  }

  /// Requests accessibility service permission
  Future<void> requestAccessibilityPermission() async {
    await DetoxManager.requestAccessibilityPermission();
  }

  void _handleNativeEvent(String event) {
    // When the native session state changes, fetch the complete state
    // to guarantee perfect synchronization.
    loadState();
  }
}
