import 'package:flutter/material.dart';
import '../../../../core/theme/night_guard_colors.dart';

/// Shield emblem, protection status, and block insights header on the Home dashboard.
class DetoxStatusHeader extends StatelessWidget {
  final bool isActive;
  final bool allPermissionsGranted;
  final int todayBlocksCount;
  final int totalBlocksCount;

  const DetoxStatusHeader({
    super.key,
    required this.isActive,
    required this.allPermissionsGranted,
    this.todayBlocksCount = 0,
    this.totalBlocksCount = 0,
  });

  @override
  Widget build(BuildContext context) {
    final accent = isActive
        ? NightGuardColors.crimson
        : allPermissionsGranted
        ? NightGuardColors.emerald
        : NightGuardColors.amber;

    final title = isActive
        ? 'Detox Active'
        : allPermissionsGranted
        ? 'Protected'
        : 'Setup Needed';

    return Column(
      children: [
        Container(
          width: 88,
          height: 88,
          decoration: BoxDecoration(
            shape: BoxShape.circle,
            color: NightGuardColors.surface,
            border: Border.all(
              color: accent.withValues(alpha: 0.4),
              width: 1.5,
            ),
            boxShadow: [
              BoxShadow(
                color: (isActive
                        ? NightGuardColors.crimson
                        : NightGuardColors.indigo)
                    .withValues(alpha: 0.25),
                blurRadius: 24,
                spreadRadius: 2,
              ),
            ],
          ),
          child: Stack(
            alignment: Alignment.center,
            children: [
              Icon(
                isActive ? Icons.shield_rounded : Icons.shield_outlined,
                size: 48,
                color: accent,
              ),
              Icon(
                isActive ? Icons.lock_rounded : Icons.nightlight_round,
                size: 20,
                color: isActive
                    ? NightGuardColors.textPrimary
                    : NightGuardColors.gold,
              ),
            ],
          ),
        ),
        const SizedBox(height: 16),
        Text(
          title,
          style: const TextStyle(
            fontSize: 26,
            fontWeight: FontWeight.w800,
            color: NightGuardColors.textPrimary,
            letterSpacing: -0.4,
          ),
        ),
        const SizedBox(height: 14),
        Row(
          children: [
            Expanded(
              child: _InsightStatPill(
                icon: Icons.today_rounded,
                color: NightGuardColors.indigoSoft,
                label: 'Today',
                value: '$todayBlocksCount',
              ),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: _InsightStatPill(
                icon: Icons.shield_moon_rounded,
                color: NightGuardColors.emerald,
                label: 'Total Blocked',
                value: '$totalBlocksCount',
              ),
            ),
          ],
        ),
      ],
    );
  }
}

class _InsightStatPill extends StatelessWidget {
  final IconData icon;
  final Color color;
  final String label;
  final String value;

  const _InsightStatPill({
    required this.icon,
    required this.color,
    required this.label,
    required this.value,
  });

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
      decoration: BoxDecoration(
        color: NightGuardColors.surface,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: NightGuardColors.border),
      ),
      child: Column(
        children: [
          Row(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              Icon(icon, size: 15, color: color),
              const SizedBox(width: 6),
              Text(
                value,
                style: const TextStyle(
                  fontSize: 16,
                  fontWeight: FontWeight.w800,
                  color: NightGuardColors.textPrimary,
                ),
              ),
            ],
          ),
          const SizedBox(height: 2),
          Text(
            label,
            style: const TextStyle(
              fontSize: 11.5,
              color: NightGuardColors.textMuted,
              fontWeight: FontWeight.w600,
            ),
          ),
        ],
      ),
    );
  }
}
