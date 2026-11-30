import 'package:flutter/material.dart';
import '../../../../core/theme/night_guard_colors.dart';
import '../../../../core/utils/time_formatter.dart';
import '../../../../core/widgets/icon_badge.dart';
import '../../../../core/widgets/surface_card.dart';
import '../../../../domain/entities/content_category.dart';
import '../../../models/content_category_ui_model.dart';

/// Single content filter row inside [ContentFiltersCard].
class CategoryFilterTile extends StatelessWidget {
  final ContentCategory category;
  final bool isEnabled;
  final bool isLocked;
  final int? disableUnlockAtMillis;
  final ValueChanged<bool> onChanged;
  final VoidCallback? onCancelDisable;

  const CategoryFilterTile({
    super.key,
    required this.category,
    required this.isEnabled,
    required this.isLocked,
    this.disableUnlockAtMillis,
    required this.onChanged,
    this.onCancelDisable,
  });

  @override
  Widget build(BuildContext context) {
    final info = category.uiInfo;
    final effectiveEnabled = category.isAlwaysEnabled || isEnabled;
    final hasCooldown =
        !category.isAlwaysEnabled &&
        effectiveEnabled &&
        disableUnlockAtMillis != null &&
        disableUnlockAtMillis! > 0;
    final badgeColor = effectiveEnabled
        ? info.accentColor
        : NightGuardColors.textMuted;

    return SurfaceCard(
      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
      borderRadius: 16,
      backgroundColor: NightGuardColors.canvas,
      borderColor: hasCooldown
          ? NightGuardColors.amber.withValues(alpha: 0.4)
          : effectiveEnabled
          ? info.accentColor.withValues(alpha: 0.28)
          : NightGuardColors.border,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Row(
            children: [
              IconBadge(
                icon: info.icon,
                color: badgeColor,
                backgroundAlpha: 0.14,
              ),
              const SizedBox(width: 12),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      info.title,
                      style: const TextStyle(
                        fontWeight: FontWeight.w600,
                        fontSize: 14,
                        color: NightGuardColors.textPrimary,
                      ),
                    ),
                    const SizedBox(height: 2),
                    Text(
                      info.subtitle,
                      style: const TextStyle(
                        fontSize: 12,
                        color: NightGuardColors.textSecondary,
                        height: 1.3,
                      ),
                    ),
                  ],
                ),
              ),
              const SizedBox(width: 8),
              if (category.isAlwaysEnabled)
                Container(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 10,
                    vertical: 6,
                  ),
                  decoration: BoxDecoration(
                    color: NightGuardColors.emerald.withValues(alpha: 0.15),
                    borderRadius: BorderRadius.circular(12),
                    border: Border.all(
                      color: NightGuardColors.emerald.withValues(alpha: 0.35),
                    ),
                  ),
                  child: const Row(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      Icon(
                        Icons.lock_rounded,
                        size: 13,
                        color: NightGuardColors.emerald,
                      ),
                      SizedBox(width: 4),
                      Text(
                        'Always On',
                        style: TextStyle(
                          fontSize: 11.5,
                          fontWeight: FontWeight.w700,
                          color: NightGuardColors.emerald,
                        ),
                      ),
                    ],
                  ),
                )
              else
                Switch(
                  value: effectiveEnabled,
                  onChanged: (isLocked || hasCooldown) ? null : onChanged,
                  activeThumbColor: NightGuardColors.textPrimary,
                  activeTrackColor: NightGuardColors.indigo,
                ),
            ],
          ),
          if (hasCooldown) ...[
            const SizedBox(height: 8),
            Row(
              children: [
                const Icon(
                  Icons.hourglass_bottom_rounded,
                  size: 14,
                  color: NightGuardColors.amber,
                ),
                const SizedBox(width: 6),
                Expanded(
                  child: Text(
                    'Disabling in ${TimeFormatter.formatRemainingCooldown(disableUnlockAtMillis!)}',
                    style: const TextStyle(
                      fontSize: 12,
                      fontWeight: FontWeight.w600,
                      color: NightGuardColors.amber,
                    ),
                  ),
                ),
                if (onCancelDisable != null)
                  TextButton(
                    onPressed: onCancelDisable,
                    style: TextButton.styleFrom(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 10,
                        vertical: 4,
                      ),
                      minimumSize: Size.zero,
                      tapTargetSize: MaterialTapTargetSize.shrinkWrap,
                    ),
                    child: const Text('Cancel'),
                  ),
              ],
            ),
          ],
        ],
      ),
    );
  }
}
