import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../../../core/theme/night_guard_colors.dart';
import '../../../core/utils/time_formatter.dart';
import '../../../core/widgets/info_banner.dart';
import '../../../domain/entities/day_time.dart';
import '../../../domain/entities/detox_schedule.dart';
import '../../cubit/detox_cubit.dart';
import '../../cubit/detox_state.dart';
import 'widgets/time_selector_card.dart';

/// Screen for configuring or deleting the daily detox window.
class ScheduleScreen extends StatefulWidget {
  const ScheduleScreen({super.key});

  @override
  State<ScheduleScreen> createState() => _ScheduleScreenState();
}

class _ScheduleScreenState extends State<ScheduleScreen> {
  late DayTime _startTime;
  late DayTime _endTime;

  @override
  void initState() {
    super.initState();
    final cubit = context.read<DetoxCubit>();
    final schedule = cubit.state.status.schedule;
    _startTime = schedule.startTime;
    _endTime = schedule.endTime;
    cubit.clearError();
  }

  Future<void> _selectTime({required bool isStart}) async {
    final initial = TimeFormatter.toTimeOfDay(isStart ? _startTime : _endTime);
    final selected = await showTimePicker(
      context: context,
      initialTime: initial,
    );
    if (selected == null || !mounted) return;

    setState(() {
      final dayTime = TimeFormatter.fromTimeOfDay(selected);
      if (isStart) {
        _startTime = dayTime;
      } else {
        _endTime = dayTime;
      }
    });
  }

  Future<void> _saveSchedule(DetoxSchedule preview) async {
    if (!preview.isValid) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: const Text('Start time and end time cannot be identical.'),
          backgroundColor: NightGuardColors.crimson,
          behavior: SnackBarBehavior.floating,
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(12),
          ),
        ),
      );
      return;
    }

    final ok = await context.read<DetoxCubit>().saveSchedule(
      _startTime,
      _endTime,
    );
    if (ok && mounted) Navigator.pop(context);
  }

  Future<void> _deleteSchedule() async {
    final ok = await context.read<DetoxCubit>().cancelSchedule();
    if (ok && mounted) Navigator.pop(context);
  }

  @override
  Widget build(BuildContext context) {
    final preview = DetoxSchedule(
      startTime: _startTime,
      endTime: _endTime,
      isScheduled: true,
      isActive: false,
    );
    final durationLabel = TimeFormatter.formatDurationMinutes(
      preview.durationInMinutes,
    );
    final summaryText = !preview.isValid
        ? 'Start and end times cannot be identical'
        : preview.crossesMidnight
        ? 'Overnight lockdown • $durationLabel'
        : 'Same-day lockdown • $durationLabel';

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
            child: Padding(
              padding: const EdgeInsets.fromLTRB(20, 8, 20, 24),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  const Text(
                    'Daily Detox Window',
                    style: TextStyle(
                      fontSize: 22,
                      fontWeight: FontWeight.w800,
                      color: NightGuardColors.textPrimary,
                      letterSpacing: -0.3,
                    ),
                  ),
                  const SizedBox(height: 6),
                  const Text(
                    'Set the times you want your device to be locked down every day.',
                    style: TextStyle(
                      fontSize: 14,
                      color: NightGuardColors.textSecondary,
                      height: 1.4,
                    ),
                  ),
                  const SizedBox(height: 24),
                  Row(
                    children: [
                      Expanded(
                        child: TimeSelectorCard(
                          title: 'Starts',
                          time: _startTime,
                          icon: Icons.nightlight_round,
                          color: NightGuardColors.indigoSoft,
                          onTap: () => _selectTime(isStart: true),
                        ),
                      ),
                      const SizedBox(width: 14),
                      Expanded(
                        child: TimeSelectorCard(
                          title: 'Ends',
                          time: _endTime,
                          icon: Icons.wb_sunny_rounded,
                          color: NightGuardColors.gold,
                          onTap: () => _selectTime(isStart: false),
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 16),
                  InfoBanner(
                    message: summaryText,
                    icon: preview.isValid
                        ? Icons.timelapse_rounded
                        : Icons.error_outline_rounded,
                    accentColor: preview.isValid
                        ? NightGuardColors.gold
                        : NightGuardColors.crimson,
                    isAlert: !preview.isValid,
                  ),
                  const Spacer(),
                  if (state.errorMessage != null) ...[
                    InfoBanner(
                      message: state.errorMessage!,
                      accentColor: NightGuardColors.crimson,
                      isAlert: true,
                    ),
                    const SizedBox(height: 16),
                  ],
                  FilledButton(
                    onPressed: isBusy ? null : () => _saveSchedule(preview),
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
                    const SizedBox(height: 12),
                    OutlinedButton(
                      onPressed: isBusy ? null : _deleteSchedule,
                      style: OutlinedButton.styleFrom(
                        padding: const EdgeInsets.symmetric(vertical: 16),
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
          );
        },
      ),
    );
  }
}
