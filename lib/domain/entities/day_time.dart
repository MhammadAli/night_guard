/// Immutable time-of-day value object in pure Dart.
class DayTime {
  final int hour;
  final int minute;

  const DayTime({required this.hour, required this.minute});

  int get totalMinutes => hour * 60 + minute;

  @override
  bool operator ==(Object other) {
    if (identical(this, other)) return true;
    return other is DayTime && other.hour == hour && other.minute == minute;
  }

  @override
  int get hashCode => Object.hash(hour, minute);
}
