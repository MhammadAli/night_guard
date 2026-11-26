import 'package:flutter/material.dart';
import '../../../../core/theme/night_guard_colors.dart';
import '../../../../core/widgets/icon_badge.dart';
import '../../../../core/widgets/surface_card.dart';

/// Compact warning banner shown until all system permissions are granted.
class ProtectionSetupBanner extends StatelessWidget {
  final int grantedCount;
  final int totalCount;
  final VoidCallback onTap;

  const ProtectionSetupBanner({
    super.key,
    required this.grantedCount,
    required this.totalCount,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    final missingCount = totalCount - grantedCount;
    final isComplete = missingCount <= 0;
    final accent = isComplete
        ? NightGuardColors.emerald
        : NightGuardColors.amber;

    return SurfaceCard(
      onTap: onTap,
      padding: const EdgeInsets.all(16),
      borderRadius: 18,
      backgroundColor: accent.withValues(alpha: 0.08),
      borderColor: accent.withValues(alpha: 0.35),
      child: Column(
        children: [
          Row(
            children: [
              IconBadge(
                icon: isComplete
                    ? Icons.verified_user_rounded
                    : Icons.warning_amber_rounded,
                color: accent,
                size: 38,
                borderRadius: 11,
                backgroundAlpha: 0.16,
              ),
              const SizedBox(width: 12),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      isComplete
                          ? 'All System Guards Active'
                          : 'Protection Setup ($grantedCount/$totalCount)',
                      style: const TextStyle(
                        fontWeight: FontWeight.w700,
                        fontSize: 14.5,
                        color: NightGuardColors.textPrimary,
                      ),
                    ),
                    const SizedBox(height: 2),
                    Text(
                      isComplete
                          ? 'Tap to review system permissions'
                          : '$missingCount permission${missingCount > 1 ? 's' : ''} needed for full protection',
                      style: const TextStyle(
                        fontSize: 12.5,
                        color: NightGuardColors.textSecondary,
                      ),
                    ),
                  ],
                ),
              ),
              const SizedBox(width: 8),
              Container(
                padding: const EdgeInsets.symmetric(
                  horizontal: 12,
                  vertical: 7,
                ),
                decoration: BoxDecoration(
                  color: accent.withValues(alpha: 0.18),
                  borderRadius: BorderRadius.circular(10),
                ),
                child: Text(
                  isComplete ? 'View' : 'Fix Now',
                  style: TextStyle(
                    fontSize: 12.5,
                    fontWeight: FontWeight.w700,
                    color: accent,
                  ),
                ),
              ),
            ],
          ),
          if (!isComplete) ...[
            const SizedBox(height: 12),
            ClipRRect(
              borderRadius: BorderRadius.circular(4),
              child: LinearProgressIndicator(
                value: grantedCount / totalCount,
                minHeight: 5,
                backgroundColor: NightGuardColors.canvas,
                valueColor: AlwaysStoppedAnimation<Color>(accent),
              ),
            ),
          ],
        ],
      ),
    );
  }
}
