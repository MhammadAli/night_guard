import 'day_time.dart';

/// Represents a configurable scheduled detox window with weekday selection.
class DetoxScheduleWindow {
  static const List<int> allDays = [1, 2, 3, 4, 5, 6, 7];
  static const List<int> displayDayOrder = [7, 1, 2, 3, 4, 5, 6];
  static const Set<int> weekdaysPreset = {7, 1, 2, 3, 4}; // Sun - Thu
  static const Set<int> weekendsPreset = {5, 6}; // Fri - Sat

  static const List<String> shortDayNames = [
    'Mon',
    'Tue',
    'Wed',
    'Thu',
    'Fri',
    'Sat',
    'Sun',
  ];

  static const List<String> twoLetterDayNames = [
    'Mo',
    'Tu',
    'We',
    'Th',
    'Fr',
    'Sa',
    'Su',
  ];

  final String id;
  final String label;
  final DayTime startTime;
  final DayTime endTime;
  final Set<int> daysOfWeek;
  final bool isEnabled;

  const DetoxScheduleWindow({
    required this.id,
    required this.label,
    required this.startTime,
    required this.endTime,
    this.daysOfWeek = const {1, 2, 3, 4, 5, 6, 7},
    this.isEnabled = true,
  });

  bool get isValid => startTime != endTime && daysOfWeek.isNotEmpty;

  bool get crossesMidnight => startTime.totalMinutes > endTime.totalMinutes;

  int get durationInMinutes {
    final diff = endTime.totalMinutes - startTime.totalMinutes;
    return diff < 0 ? diff + 24 * 60 : diff;
  }

  String get daysSummary {
    final clean = daysOfWeek.where((d) => d >= 1 && d <= 7).toSet();
    if (clean.length == 7) return 'Every day';
    if (clean.length == weekdaysPreset.length &&
        clean.containsAll(weekdaysPreset)) {
      return 'Weekdays';
    }
    if (clean.length == weekendsPreset.length &&
        clean.containsAll(weekendsPreset)) {
      return 'Weekends';
    }
    return displayDayOrder
        .where(clean.contains)
        .map((d) => shortDayNames[d - 1])
        .join(', ');
  }

  DetoxScheduleWindow copyWith({
    String? id,
    String? label,
    DayTime? startTime,
    DayTime? endTime,
    Set<int>? daysOfWeek,
    bool? isEnabled,
  }) {
    return DetoxScheduleWindow(
      id: id ?? this.id,
      label: label ?? this.label,
      startTime: startTime ?? this.startTime,
      endTime: endTime ?? this.endTime,
      daysOfWeek: daysOfWeek ?? this.daysOfWeek,
      isEnabled: isEnabled ?? this.isEnabled,
    );
  }

  Map<String, Object?> toMap() => {
    'id': id,
    'label': label,
    'startHour': startTime.hour,
    'startMinute': startTime.minute,
    'endHour': endTime.hour,
    'endMinute': endTime.minute,
    'daysOfWeek': (daysOfWeek.toList()..sort()),
    'isEnabled': isEnabled,
  };

  factory DetoxScheduleWindow.fromMap(Map<Object?, Object?> map) {
    final rawDays = map['daysOfWeek'] as List<Object?>?;
    final days =
        rawDays
            ?.map((e) => (e as num?)?.toInt())
            .whereType<int>()
            .where((d) => d >= 1 && d <= 7)
            .toSet() ??
        allDays.toSet();
    return DetoxScheduleWindow(
      id: map['id'] as String? ?? 'default',
      label: map['label'] as String? ?? 'Detox Window',
      startTime: DayTime(
        hour: (map['startHour'] as num?)?.toInt() ?? 22,
        minute: (map['startMinute'] as num?)?.toInt() ?? 0,
      ),
      endTime: DayTime(
        hour: (map['endHour'] as num?)?.toInt() ?? 7,
        minute: (map['endMinute'] as num?)?.toInt() ?? 0,
      ),
      daysOfWeek: days.isEmpty ? allDays.toSet() : days,
      isEnabled: map['isEnabled'] as bool? ?? true,
    );
  }

  @override
  bool operator ==(Object other) {
    if (identical(this, other)) return true;
    if (other is! DetoxScheduleWindow ||
        other.id != id ||
        other.label != label ||
        other.startTime != startTime ||
        other.endTime != endTime ||
        other.isEnabled != isEnabled ||
        other.daysOfWeek.length != daysOfWeek.length) {
      return false;
    }
    return daysOfWeek.containsAll(other.daysOfWeek);
  }

  @override
  int get hashCode => Object.hash(
    id,
    label,
    startTime,
    endTime,
    isEnabled,
    Object.hashAllUnordered(daysOfWeek),
  );
}
