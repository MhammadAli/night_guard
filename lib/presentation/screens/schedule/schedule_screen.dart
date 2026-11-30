import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../../../core/theme/night_guard_colors.dart';
import '../../../core/utils/time_formatter.dart';
import '../../../core/widgets/info_banner.dart';
import '../../../core/widgets/surface_card.dart';
import '../../../domain/entities/day_time.dart';
import '../../../domain/entities/detox_schedule_window.dart';
import '../../cubit/detox_cubit.dart';
import '../../cubit/detox_state.dart';
import 'widgets/time_selector_card.dart';

/// Screen for configuring Quick Focus locks and multiple flexible detox schedule windows.
class ScheduleScreen extends StatefulWidget {
  const ScheduleScreen({super.key});

  @override
  State<ScheduleScreen> createState() => _ScheduleScreenState();
}

class _ScheduleScreenState extends State<ScheduleScreen> {
  late List<DetoxScheduleWindow> _windows;

  @override
  void initState() {
    super.initState();
    final cubit = context.read<DetoxCubit>();
    final status = cubit.state.status;
    if (status.scheduleWindows.isNotEmpty) {
      _windows = List<DetoxScheduleWindow>.from(status.scheduleWindows);
    } else {
      _windows = [
        DetoxScheduleWindow(
          id: 'default_daily',
          label: 'Bedtime Detox',
          startTime: status.schedule.startTime,
          endTime: status.schedule.endTime,
          daysOfWeek: DetoxScheduleWindow.allDays.toSet(),
          isEnabled: true,
        ),
      ];
    }
    cubit.clearError();
  }

  Future<void> _selectTime(int index, {required bool isStart}) async {
    final current = _windows[index];
    final initial = TimeFormatter.toTimeOfDay(
      isStart ? current.startTime : current.endTime,
    );
    final selected = await showTimePicker(
      context: context,
      initialTime: initial,
    );
    if (selected == null || !mounted) return;

    final dayTime = TimeFormatter.fromTimeOfDay(selected);
    setState(() {
      _windows[index] = isStart
          ? current.copyWith(startTime: dayTime)
          : current.copyWith(endTime: dayTime);
    });
  }

  void _toggleDay(int index, int day) {
    final current = _windows[index];
    final updated = Set<int>.from(current.daysOfWeek);
    if (updated.contains(day)) {
      if (updated.length > 1) updated.remove(day);
    } else {
      updated.add(day);
    }
    setState(() {
      _windows[index] = current.copyWith(daysOfWeek: updated);
    });
  }

  void _applyDayPreset(int index, Set<int> preset) {
    setState(() {
      _windows[index] = _windows[index].copyWith(daysOfWeek: preset);
    });
  }

  void _addWindow() {
    setState(() {
      final n = _windows.length + 1;
      _windows.add(
        DetoxScheduleWindow(
          id: 'win_${DateTime.now().millisecondsSinceEpoch}_$n',
          label: 'Focus Window $n',
          startTime: const DayTime(hour: 13, minute: 0),
          endTime: const DayTime(hour: 15, minute: 0),
          daysOfWeek: DetoxScheduleWindow.weekdaysPreset,
          isEnabled: true,
        ),
      );
    });
  }

  void _removeWindow(int index) {
    if (_windows.length <= 1) return;
    setState(() {
      _windows.removeAt(index);
    });
  }

