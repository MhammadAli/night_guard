import 'package:flutter/material.dart';
import '../../../../core/theme/night_guard_colors.dart';
import '../../../../core/utils/time_formatter.dart';
import '../../../../core/widgets/status_pill.dart';
import '../../../../core/widgets/surface_card.dart';
import '../../../../domain/entities/detox_schedule.dart';

/// Displays the configured daily detox window and an edit action when inactive.
class ScheduledSessionCard extends StatelessWidget {
  final DetoxSchedule schedule;
  final VoidCallback onEdit;

  const ScheduledSessionCard({
    super.key,
    required this.schedule,
    required this.onEdit,
  });

  @override
  Widget build(BuildContext context) {
    final durationLabel = TimeFormatter.formatDurationMinutes(
      schedule.durationInMinutes,
    );
    final startLabel = TimeFormatter.formatDayTime(context, schedule.startTime);
    final endLabel = TimeFormatter.formatDayTime(context, schedule.endTime);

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
                      : 'Next Detox Session',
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
          const SizedBox(height: 16),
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
