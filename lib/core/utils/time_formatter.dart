import 'package:flutter/material.dart';
import '../../domain/entities/day_time.dart';

/// UI helpers for converting and formatting domain [DayTime] and durations.
class TimeFormatter {
  TimeFormatter._();

  static TimeOfDay toTimeOfDay(DayTime time) =>
      TimeOfDay(hour: time.hour, minute: time.minute);

  static DayTime fromTimeOfDay(TimeOfDay time) =>
      DayTime(hour: time.hour, minute: time.minute);

  static String formatDayTime(BuildContext context, DayTime time) =>
      toTimeOfDay(time).format(context);

  static String formatDurationMinutes(int totalMinutes) {
    if (totalMinutes <= 0) return '0m';
    final hours = totalMinutes ~/ 60;
    final mins = totalMinutes % 60;
    if (hours > 0 && mins > 0) return '${hours}h ${mins}m';
    if (hours > 0) return '${hours}h';
    return '${mins}m';
  }

  static String formatRemainingCooldown(int unlockAtMillis, {DateTime? now}) {
    final currentMs = (now ?? DateTime.now()).millisecondsSinceEpoch;
    final remainingMs = unlockAtMillis - currentMs;
    if (remainingMs <= 0) return '< 1m';
    final totalMinutes = (remainingMs / 60000).ceil();
    if (totalMinutes < 1) return '< 1m';
    final hours = totalMinutes ~/ 60;
    final mins = totalMinutes % 60;
    if (hours > 0 && mins > 0) return '${hours}h ${mins}m';
    if (hours > 0) return '${hours}h';
    return '${mins}m';
  }
}
