import 'package:flutter/material.dart';
import '../../../../core/theme/night_guard_colors.dart';

/// Shield emblem and status title header on the Home dashboard.
class DetoxStatusHeader extends StatelessWidget {
  final bool isActive;
  final bool allPermissionsGranted;

  const DetoxStatusHeader({
    super.key,
    required this.isActive,
    required this.allPermissionsGranted,
  });

  @override
  Widget build(BuildContext context) {
    final accent = isActive
        ? NightGuardColors.crimson
        : allPermissionsGranted
        ? NightGuardColors.emerald
        : NightGuardColors.amber;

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
        const SizedBox(height: 18),
        Text(
          isActive ? 'Detox Active' : 'Detox Inactive',
          style: const TextStyle(
            fontSize: 26,
            fontWeight: FontWeight.w800,
            color: NightGuardColors.textPrimary,
            letterSpacing: -0.4,
          ),
        ),
      ],
    );
  }
}
