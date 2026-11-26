import 'package:flutter/material.dart';
import '../../../../core/theme/night_guard_colors.dart';
import '../../../../core/utils/time_formatter.dart';
import '../../../../core/widgets/icon_badge.dart';
import '../../../../core/widgets/surface_card.dart';
import '../../../../domain/entities/day_time.dart';

/// Tappable card for selecting the start or end time of a detox window.
class TimeSelectorCard extends StatelessWidget {
  final String title;
  final DayTime time;
  final IconData icon;
  final Color color;
  final VoidCallback onTap;

  const TimeSelectorCard({
    super.key,
    required this.title,
    required this.time,
    required this.icon,
    required this.color,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    return SurfaceCard(
      onTap: onTap,
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 22),
      borderRadius: 20,
      child: Column(
        children: [
          IconBadge(
            icon: icon,
            color: color,
            size: 48,
            iconSize: 26,
            borderRadius: 14,
            backgroundAlpha: 0.14,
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
              TimeFormatter.formatDayTime(context, time),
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
    );
  }
}
