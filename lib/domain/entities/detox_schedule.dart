import 'day_time.dart';

/// Represents the user's daily detox lockdown schedule and active state.
class DetoxSchedule {
  final DayTime startTime;
  final DayTime endTime;
  final bool isScheduled;
  final bool isActive;

  const DetoxSchedule({
    required this.startTime,
    required this.endTime,
    required this.isScheduled,
    required this.isActive,
  });

  const DetoxSchedule.initial()
    : startTime = const DayTime(hour: 22, minute: 0),
      endTime = const DayTime(hour: 7, minute: 0),
      isScheduled = false,
      isActive = false;

  bool get isValid => startTime != endTime;

  bool get crossesMidnight => startTime.totalMinutes > endTime.totalMinutes;

  int get durationInMinutes {
    final diff = endTime.totalMinutes - startTime.totalMinutes;
    return diff < 0 ? diff + 24 * 60 : diff;
  }

  DetoxSchedule copyWith({
    DayTime? startTime,
    DayTime? endTime,
    bool? isScheduled,
    bool? isActive,
  }) {
    return DetoxSchedule(
      startTime: startTime ?? this.startTime,
      endTime: endTime ?? this.endTime,
      isScheduled: isScheduled ?? this.isScheduled,
      isActive: isActive ?? this.isActive,
    );
  }

  @override
  bool operator ==(Object other) {
    if (identical(this, other)) return true;
    return other is DetoxSchedule &&
        other.startTime == startTime &&
        other.endTime == endTime &&
        other.isScheduled == isScheduled &&
        other.isActive == isActive;
  }

  @override
  int get hashCode => Object.hash(startTime, endTime, isScheduled, isActive);
}
