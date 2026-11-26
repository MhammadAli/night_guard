import 'package:flutter/material.dart';
import '../../../../core/theme/night_guard_colors.dart';
import '../../../../core/widgets/icon_badge.dart';
import '../../../../core/widgets/surface_card.dart';

/// Empty-state card prompting the user to configure their daily detox window.
class EmptyScheduleCard extends StatelessWidget {
  final VoidCallback onConfigure;

  const EmptyScheduleCard({super.key, required this.onConfigure});

  @override
  Widget build(BuildContext context) {
    return SurfaceCard(
      padding: const EdgeInsets.all(24),
      borderRadius: 24,
      child: Column(
        children: [
          const IconBadge(
            icon: Icons.add_alarm_rounded,
            color: NightGuardColors.indigoSoft,
            size: 52,
            iconSize: 28,
            borderRadius: 16,
            backgroundAlpha: 0.16,
          ),
          const SizedBox(height: 14),
          const Text(
            'No Detox Schedule Set',
            style: TextStyle(
              fontSize: 17,
              fontWeight: FontWeight.bold,
              color: NightGuardColors.textPrimary,
            ),
          ),
          const SizedBox(height: 6),
          const Text(
            'Configure a daily bedtime window to lock distractions overnight.',
            textAlign: TextAlign.center,
            style: TextStyle(
              fontSize: 13.5,
              color: NightGuardColors.textSecondary,
              height: 1.4,
            ),
          ),
          const SizedBox(height: 18),
          SizedBox(
            width: double.infinity,
            child: FilledButton.icon(
              onPressed: onConfigure,
              icon: const Icon(Icons.schedule_rounded, size: 18),
              label: const Text('Set Detox Window'),
              style: FilledButton.styleFrom(
                padding: const EdgeInsets.symmetric(vertical: 14),
              ),
            ),
          ),
        ],
      ),
    );
  }
}
