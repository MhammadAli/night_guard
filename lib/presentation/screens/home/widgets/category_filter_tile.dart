import 'package:flutter/material.dart';
import '../../../../core/theme/night_guard_colors.dart';
import '../../../../core/widgets/icon_badge.dart';
import '../../../../core/widgets/surface_card.dart';
import '../../../../domain/entities/content_category.dart';
import '../../../models/content_category_ui_model.dart';

/// Single toggleable content filter row inside [ContentFiltersCard].
class CategoryFilterTile extends StatelessWidget {
  final ContentCategory category;
  final bool isEnabled;
  final bool isLocked;
  final ValueChanged<bool> onChanged;

  const CategoryFilterTile({
    super.key,
    required this.category,
    required this.isEnabled,
    required this.isLocked,
    required this.onChanged,
  });

  @override
  Widget build(BuildContext context) {
    final info = category.uiInfo;
    final badgeColor = isEnabled ? info.accentColor : NightGuardColors.textMuted;

    return SurfaceCard(
      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
      borderRadius: 16,
      backgroundColor: NightGuardColors.canvas,
      borderColor: isEnabled
          ? info.accentColor.withValues(alpha: 0.28)
          : NightGuardColors.border,
      child: Row(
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
          Switch(
            value: isEnabled,
            onChanged: isLocked ? null : onChanged,
            activeThumbColor: NightGuardColors.textPrimary,
            activeTrackColor: NightGuardColors.indigo,
          ),
        ],
      ),
    );
  }
}
