import 'package:flutter/material.dart';
import '../../../../core/theme/night_guard_colors.dart';
import '../../../../core/utils/time_formatter.dart';
import '../../../../core/widgets/status_pill.dart';
import '../../../../core/widgets/surface_card.dart';
import '../../../../domain/entities/detox_schedule.dart';
import '../../../../domain/entities/detox_schedule_window.dart';

/// Displays the configured detox windows and an edit action when inactive.
class ScheduledSessionCard extends StatelessWidget {
  final DetoxSchedule schedule;
  final List<DetoxScheduleWindow> windows;
  final VoidCallback onEdit;

  const ScheduledSessionCard({
    super.key,
    required this.schedule,
    this.windows = const [],
    required this.onEdit,
  });

  @override
  Widget build(BuildContext context) {
    final enabledWindows = windows.where((w) => w.isEnabled).toList();
    final primary = enabledWindows.isNotEmpty ? enabledWindows.first : null;
    final startTime = primary?.startTime ?? schedule.startTime;
    final endTime = primary?.endTime ?? schedule.endTime;
    final durationMinutes = primary?.durationInMinutes ?? schedule.durationInMinutes;

    final durationLabel = TimeFormatter.formatDurationMinutes(durationMinutes);
    final startLabel = TimeFormatter.formatDayTime(context, startTime);
    final endLabel = TimeFormatter.formatDayTime(context, endTime);
    final extraCount = enabledWindows.length > 1 ? enabledWindows.length - 1 : 0;

    return SurfaceCard(
      padding: const EdgeInsets.all(22),
      borderRadius: 24,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Row(
            children: [
              Icon(
                schedule.isActive
                    ? Icons.lock_clock_rounded
                    : Icons.schedule_rounded,
                size: 18,
                color: NightGuardColors.gold,
              ),
              const SizedBox(width: 8),
              Expanded(
                child: Text(
                  schedule.isActive
                      ? 'Active Detox Window'
                      : (primary?.label ?? 'Next Detox Session'),
                  style: const TextStyle(
                    fontSize: 14,
                    fontWeight: FontWeight.w600,
                    color: NightGuardColors.textSecondary,
                  ),
                ),
              ),
              StatusPill(
                label: durationLabel,
                color: NightGuardColors.indigo,
                textColor: NightGuardColors.indigoSoft,
                letterSpacing: 0.2,
              ),
            ],
          ),
          const SizedBox(height: 14),
          Text(
            startLabel,
            style: const TextStyle(
              fontSize: 36,
              fontWeight: FontWeight.w800,
              color: NightGuardColors.textPrimary,
              letterSpacing: -0.5,
            ),
          ),
          if (primary != null) ...[
            const SizedBox(height: 6),
            Text(
              extraCount > 0
                  ? '${primary.daysSummary} • +$extraCount more window(s)'
                  : primary.daysSummary,
              style: const TextStyle(
                fontSize: 12.5,
                color: NightGuardColors.textSecondary,
              ),
            ),
          ],
          const SizedBox(height: 14),
          SurfaceCard(
            padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
            borderRadius: 14,
            backgroundColor: NightGuardColors.canvas,
            child: Row(
              children: [
                const Icon(
                  Icons.nightlight_round,
                  size: 16,
                  color: NightGuardColors.indigoSoft,
                ),
                const SizedBox(width: 6),
                Text(
                  startLabel,
                  style: const TextStyle(
                    fontSize: 14,
                    fontWeight: FontWeight.w600,
                    color: NightGuardColors.textPrimary,
                  ),
                ),
                const Expanded(
                  child: Padding(
                    padding: EdgeInsets.symmetric(horizontal: 10),
                    child: Divider(thickness: 1),
                  ),
                ),
                const Icon(
                  Icons.wb_sunny_rounded,
                  size: 16,
                  color: NightGuardColors.gold,
                ),
                const SizedBox(width: 6),
                Text(
                  endLabel,
                  style: const TextStyle(
                    fontSize: 14,
                    fontWeight: FontWeight.w600,
                    color: NightGuardColors.textPrimary,
                  ),
                ),
              ],
            ),
          ),
          if (!schedule.isActive) ...[
            const SizedBox(height: 14),
            OutlinedButton.icon(
              onPressed: onEdit,
              icon: const Icon(Icons.edit_outlined, size: 18),
              label: const Text('Edit Daily Window'),
              style: OutlinedButton.styleFrom(
                foregroundColor: NightGuardColors.textPrimary,
                side: const BorderSide(color: NightGuardColors.border),
                padding: const EdgeInsets.symmetric(vertical: 13),
              ),
            ),
          ],
        ],
      ),
    );
  }
}
