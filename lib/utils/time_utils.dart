import 'package:flutter/material.dart';

class TimeUtils {
  /// Calculates the next expected start DateTime from the current time.
  static DateTime getNextStartTime(TimeOfDay startTime) {
    final now = DateTime.now();
    var nextStart = DateTime(now.year, now.month, now.day, startTime.hour, startTime.minute);

    // If it's already past this time today, it starts tomorrow
    if (now.isAfter(nextStart)) {
      nextStart = nextStart.add(const Duration(days: 1));
    }
    return nextStart;
  }

  /// Calculates the expected end DateTime of the *currently active* session.
  /// If the session crosses midnight (e.g., 22:00 to 07:00), 
  /// and we are currently at 23:00, the end time is tomorrow at 07:00.
  /// If we are at 02:00, the end time is today at 07:00.
  static DateTime getActiveEndTime(TimeOfDay startTime, TimeOfDay endTime) {
    final now = DateTime.now();
    
    // The naive end time for "today"
    var end = DateTime(now.year, now.month, now.day, endTime.hour, endTime.minute);
    
    // Does the session cross midnight?
    final crossesMidnight = (startTime.hour > endTime.hour) || 
                            (startTime.hour == endTime.hour && startTime.minute > endTime.minute);
    
    if (crossesMidnight) {
      // If we are before the end time (e.g. 02:00), then end is today.
      // If we are after the start time (e.g. 23:00), then end is tomorrow.
      if (now.hour > endTime.hour || (now.hour == endTime.hour && now.minute >= endTime.minute)) {
         // We are in the evening part of the crossing session
         end = end.add(const Duration(days: 1));
      }
    } else {
      // Doesn't cross midnight (e.g. 10:00 to 14:00)
      // If it's past the end time today, the next end time is tomorrow.
      if (now.isAfter(end)) {
        end = end.add(const Duration(days: 1));
      }
    }
    
    return end;
  }
  
  /// Format duration to HH:MM:SS or MM:SS
  static String formatDuration(Duration duration) {
    if (duration.isNegative) return "00:00:00";
    
    String twoDigits(int n) => n.toString().padLeft(2, "0");
    String twoDigitMinutes = twoDigits(duration.inMinutes.remainder(60));
    String twoDigitSeconds = twoDigits(duration.inSeconds.remainder(60));
    
    if (duration.inHours > 0) {
      return "${twoDigits(duration.inHours)}:$twoDigitMinutes:$twoDigitSeconds";
    }
    return "$twoDigitMinutes:$twoDigitSeconds";
  }
  
  /// Format TimeOfDay to simple localized string (e.g. 10:00 PM)
  static String formatTime(BuildContext context, TimeOfDay time) {
    return time.format(context);
  }

  /// Computes a human-readable window duration (e.g. "9h", "8h 30m") between [start] and [end].
  static String formatWindowDuration(TimeOfDay start, TimeOfDay end) {
    final startMin = start.hour * 60 + start.minute;
    final endMin = end.hour * 60 + end.minute;
    var diff = endMin - startMin;
    if (diff < 0) diff += 24 * 60;
    if (diff == 0) return '0m';
    final hours = diff ~/ 60;
    final mins = diff % 60;
    if (hours > 0 && mins > 0) return '${hours}h ${mins}m';
    if (hours > 0) return '${hours}h';
    return '${mins}m';
  }
}