  Future<void> _renameWindow(int index) async {
    final controller = TextEditingController(text: _windows[index].label);
    final updatedLabel = await showDialog<String>(
      context: context,
      builder: (ctx) => AlertDialog(
        backgroundColor: NightGuardColors.surface,
        title: const Text('Window Label'),
        content: TextField(
          controller: controller,
          autofocus: true,
          maxLength: 32,
          decoration: const InputDecoration(hintText: 'e.g. Bedtime, Work Focus'),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(ctx, controller.text.trim()),
            child: const Text('Save'),
          ),
        ],
      ),
    );
    controller.dispose();
    if (updatedLabel != null && updatedLabel.isNotEmpty && mounted) {
      setState(() {
        _windows[index] = _windows[index].copyWith(label: updatedLabel);
      });
    }
  }

  Future<void> _startQuickFocus(int minutes) async {
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        backgroundColor: NightGuardColors.surface,
        title: Text('Start $minutes-Minute Quick Lock?'),
        content: Text(
          'Your device will lock down immediately for $minutes minutes and cannot be unlocked early.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(ctx, true),
            child: const Text('Lock Now'),
          ),
        ],
      ),
    );
    if (confirmed != true || !mounted) return;
    final ok = await context.read<DetoxCubit>().startQuickFocus(minutes);
    if (ok && mounted) Navigator.pop(context);
  }

  Future<void> _saveSchedules() async {
    final invalid = _windows.any((w) => !w.isValid);
    if (invalid) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: const Text(
            'Every window must have different start and end times and at least one day.',
          ),
          backgroundColor: NightGuardColors.crimson,
          behavior: SnackBarBehavior.floating,
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(12),
          ),
        ),
      );
      return;
    }

    final cubit = context.read<DetoxCubit>();
    bool ok;
    if (_windows.length == 1 &&
        _windows.first.isEnabled &&
        _windows.first.daysOfWeek.length == 7) {
      ok = await cubit.saveSchedule(
        _windows.first.startTime,
        _windows.first.endTime,
      );
    } else {
      ok = await cubit.saveScheduleWindows(_windows);
    }
    if (ok && mounted) Navigator.pop(context);
  }

  Future<void> _deleteSchedule() async {
    final ok = await context.read<DetoxCubit>().cancelSchedule();
    if (ok && mounted) Navigator.pop(context);
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text(
          'Configure Schedule',
          style: TextStyle(fontWeight: FontWeight.w700),
        ),
      ),
      body: BlocBuilder<DetoxCubit, DetoxState>(
        builder: (context, state) {
          final isBusy = state.isSubmitting;
          return SafeArea(
            child: Column(
              children: [
                Expanded(
                  child: SingleChildScrollView(
                    padding: const EdgeInsets.fromLTRB(20, 8, 20, 16),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.stretch,
                      children: [
                        SurfaceCard(
                          padding: const EdgeInsets.all(16),
                          borderRadius: 20,
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              const Row(
                                children: [
                                  Icon(
                                    Icons.bolt_rounded,
                                    size: 18,
                                    color: NightGuardColors.gold,
                                  ),
                                  SizedBox(width: 6),
                                  Text(
                                    'Instant Focus Lock',
                                    style: TextStyle(
                                      fontSize: 15,
                                      fontWeight: FontWeight.w700,
                                      color: NightGuardColors.textPrimary,
                                    ),
                                  ),
                                ],
                              ),
                              const SizedBox(height: 6),
                              const Text(
                                'Lock distractions right now for a short focus sprint.',
                                style: TextStyle(
                                  fontSize: 12.5,
                                  color: NightGuardColors.textSecondary,
                                ),
                              ),
                              const SizedBox(height: 12),
                              Wrap(
                                spacing: 10,
                                children: [
                                  ActionChip(
                                    label: const Text('5 min'),
                                    onPressed: isBusy
                                        ? null
                                        : () => _startQuickFocus(5),
                                  ),
                                  ActionChip(
                                    label: const Text('15 min'),
                                    onPressed: isBusy
                                        ? null
                                        : () => _startQuickFocus(15),
                                  ),
                                  ActionChip(
                                    label: const Text('30 min'),
                                    onPressed: isBusy
                                        ? null
                                        : () => _startQuickFocus(30),
                                  ),
                                  ActionChip(
                                    label: const Text('1 hour'),
                                    onPressed: isBusy
                                        ? null
                                        : () => _startQuickFocus(60),
                                  ),
                                ],
                              ),
                            ],
                          ),
                        ),
                        const SizedBox(height: 20),
                        Row(
                          children: [
                            const Expanded(
                              child: Text(
                                'Scheduled Windows',
                                style: TextStyle(
                                  fontSize: 18,
                                  fontWeight: FontWeight.w800,
                                  color: NightGuardColors.textPrimary,
                                ),
                              ),
                            ),
                            TextButton.icon(
                              onPressed: isBusy ? null : _addWindow,
                              icon: const Icon(Icons.add_rounded, size: 18),
                              label: const Text('Add Window'),
                            ),
                          ],
                        ),
                        const SizedBox(height: 10),
                        for (var i = 0; i < _windows.length; i++) ...[
                          if (i > 0) const SizedBox(height: 14),
                          _WindowEditorCard(
                            window: _windows[i],
                            canDelete: _windows.length > 1,
                            onRename: () => _renameWindow(i),
                            onToggleEnabled: (val) {
                              setState(() {
                                _windows[i] = _windows[i].copyWith(
                                  isEnabled: val,
                                );
                              });
                            },
                            onDelete: () => _removeWindow(i),
                            onSelectStart: () => _selectTime(i, isStart: true),
                            onSelectEnd: () => _selectTime(i, isStart: false),
                            onToggleDay: (day) => _toggleDay(i, day),
                            onPreset: (preset) => _applyDayPreset(i, preset),
                          ),
                        ],
                      ],
                    ),
                  ),
                ),
                Padding(
                  padding: const EdgeInsets.fromLTRB(20, 8, 20, 20),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      if (state.errorMessage != null) ...[
                        InfoBanner(
                          message: state.errorMessage!,
                          accentColor: NightGuardColors.crimson,
                          isAlert: true,
                        ),
                        const SizedBox(height: 12),
                      ],
                      FilledButton(
                        onPressed: isBusy ? null : _saveSchedules,
                        style: FilledButton.styleFrom(
                          padding: const EdgeInsets.symmetric(vertical: 16),
                        ),
                        child: const Text(
                          'Save Schedule',
                          style: TextStyle(
                            fontSize: 16,
                            fontWeight: FontWeight.w700,
                          ),
                        ),
                      ),
                      if (state.status.schedule.isScheduled) ...[
                        const SizedBox(height: 10),
                        OutlinedButton(
                          onPressed: isBusy ? null : _deleteSchedule,
                          style: OutlinedButton.styleFrom(
                            padding: const EdgeInsets.symmetric(vertical: 15),
                            foregroundColor: NightGuardColors.crimson,
                            side: BorderSide(
                              color: NightGuardColors.crimson.withValues(
                                alpha: 0.45,
                              ),
                            ),
                          ),
                          child: const Text(
                            'Delete Schedule',
                            style: TextStyle(
                              fontSize: 16,
                              fontWeight: FontWeight.w700,
                            ),
                          ),
                        ),
                      ],
                    ],
                  ),
                ),
              ],
            ),
          );
        },
      ),
    );
  }
}

