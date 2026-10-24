import 'package:flutter/material.dart';

class DetoxCubitState {
  final bool isScheduled;
  final bool isActive;
  final TimeOfDay startTime;
  final TimeOfDay endTime;
  final bool hasOverlayPermission;
  final bool hasAdminPermission;
  final bool hasUsageStatsPermission;
  final bool isIgnoringBatteryOptimizations;
  final bool hasAccessibilityPermission;
  final bool canScheduleExact;
  final bool isLoading;
  final String? error;

  const DetoxCubitState({
    this.isScheduled = false,
    this.isActive = false,
    this.startTime = const TimeOfDay(hour: 22, minute: 0), // Default 10 PM
    this.endTime = const TimeOfDay(hour: 7, minute: 0),   // Default 7 AM
    this.hasOverlayPermission = false,
    this.hasAdminPermission = false,
    this.hasUsageStatsPermission = false,
    this.isIgnoringBatteryOptimizations = false,
    this.hasAccessibilityPermission = false,
    this.canScheduleExact = true,
    this.isLoading = true,
    this.error,
  });

  DetoxCubitState copyWith({
    bool? isScheduled,
    bool? isActive,
    TimeOfDay? startTime,
    TimeOfDay? endTime,
    bool? hasOverlayPermission,
    bool? hasAdminPermission,
    bool? hasUsageStatsPermission,
    bool? isIgnoringBatteryOptimizations,
    bool? hasAccessibilityPermission,
    bool? canScheduleExact,
    bool? isLoading,
    String? error,
  }) {
    return DetoxCubitState(
      isScheduled: isScheduled ?? this.isScheduled,
      isActive: isActive ?? this.isActive,
      startTime: startTime ?? this.startTime,
      endTime: endTime ?? this.endTime,
      hasOverlayPermission: hasOverlayPermission ?? this.hasOverlayPermission,
      hasAdminPermission: hasAdminPermission ?? this.hasAdminPermission,
      hasUsageStatsPermission: hasUsageStatsPermission ?? this.hasUsageStatsPermission,
      isIgnoringBatteryOptimizations: isIgnoringBatteryOptimizations ?? this.isIgnoringBatteryOptimizations,
      hasAccessibilityPermission: hasAccessibilityPermission ?? this.hasAccessibilityPermission,
      canScheduleExact: canScheduleExact ?? this.canScheduleExact,
      isLoading: isLoading ?? this.isLoading,
      error: error, // explicitly pass or let it clear if null not passed
    );
  }

  /// Helper to clear errors
  DetoxCubitState clearError() {
    return DetoxCubitState(
      isScheduled: isScheduled,
      isActive: isActive,
      startTime: startTime,
      endTime: endTime,
      hasOverlayPermission: hasOverlayPermission,
      hasAdminPermission: hasAdminPermission,
      hasUsageStatsPermission: hasUsageStatsPermission,
      isIgnoringBatteryOptimizations: isIgnoringBatteryOptimizations,
      hasAccessibilityPermission: hasAccessibilityPermission,
      canScheduleExact: canScheduleExact,
      isLoading: isLoading,
      error: null,
    );
  }

  @override
  bool operator ==(Object other) {
    if (identical(this, other)) return true;
  
    return other is DetoxCubitState &&
      other.isScheduled == isScheduled &&
      other.isActive == isActive &&
      other.startTime == startTime &&
      other.endTime == endTime &&
      other.hasOverlayPermission == hasOverlayPermission &&
      other.hasAdminPermission == hasAdminPermission &&
      other.hasUsageStatsPermission == hasUsageStatsPermission &&
      other.isIgnoringBatteryOptimizations == isIgnoringBatteryOptimizations &&
      other.hasAccessibilityPermission == hasAccessibilityPermission &&
      other.canScheduleExact == canScheduleExact &&
      other.isLoading == isLoading &&
      other.error == error;
  }

  @override
  int get hashCode {
    return isScheduled.hashCode ^
      isActive.hashCode ^
      startTime.hashCode ^
      endTime.hashCode ^
      hasOverlayPermission.hashCode ^
      hasAdminPermission.hashCode ^
      hasUsageStatsPermission.hashCode ^
      isIgnoringBatteryOptimizations.hashCode ^
      hasAccessibilityPermission.hashCode ^
      canScheduleExact.hashCode ^
      isLoading.hashCode ^
      error.hashCode;
  }
}
