import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../cubit/detox_cubit.dart';
import '../cubit/detox_state.dart';
import '../theme/night_guard_theme.dart';
import '../utils/time_utils.dart';

class ScheduleScreen extends StatefulWidget {
  const ScheduleScreen({super.key});

  @override
  State<ScheduleScreen> createState() => _ScheduleScreenState();
}

class _ScheduleScreenState extends State<ScheduleScreen> {
  late TimeOfDay _startTime;
  late TimeOfDay _endTime;

  @override
  void initState() {
    super.initState();
    final state = context.read<DetoxCubit>().state;
    _startTime = state.startTime;
    _endTime = state.endTime;
  }

  Future<void> _selectTime(bool isStart) async {
    final initialTime = isStart ? _startTime : _endTime;
    final selectedTime = await showTimePicker(
      context: context,
      initialTime: initialTime,
    );

    if (selectedTime != null && mounted) {
      setState(() {
        if (isStart) {
          _startTime = selectedTime;
        } else {
          _endTime = selectedTime;
        }
      });
    }
  }

  void _saveSchedule() {
    if (_startTime.hour == _endTime.hour && _startTime.minute == _endTime.minute) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: const Text('Start time and end time cannot be identical.'),
          backgroundColor: NightGuardColors.crimson,
          behavior: SnackBarBehavior.floating,
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
        ),
      );
      return;
    }

    context.read<DetoxCubit>().saveSchedule(_startTime, _endTime);
    Navigator.pop(context);
  }

  void _deleteSchedule() {
    context.read<DetoxCubit>().cancelSchedule();
    Navigator.pop(context);
  }

  @override
  Widget build(BuildContext context) {
    final isSameTime = _startTime.hour == _endTime.hour && _startTime.minute == _endTime.minute;
    final startMin = _startTime.hour * 60 + _startTime.minute;
    final endMin = _endTime.hour * 60 + _endTime.minute;
    final crossesMidnight = startMin > endMin;
    final durationLabel = TimeUtils.formatWindowDuration(_startTime, _endTime);

    return Scaffold(
      appBar: AppBar(
        title: const Text('Configure Schedule', style: TextStyle(fontWeight: FontWeight.w700)),
      ),
      body: BlocBuilder<DetoxCubit, DetoxCubitState>(
        builder: (context, state) {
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
                    style: TextStyle(fontSize: 14, color: NightGuardColors.textSecondary, height: 1.4),
                  ),
                  const SizedBox(height: 24),
                  Row(
                    children: [
                      Expanded(
                        child: _TimeSelectorCard(
                          title: 'Starts',
                          time: _startTime,
                          icon: Icons.nightlight_round,
                          color: NightGuardColors.indigoSoft,
                          onTap: () => _selectTime(true),
                        ),
                      ),
                      const SizedBox(width: 14),
                      Expanded(
                        child: _TimeSelectorCard(
                          title: 'Ends',
                          time: _endTime,
                          icon: Icons.wb_sunny_rounded,
                          color: NightGuardColors.gold,
                          onTap: () => _selectTime(false),
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 16),
                  Container(
                    padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
                    decoration: BoxDecoration(
                      color: isSameTime
                          ? NightGuardColors.crimson.withValues(alpha: 0.1)
                          : NightGuardColors.surface,
                      borderRadius: BorderRadius.circular(16),
                      border: Border.all(
                        color: isSameTime
                            ? NightGuardColors.crimson.withValues(alpha: 0.45)
                            : NightGuardColors.border,
                      ),
                    ),
                    child: Row(
                      children: [
                        Icon(
                          isSameTime ? Icons.error_outline_rounded : Icons.timelapse_rounded,
                          size: 20,
                          color: isSameTime ? NightGuardColors.crimson : NightGuardColors.gold,
                        ),
                        const SizedBox(width: 10),
                        Expanded(
                          child: Text(
                            isSameTime
                                ? 'Start and end times cannot be identical'
                                : crossesMidnight
                                    ? 'Overnight lockdown • $durationLabel'
                                    : 'Same-day lockdown • $durationLabel',
                            style: TextStyle(
                              fontSize: 13.5,
                              fontWeight: FontWeight.w600,
                              color: isSameTime
                                  ? NightGuardColors.crimson
                                  : NightGuardColors.textPrimary,
                            ),
                          ),
                        ),
                      ],
                    ),
                  ),
                  const Spacer(),
                  if (state.error != null)
                    Padding(
                      padding: const EdgeInsets.only(bottom: 16),
                      child: Container(
                        padding: const EdgeInsets.all(14),
                        decoration: BoxDecoration(
                          color: NightGuardColors.crimson.withValues(alpha: 0.12),
                          borderRadius: BorderRadius.circular(14),
                          border: Border.all(color: NightGuardColors.crimson.withValues(alpha: 0.4)),
                        ),
                        child: Text(
                          state.error!,
                          style: const TextStyle(color: NightGuardColors.crimson, fontSize: 13.5),
                          textAlign: TextAlign.center,
                        ),
                      ),
                    ),
                  FilledButton(
                    onPressed: _saveSchedule,
                    style: FilledButton.styleFrom(padding: const EdgeInsets.symmetric(vertical: 16)),
                    child: const Text(
                      'Save Schedule',
                      style: TextStyle(fontSize: 16, fontWeight: FontWeight.w700),
                    ),
                  ),
                  if (state.isScheduled) ...[
                    const SizedBox(height: 12),
                    OutlinedButton(
                      onPressed: _deleteSchedule,
                      style: OutlinedButton.styleFrom(
                        padding: const EdgeInsets.symmetric(vertical: 16),
                        foregroundColor: NightGuardColors.crimson,
                        side: BorderSide(color: NightGuardColors.crimson.withValues(alpha: 0.45)),
                      ),
                      child: const Text(
                        'Delete Schedule',
                        style: TextStyle(fontSize: 16, fontWeight: FontWeight.w700),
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

class _TimeSelectorCard extends StatelessWidget {
  final String title;
  final TimeOfDay time;
  final IconData icon;
  final Color color;
  final VoidCallback onTap;

  const _TimeSelectorCard({
    required this.title,
    required this.time,
    required this.icon,
    required this.color,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(20),
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 22),
        decoration: BoxDecoration(
          color: NightGuardColors.surface,
          borderRadius: BorderRadius.circular(20),
          border: Border.all(color: NightGuardColors.border),
        ),
        child: Column(
          children: [
            Container(
              width: 48,
              height: 48,
              decoration: BoxDecoration(
                color: color.withValues(alpha: 0.14),
                borderRadius: BorderRadius.circular(14),
              ),
              child: Icon(icon, color: color, size: 26),
            ),
            const SizedBox(height: 14),
            Text(
              title,
              style: const TextStyle(
                fontSize: 13,
                fontWeight: FontWeight.w600,
                color: NightGuardColors.textSecondary,
              ),
            ),
            const SizedBox(height: 6),
            FittedBox(
              fit: BoxFit.scaleDown,
              child: Text(
                TimeUtils.formatTime(context, time),
                style: const TextStyle(
                  fontSize: 24,
                  fontWeight: FontWeight.w800,
                  color: NightGuardColors.textPrimary,
                ),
              ),
            ),
            const SizedBox(height: 6),
            const Text(
              'Tap to change',
              style: TextStyle(fontSize: 11.5, color: NightGuardColors.textMuted),
            ),
          ],
        ),
      ),
    );
  }
}