class _WindowEditorCard extends StatelessWidget {
  final DetoxScheduleWindow window;
  final bool canDelete;
  final VoidCallback onRename;
  final ValueChanged<bool> onToggleEnabled;
  final VoidCallback onDelete;
  final VoidCallback onSelectStart;
  final VoidCallback onSelectEnd;
  final ValueChanged<int> onToggleDay;
  final ValueChanged<Set<int>> onPreset;

  const _WindowEditorCard({
    required this.window,
    required this.canDelete,
    required this.onRename,
    required this.onToggleEnabled,
    required this.onDelete,
    required this.onSelectStart,
    required this.onSelectEnd,
    required this.onToggleDay,
    required this.onPreset,
  });

  @override
  Widget build(BuildContext context) {
    final durationLabel = TimeFormatter.formatDurationMinutes(
      window.durationInMinutes,
    );
    final summaryText = !window.isValid
        ? 'Start and end times cannot be identical'
        : window.crossesMidnight
        ? 'Overnight • $durationLabel • ${window.daysSummary}'
        : 'Same-day • $durationLabel • ${window.daysSummary}';

    return SurfaceCard(
      padding: const EdgeInsets.all(16),
      borderRadius: 20,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Row(
            children: [
              Expanded(
                child: InkWell(
                  onTap: onRename,
                  borderRadius: BorderRadius.circular(8),
                  child: Row(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      Flexible(
                        child: Text(
                          window.label,
                          style: const TextStyle(
                            fontSize: 15.5,
                            fontWeight: FontWeight.w700,
                            color: NightGuardColors.textPrimary,
                          ),
                        ),
                      ),
                      const SizedBox(width: 6),
                      const Icon(
                        Icons.edit_outlined,
                        size: 15,
                        color: NightGuardColors.textMuted,
                      ),
                    ],
                  ),
                ),
              ),
              Switch(
                value: window.isEnabled,
                onChanged: onToggleEnabled,
                activeThumbColor: NightGuardColors.textPrimary,
                activeTrackColor: NightGuardColors.indigo,
              ),
              if (canDelete)
                IconButton(
                  onPressed: onDelete,
                  icon: const Icon(
                    Icons.delete_outline_rounded,
                    color: NightGuardColors.crimson,
                  ),
                ),
            ],
          ),
          const SizedBox(height: 12),
          Row(
            children: [
              Expanded(
                child: TimeSelectorCard(
                  title: 'Starts',
                  time: window.startTime,
                  icon: Icons.nightlight_round,
                  color: NightGuardColors.indigoSoft,
                  onTap: onSelectStart,
                ),
              ),
              const SizedBox(width: 12),
              Expanded(
                child: TimeSelectorCard(
                  title: 'Ends',
                  time: window.endTime,
                  icon: Icons.wb_sunny_rounded,
                  color: NightGuardColors.gold,
                  onTap: onSelectEnd,
                ),
              ),
            ],
          ),
          const SizedBox(height: 14),
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              for (final d in DetoxScheduleWindow.displayDayOrder)
                GestureDetector(
                  onTap: () => onToggleDay(d),
                  child: CircleAvatar(
                    radius: 17,
                    backgroundColor: window.daysOfWeek.contains(d)
                        ? NightGuardColors.indigo
                        : NightGuardColors.canvas,
                    child: Text(
                      DetoxScheduleWindow.twoLetterDayNames[d - 1],
                      style: TextStyle(
                        fontSize: 11.5,
                        fontWeight: FontWeight.w700,
                        color: window.daysOfWeek.contains(d)
                            ? NightGuardColors.textPrimary
                            : NightGuardColors.textMuted,
                      ),
                    ),
                  ),
                ),
            ],
          ),
          const SizedBox(height: 10),
          Wrap(
            spacing: 8,
            children: [
              ActionChip(
                label: const Text('Every day'),
                onPressed: () => onPreset({1, 2, 3, 4, 5, 6, 7}),
              ),
              ActionChip(
                label: const Text('Weekdays'),
                onPressed: () => onPreset(DetoxScheduleWindow.weekdaysPreset),
              ),
              ActionChip(
                label: const Text('Weekends'),
                onPressed: () => onPreset(DetoxScheduleWindow.weekendsPreset),
              ),
            ],
          ),
          const SizedBox(height: 10),
          InfoBanner(
            message: summaryText,
            icon: window.isValid
                ? Icons.timelapse_rounded
                : Icons.error_outline_rounded,
            accentColor: window.isValid
                ? NightGuardColors.gold
                : NightGuardColors.crimson,
            isAlert: !window.isValid,
          ),
        ],
      ),
    );
  }
}
